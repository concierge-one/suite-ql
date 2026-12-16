package ch.lxrin.ql.processor;

import ch.lxrin.ql.processor.QlProcessor.Accessor;
import ch.lxrin.ql.processor.QlProcessor.Column;
import ch.lxrin.ql.processor.QlProcessor.Definition;
import ch.lxrin.ql.processor.QlProcessor.Relation;

import javax.annotation.processing.Filer;
import javax.lang.model.element.TypeElement;
import java.io.IOException;
import java.util.function.Function;

/** Writes the generated sources. */
final class Sources {

    private static final String GENERATED = "@javax.annotation.processing.Generated(\"ch.lxrin.ql.processor.QlProcessor\")\n";

    private Sources() {}

    static void writeModel(Filer filer, Definition d, Function<TypeElement, String> modelName) throws IOException {
        String type = d.type().getQualifiedName().toString();
        String name = d.flatName() + "_";
        StringBuilder s = header(d);
        s.append("/**\n * The query model of {@link ").append(type).append("}, table {@code ").append(d.table()).append("}:\n")
                .append(" * {@code ").append(name).append(" x = new ").append(name).append("(\"x\");}\n */\n")
                .append(GENERATED)
                .append("public final class ").append(name).append(" extends ch.lxrin.ql.model.QlEntity<").append(type).append("> {\n\n");

        s.append("    /** The metadata of {@link ").append(type).append("}. */\n");
        s.append("    public static final ch.lxrin.ql.model.EntityModel<").append(type).append("> MODEL = ch.lxrin.ql.model.EntityModel\n");
        s.append("            .builder(").append(type).append(".class, ").append(lit(d.table())).append(")\n");
        if (!d.schema().isEmpty()) {
            s.append("            .schema(").append(lit(d.schema())).append(")\n");
        }
        if (d.sequence() != null) {
            s.append("            .sequence(").append(lit(d.sequence())).append(")\n");
        }
        if (d.listener() != null) {
            s.append("            .listener(").append(d.listener()).append(".class)\n");
        }
        for (Column c : d.columns()) {
            s.append("            .column(").append(lit(c.property())).append(", ").append(lit(c.nativeName())).append(", ")
                    .append(c.type()).append(".class, ").append(c.notNull()).append(", ").append(c.length()).append(", ")
                    .append(c.id()).append(", ").append(c.insertable()).append(", ").append(c.updatable()).append(", ")
                    .append(c.unique()).append(")\n");
        }
        if (d.version() != null) {
            s.append("            .version(").append(lit(d.version())).append(")\n");
        }
        for (Relation r : d.relations()) {
            s.append("            .relation(").append(lit(r.name())).append(", ch.lxrin.ql.model.RelationKind.").append(r.kind()).append(", ")
                    .append(r.target().getQualifiedName()).append(".class, ").append(lit(r.localColumn())).append(", ")
                    .append(lit(r.targetColumn())).append(", ").append(lit(r.joinTable())).append(", ").append(lit(r.joinColumn()))
                    .append(", ").append(lit(r.inverseJoinColumn())).append(")\n");
        }
        s.append("            .entityFactory(").append(d.flatName()).append("_Entity::new)\n");
        s.append("            .aliasFactory(").append(name).append("::new)\n");
        s.append("            .build();\n\n");

        for (Column c : d.columns()) {
            s.append("    /** Column {@code ").append(c.nativeName()).append("}").append(c.id() ? ", the key" : "").append(". */\n");
            s.append("    public final ch.lxrin.ql.model.QlColumn<").append(c.type()).append("> ").append(c.property()).append(";\n");
        }
        s.append("\n    /** The query model with the table name as alias. */\n");
        s.append("    public ").append(name).append("() {\n        this(").append(lit(d.table())).append(");\n    }\n\n");
        s.append("    /** The query model with the given alias: {@code ").append(d.table()).append(" alias}. */\n");
        s.append("    public ").append(name).append("(String alias) {\n        super(MODEL, alias);\n");
        for (Column c : d.columns()) {
            s.append("        this.").append(c.property()).append(" = column(").append(c.index()).append(");\n");
        }
        s.append("    }\n");
        for (Relation r : d.relations()) {
            String target = modelName.apply(r.target());
            s.append("\n    /** The relation {@code ").append(r.name()).append("}, for {@code joinImplicit(..)}. */\n");
            s.append("    public ch.lxrin.ql.model.Relation<").append(target).append("> ").append(r.name()).append("() {\n");
            s.append("        return relation(").append(r.index()).append(");\n    }\n");
        }
        s.append("}\n");
        QlProcessor.writeFile(filer, qualified(d, name), d.type(), s.toString());
    }

    static void writeEntity(Filer filer, Definition d) throws IOException {
        String type = d.type().getQualifiedName().toString();
        String name = d.flatName() + "_Entity";
        StringBuilder s = header(d);
        s.append("/** The entity implementation of {@link ").append(type).append("}; created by the repository. */\n")
                .append(GENERATED)
                .append("final class ").append(name).append(" extends ch.lxrin.ql.entity.EntityObject<").append(type).append("> implements ")
                .append(type).append(" {\n\n");
        s.append("    ").append(name).append("() {\n        super(").append(d.flatName()).append("_.MODEL);\n    }\n");
        for (Column c : d.columns()) {
            s.append("\n    @Override\n    public ").append(c.type()).append(' ').append(c.property()).append("() {\n");
            s.append("        return qlGet(").append(c.index()).append(");\n    }\n");
        }
        for (Accessor a : d.accessors()) {
            String method = a.method().getSimpleName().toString();
            Column c = a.column();
            if (a.setter()) {
                String param = a.method().getParameters().getFirst().getSimpleName().toString();
                s.append("\n    @Override\n    public void ").append(method).append('(').append(c.type()).append(' ').append(param).append(") {\n");
                s.append("        qlSet(").append(c.index()).append(", ").append(param).append(");\n    }\n");
            }
            else {
                s.append("\n    @Override\n    public ").append(c.type()).append(' ').append(method).append("() {\n");
                s.append("        return qlGet(").append(c.index()).append(");\n    }\n");
            }
        }
        for (Relation r : d.relations()) {
            boolean single = r.kind().equals("MANY_TO_ONE") || r.kind().equals("ONE_TO_ONE");
            s.append("\n    @Override\n    public ").append(r.returnType()).append(' ').append(r.name()).append("() {\n");
            s.append("        return ").append(single ? "qlOne(" : "qlMany(").append(r.index()).append(");\n    }\n");
        }
        s.append("}\n");
        QlProcessor.writeFile(filer, qualified(d, name), d.type(), s.toString());
    }

    private static StringBuilder header(Definition d) {
        StringBuilder s = new StringBuilder();
        if (!d.packageName().isEmpty()) {
            s.append("package ").append(d.packageName()).append(";\n\n");
        }
        return s;
    }

    private static String qualified(Definition d, String name) {
        return d.packageName().isEmpty() ? name : d.packageName() + "." + name;
    }

    private static String lit(String value) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                default -> sb.append(c);
            }
        }
        return sb.append('"').toString();
    }
}
