package ch.lxrin.ql.it.restart;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/** An application whose classes are only visible to its own class loader (see {@code DevToolsIT}). */
@SpringBootApplication(proxyBeanMethods = false)
public class RestartApp {
}
