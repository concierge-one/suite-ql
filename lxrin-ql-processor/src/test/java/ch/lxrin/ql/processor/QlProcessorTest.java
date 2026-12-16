package ch.lxrin.ql.processor;

import org.junit.jupiter.api.Test;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QlProcessorTest {

    private static final String IMPORTS = "package p;\nimport ch.lxrin.ql.annotation.*;\nimport java.util.List;\n";

    @Test
    void generatesModelAndEntity() throws IOException {
        Result r = compile("""
                @QlTable("uc")
                public interface Uc {
                    interface NativeNames { String UC_NR = "uc_nr"; }
                    @Id @Sequence @Column(NativeNames.UC_NR) Long ucNr();
                    @Column(notNull = true) String displayName();
                    @Column(value = "invoice_no", notNull = true, length = 30, unique = true) String invoiceNo();
                    @Version @Column(notNull = true) Long version();
                    void setKey(Long key);
                    void setDisplayName(String name);
                    default String label() { return displayName(); }
                }
                """);
        assertEquals("", r.errors());
        String model = r.source("p/Uc_.java");
        assertTrue(model.contains(".column(\"displayName\", \"display_name\", java.lang.String.class, true, 0, false, true, true, false)"), model);
        assertTrue(model.contains(".column(\"invoiceNo\", \"invoice_no\", java.lang.String.class, true, 30, false, true, true, true)"), model);
        assertTrue(model.contains(".sequence(\"\")"), model);
        assertTrue(model.contains(".version(\"version\")"), model);
        assertTrue(model.contains("public final ch.lxrin.ql.model.QlColumn<java.lang.Long> ucNr;"), model);
        String entity = r.source("p/Uc_Entity.java");
        assertTrue(entity.contains("public void setKey(java.lang.Long key) {\n        qlSet(0, key);"), entity);
    }

    @Test
    void reportsMistakesOnTheMethod() throws IOException {
        Result r = compile("""
                @QlTable("uc")
                public interface Uc {
                    @Id @Column("uc_nr") long ucNr();
                    @Sequence @Column("name") String name();
                    @Column("data") Object data();
                    @ManyToOne(column = "text_nr") Uc parent();
                    @OneToMany(mappedBy = "x") List<String> children();
                    void setNam(String name);
                    void setName(Long name);
                    String something();
                }
                """);
        String errors = r.errors();
        assertTrue(errors.contains("Use the wrapper type (Long)"), errors);
        assertTrue(errors.contains("@Sequence belongs on the @Id column"), errors);
        assertTrue(errors.contains("Unsupported column type java.lang.Object"), errors);
        assertTrue(errors.contains("declare the foreign key column with @Column"), errors);
        assertTrue(errors.contains("@OneToMany returns a List of the target entity"), errors);
        assertTrue(errors.contains("setNam(..) sets no column"), errors);
        assertTrue(errors.contains("setName(..) takes a java.lang.String"), errors);
        assertTrue(errors.contains("something() is neither a @Column"), errors);
    }

    @Test
    void versionRules() throws IOException {
        Result r = compile("""
                @QlTable("uc")
                public interface Uc {
                    @Id @Version @Column("uc_nr") Long ucNr();
                    @Version @Column("v1") Integer v1();
                    @Version @Column("v2") Long v2();
                    @Version @Column("v3") Long v3();
                    @Version Long v4();
                }
                """);
        String errors = r.errors();
        assertTrue(errors.contains("@Version belongs on a Long column that is not the @Id"), errors);
        assertTrue(errors.contains("Only one @Version column per table; v2() is already the @Version"), errors);
        assertTrue(errors.contains("@Version needs @Column on the same method"), errors);
    }

    @Test
    void refusesClasses() throws IOException {
        Result r = compile("""
                @QlTable("uc")
                public class Uc {
                }
                """);
        assertTrue(r.errors().contains("@QlTable belongs on an interface"), r.errors());
    }

    private record Result(Path out, List<Diagnostic<? extends JavaFileObject>> diagnostics) {
        String errors() {
            return diagnostics.stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                    .map(d -> d.getMessage(null)).collect(Collectors.joining("\n"));
        }

        String source(String path) throws IOException {
            return Files.readString(out.resolve(path));
        }
    }

    private static Result compile(String body) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        Path out = Files.createTempDirectory("ql-processor");
        try (StandardJavaFileManager files = compiler.getStandardFileManager(diagnostics, null, null)) {
            files.setLocation(StandardLocation.CLASS_OUTPUT, List.of(out.toFile()));
            files.setLocation(StandardLocation.SOURCE_OUTPUT, List.of(out.toFile()));
            files.setLocation(StandardLocation.CLASS_PATH,
                    List.of(System.getProperty("java.class.path").split(File.pathSeparator)).stream().map(File::new).toList());
            JavaFileObject source = new SimpleJavaFileObject(URI.create("string:///p/Uc.java"), JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return IMPORTS + body;
                }
            };
            JavaCompiler.CompilationTask task = compiler.getTask(null, files, diagnostics, List.of("-proc:full"), null, List.of(source));
            task.setProcessors(List.of(new QlProcessor()));
            task.call();
        }
        return new Result(out, diagnostics.getDiagnostics());
    }
}
