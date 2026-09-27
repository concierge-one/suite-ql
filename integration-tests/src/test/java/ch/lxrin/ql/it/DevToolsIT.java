package ch.lxrin.ql.it;

import ch.lxrin.ql.beans.BEANS;
import ch.lxrin.ql.repository.TableRepository;
import ch.lxrin.ql.runtime.QueryContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The generated repositories are registered when the application's classes and index are only visible to a child
 * class loader, as with the restart class loader of Spring Boot DevTools: the library is loaded by the parent
 * (base) class loader, the application by the child, which is the thread context class loader of the start.
 */
class DevToolsIT {

    @BeforeAll
    static void schema() {
        Postgres.migrateItSchema();
    }

    @AfterEach
    void reset() {
        QueryContext.setDefault(null);
        BEANS.reset();
    }

    @Test
    void repositoriesOfTheRestartClassLoaderAreRegistered() throws Exception {
        URL[] urls = Arrays.stream(System.getProperty("lxrin.restartApp").split(File.pathSeparator))
                .map(p -> {
                    try {
                        return new File(p).toURI().toURL();
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                })
                .toArray(URL[]::new);
        try (URLClassLoader restart = new URLClassLoader("restart", urls, DevToolsIT.class.getClassLoader())) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName("ch.lxrin.ql.it.restart.RestartApp"),
                    "the application is not visible to the library's class loader");
            Class<?> app = restart.loadClass("ch.lxrin.ql.it.restart.RestartApp");

            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            thread.setContextClassLoader(restart);
            try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(app)
                    .properties("spring.datasource.url=" + Postgres.jdbcUrl(),
                            "spring.datasource.username=" + Postgres.user(),
                            "spring.datasource.password=" + Postgres.password())
                    .run()) {
                assertSame(restart, ctx.getBeanFactory().getBeanClassLoader());
                assertTrue(ctx.containsBean("restartNoteRepository"), "repository from the restart class loader's index");
                TableRepository<?, ?, ?> notes = (TableRepository<?, ?, ?>) ctx.getBean("restartNoteRepository");
                assertSame(restart, notes.getClass().getClassLoader());
                assertTrue(notes.count() >= 0);
                assertTrue(ctx.containsBean("noteRepository"), "repository from the parent class loader's index");
            } finally {
                thread.setContextClassLoader(previous);
            }
        }
    }
}
