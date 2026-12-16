package ch.lxrin.ql.processor;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generates, for every interface annotated with {@code @QlTable}:
 * <ul>
 * <li>{@code Uc_}: the query model with a typed field per column and a method per relation, and the
 * {@code MODEL} metadata</li>
 * <li>{@code Uc_Entity}: the entity implementation behind {@code repository.createEntity()}, implementing the
 * getters, setters and relations declared in {@code Uc}</li>
 * </ul>
 * Mistakes in the definition are reported as compile errors on the offending method.
 */
public final class QlProcessor extends AbstractProcessor {

    static final String ANNOTATION_PACKAGE = "ch.lxrin.ql.annotation.";
    static final String QL_TABLE = ANNOTATION_PACKAGE + "QlTable";

    private static final Set<String> COLUMN_TYPES = Set.of(
            "java.lang.String", "java.lang.Long", "java.lang.Integer", "java.lang.Short", "java.lang.Double", "java.lang.Float",
            "java.lang.Boolean", "java.math.BigDecimal", "java.util.Date", "java.time.LocalDate", "java.time.LocalDateTime",
            "java.time.LocalTime", "java.time.OffsetDateTime", "java.time.Instant", "java.util.UUID", "byte[]");

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        return Set.of(QL_TABLE);
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (TypeElement annotation : annotations) {
            for (Element element : round.getElementsAnnotatedWith(annotation)) {
                if (element.getKind() != ElementKind.INTERFACE) {
                    error(element, "@QlTable belongs on an interface: declare the columns as methods, e.g. 'String name();'");
                    continue;
                }
                TypeElement type = (TypeElement) element;
                try {
                    Definition definition = read(type);
                    if (definition != null) {
                        write(definition);
                    }
                }
                catch (IOException e) {
                    error(type, "Cannot write generated sources: " + e.getMessage());
                }
            }
        }
        return false;
    }

    // ================================================================================================ model

    record Column(ExecutableElement method, int index, String property, String nativeName, String type, boolean notNull, int length,
                  boolean id, boolean insertable, boolean updatable, boolean unique) {
    }

    record Relation(ExecutableElement method, int index, String name, String kind, TypeElement target, String returnType,
                    String localColumn, String targetColumn, String joinTable, String joinColumn, String inverseJoinColumn) {
    }

    record Accessor(ExecutableElement method, Column column, boolean setter) {
    }

    record Definition(TypeElement type, String packageName, String flatName, String table, String schema, String sequence,
                      String version, String listener, List<Column> columns, List<Relation> relations, List<Accessor> accessors) {
    }

    private Definition read(TypeElement type) {
        AnnotationMirror table = annotation(type, QL_TABLE);
        String tableName = string(table, "value", "");
        if (tableName.isBlank()) {
            error(type, "@QlTable needs the table name");
            return null;
        }
        String listener = null;
        AnnotationValue listenerValue = value(table, "listener");
        if (listenerValue != null) {
            listener = processingEnv.getTypeUtils().erasure((TypeMirror) listenerValue.getValue()).toString();
        }

        List<ExecutableElement> methods = abstractMethods(type);
        boolean ok = true;
        List<Column> columns = new ArrayList<>();
        Map<String, Column> byProperty = new LinkedHashMap<>();
        Map<String, Column> byNative = new LinkedHashMap<>();
        String sequence = null;
        Column id = null;
        Column version = null;

        for (ExecutableElement m : methods) {
            AnnotationMirror column = annotation(m, ANNOTATION_PACKAGE + "Column");
            if (column == null) {
                continue;
            }
            String property = m.getSimpleName().toString();
            if (!m.getParameters().isEmpty() || m.getReturnType().getKind() == TypeKind.VOID) {
                error(m, "A @Column method has no parameters and returns the column's type, e.g. 'String " + property + "();'");
                ok = false;
                continue;
            }
            String javaType = m.getReturnType().toString();
            if (m.getReturnType().getKind().isPrimitive()) {
                error(m, "Use the wrapper type (" + boxedName(m.getReturnType()) + "), a column can be NULL");
                ok = false;
                continue;
            }
            if (!COLUMN_TYPES.contains(javaType)) {
                error(m, "Unsupported column type " + javaType + "; supported: " + String.join(", ", new java.util.TreeSet<>(COLUMN_TYPES)));
                ok = false;
                continue;
            }
            String nativeName = string(column, "value", "");
            if (nativeName.isEmpty()) {
                nativeName = snakeCase(property);
            }
            boolean isId = annotation(m, ANNOTATION_PACKAGE + "Id") != null;
            AnnotationMirror seq = annotation(m, ANNOTATION_PACKAGE + "Sequence");
            if (seq != null) {
                if (!isId) {
                    error(m, "@Sequence belongs on the @Id column");
                    ok = false;
                }
                else if (!javaType.equals("java.lang.Long") && !javaType.equals("java.lang.Integer")) {
                    error(m, "A column with @Sequence is a Long or an Integer");
                    ok = false;
                }
                sequence = string(seq, "value", "");
            }
            Column c = new Column(m, columns.size(), property, nativeName, javaType, bool(column, "notNull", false) || isId,
                    integer(column, "length", 0), isId, bool(column, "insertable", true), bool(column, "updatable", true),
                    bool(column, "unique", false));
            if (annotation(m, ANNOTATION_PACKAGE + "Version") != null) {
                if (!javaType.equals("java.lang.Long") || isId) {
                    error(m, "@Version belongs on a Long column that is not the @Id, e.g. '@Version @Column(\"version\") Long version();'");
                    ok = false;
                }
                else if (version != null) {
                    error(m, "Only one @Version column per table; " + version.property() + "() is already the @Version");
                    ok = false;
                }
                else {
                    version = c;
                }
            }
            if (isId) {
                if (id != null) {
                    error(m, "Only one @Id column per table; " + id.property() + "() is already the @Id");
                    ok = false;
                }
                id = c;
            }
            if (byNative.containsKey(nativeName)) {
                error(m, "Column '" + nativeName + "' is declared twice (also " + byNative.get(nativeName).property() + "())");
                ok = false;
            }
            columns.add(c);
            byProperty.put(property, c);
            byNative.put(nativeName, c);
        }
        if (columns.isEmpty()) {
            error(type, "@QlTable " + type.getSimpleName() + " declares no @Column");
            return null;
        }

        List<Relation> relations = new ArrayList<>();
        List<Accessor> accessors = new ArrayList<>();
        for (ExecutableElement m : methods) {
            if (annotation(m, ANNOTATION_PACKAGE + "Column") != null) {
                continue;
            }
            if (annotation(m, ANNOTATION_PACKAGE + "Version") != null) {
                error(m, "@Version needs @Column on the same method");
                ok = false;
                continue;
            }
            String name = m.getSimpleName().toString();
            Relation relation = relation(m, relations.size(), byNative, id);
            if (relation != null) {
                relations.add(relation);
                continue;
            }
            if (hasRelationAnnotation(m)) {
                ok = false;
                continue;
            }
            Accessor accessor = accessor(m, byProperty, id);
            if (accessor != null) {
                accessors.add(accessor);
                continue;
            }
            error(m, name + "() is neither a @Column, a relation (@ManyToOne, @OneToOne, @OneToMany, @ManyToMany) nor a setter "
                    + "of a column (void setName(String name), void setKey(Long key))");
            ok = false;
        }
        if (!ok) {
            return null;
        }
        String pkg = packageName(type);
        return new Definition(type, pkg, flatName(type), tableName, string(table, "schema", ""), sequence,
                version == null ? null : version.nativeName(), listener, columns, relations, accessors);
    }

    private boolean hasRelationAnnotation(ExecutableElement m) {
        for (String a : List.of("ManyToOne", "OneToOne", "OneToMany", "ManyToMany")) {
            if (annotation(m, ANNOTATION_PACKAGE + a) != null) {
                return true;
            }
        }
        return false;
    }

    private Relation relation(ExecutableElement m, int index, Map<String, Column> columns, Column id) {
        String name = m.getSimpleName().toString();
        for (String kind : List.of("ManyToOne", "OneToOne", "OneToMany", "ManyToMany")) {
            AnnotationMirror a = annotation(m, ANNOTATION_PACKAGE + kind);
            if (a == null) {
                continue;
            }
            boolean single = kind.equals("ManyToOne") || kind.equals("OneToOne");
            if (!m.getParameters().isEmpty()) {
                error(m, "A relation method has no parameters");
                return null;
            }
            TypeElement target = single ? entityType(m.getReturnType()) : listElement(m.getReturnType());
            if (target == null) {
                error(m, single ? "@" + kind + " returns the target entity, e.g. 'UcText " + name + "();'"
                        : "@" + kind + " returns a List of the target entity, e.g. 'List<UcRole> " + name + "();'");
                return null;
            }
            String enumKind = switch (kind) {
                case "ManyToOne" -> "MANY_TO_ONE";
                case "OneToOne" -> "ONE_TO_ONE";
                case "OneToMany" -> "ONE_TO_MANY";
                default -> "MANY_TO_MANY";
            };
            String local;
            String targetColumn;
            String joinTable = "";
            String joinColumn = "";
            String inverseJoinColumn = "";
            if (single) {
                local = string(a, "column", "");
                targetColumn = string(a, "references", "");
                if (!columns.containsKey(local)) {
                    error(m, "@" + kind + "(column = \"" + local + "\"): declare the foreign key column with @Column");
                    return null;
                }
            }
            else if (kind.equals("OneToMany")) {
                local = string(a, "references", "");
                targetColumn = string(a, "mappedBy", "");
            }
            else {
                local = string(a, "references", "");
                targetColumn = string(a, "inverseReferences", "");
                joinTable = string(a, "joinTable", "");
                joinColumn = string(a, "joinColumn", "");
                inverseJoinColumn = string(a, "inverseJoinColumn", "");
            }
            if (!single) {
                if (local.isEmpty() && id == null) {
                    error(m, "@" + kind + " needs references = \"..\" or an @Id column in this table");
                    return null;
                }
                if (!local.isEmpty() && !columns.containsKey(local)) {
                    error(m, "@" + kind + "(references = \"" + local + "\"): declare the column with @Column");
                    return null;
                }
            }
            return new Relation(m, index, name, enumKind, target, m.getReturnType().toString(), local, targetColumn, joinTable, joinColumn,
                    inverseJoinColumn);
        }
        return null;
    }

    private Accessor accessor(ExecutableElement m, Map<String, Column> columns, Column id) {
        String name = m.getSimpleName().toString();
        if (name.length() > 3 && name.startsWith("set") && m.getParameters().size() == 1 && m.getReturnType().getKind() == TypeKind.VOID) {
            String property = decapitalize(name.substring(3));
            Column c = property.equals("key") && !columns.containsKey("key") ? id : columns.get(property);
            if (c == null) {
                error(m, name + "(..) sets no column: there is no @Column " + property + "()");
                return null;
            }
            TypeMirror param = m.getParameters().getFirst().asType();
            if (!param.toString().equals(c.type())) {
                error(m, name + "(..) takes a " + c.type() + ", like the column " + c.property() + "()");
                return null;
            }
            return new Accessor(m, c, true);
        }
        if (m.getParameters().isEmpty() && m.getReturnType().getKind() != TypeKind.VOID) {
            String property = name.equals("key") || name.equals("getKey") ? "key"
                    : name.length() > 3 && name.startsWith("get") ? decapitalize(name.substring(3)) : null;
            if (property == null) {
                return null;
            }
            Column c = property.equals("key") && !columns.containsKey("key") ? id : columns.get(property);
            if (c != null && m.getReturnType().toString().equals(c.type())) {
                return new Accessor(m, c, false);
            }
        }
        return null;
    }

    private List<ExecutableElement> abstractMethods(TypeElement type) {
        Map<String, ExecutableElement> result = new LinkedHashMap<>();
        collect(type, result, new HashSet<>());
        return new ArrayList<>(result.values());
    }

    private void collect(TypeElement type, Map<String, ExecutableElement> result, Set<String> seen) {
        if (!seen.add(type.getQualifiedName().toString())) {
            return;
        }
        for (TypeMirror parent : type.getInterfaces()) {
            collect((TypeElement) ((DeclaredType) parent).asElement(), result, seen);
        }
        for (ExecutableElement m : ElementFilter.methodsIn(type.getEnclosedElements())) {
            if (m.getModifiers().contains(Modifier.DEFAULT) || m.getModifiers().contains(Modifier.STATIC)
                    || m.getModifiers().contains(Modifier.PRIVATE) || isObjectMethod(m)) {
                continue;
            }
            String key = m.getSimpleName() + m.getParameters().stream().map(p -> p.asType().toString()).toList().toString();
            result.put(key, m);
        }
    }

    private static boolean isObjectMethod(ExecutableElement m) {
        String name = m.getSimpleName().toString();
        int params = m.getParameters().size();
        return name.equals("toString") && params == 0 || name.equals("hashCode") && params == 0 || name.equals("equals") && params == 1;
    }

    private TypeElement entityType(TypeMirror type) {
        if (type.getKind() != TypeKind.DECLARED) {
            return null;
        }
        TypeElement element = (TypeElement) ((DeclaredType) type).asElement();
        return annotation(element, QL_TABLE) != null ? element : null;
    }

    private TypeElement listElement(TypeMirror type) {
        if (type.getKind() != TypeKind.DECLARED) {
            return null;
        }
        DeclaredType declared = (DeclaredType) type;
        if (!((TypeElement) declared.asElement()).getQualifiedName().contentEquals("java.util.List") || declared.getTypeArguments().size() != 1) {
            return null;
        }
        return entityType(declared.getTypeArguments().getFirst());
    }

    // ================================================================================================ writing

    private void write(Definition d) throws IOException {
        Sources.writeModel(processingEnv.getFiler(), d, this::modelName);
        Sources.writeEntity(processingEnv.getFiler(), d);
    }

    String modelName(TypeElement type) {
        String pkg = packageName(type);
        return (pkg.isEmpty() ? "" : pkg + ".") + flatName(type) + "_";
    }

    private String packageName(TypeElement type) {
        PackageElement pkg = processingEnv.getElementUtils().getPackageOf(type);
        return pkg.isUnnamed() ? "" : pkg.getQualifiedName().toString();
    }

    private static String flatName(TypeElement type) {
        StringBuilder sb = new StringBuilder(type.getSimpleName());
        for (Element e = type.getEnclosingElement(); e instanceof TypeElement outer; e = outer.getEnclosingElement()) {
            sb.insert(0, outer.getSimpleName() + "_");
        }
        return sb.toString();
    }

    // ================================================================================================ annotations

    private static AnnotationMirror annotation(Element element, String name) {
        for (AnnotationMirror a : element.getAnnotationMirrors()) {
            if (((TypeElement) a.getAnnotationType().asElement()).getQualifiedName().contentEquals(name)) {
                return a;
            }
        }
        return null;
    }

    private static AnnotationValue value(AnnotationMirror a, String name) {
        for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> e : a.getElementValues().entrySet()) {
            if (e.getKey().getSimpleName().contentEquals(name)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static String string(AnnotationMirror a, String name, String fallback) {
        AnnotationValue v = value(a, name);
        return v == null ? fallback : (String) v.getValue();
    }

    private static boolean bool(AnnotationMirror a, String name, boolean fallback) {
        AnnotationValue v = value(a, name);
        return v == null ? fallback : (Boolean) v.getValue();
    }

    private static int integer(AnnotationMirror a, String name, int fallback) {
        AnnotationValue v = value(a, name);
        return v == null ? fallback : (Integer) v.getValue();
    }

    private String boxedName(TypeMirror primitive) {
        return processingEnv.getTypeUtils().boxedClass((javax.lang.model.type.PrimitiveType) primitive).getSimpleName().toString();
    }

    static String snakeCase(String camel) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < camel.length(); i++) {
            char c = camel.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(c));
            }
            else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String decapitalize(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    private void error(Element element, String message) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
    }

    static void writeFile(javax.annotation.processing.Filer filer, String qualifiedName, Element origin, String source) throws IOException {
        try (Writer w = filer.createSourceFile(qualifiedName, origin).openWriter()) {
            w.write(source);
        }
    }
}
