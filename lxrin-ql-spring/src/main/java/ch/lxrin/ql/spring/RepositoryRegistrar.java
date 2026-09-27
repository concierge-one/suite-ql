package ch.lxrin.ql.spring;

import ch.lxrin.ql.repository.ReadOnlyRepository;
import ch.lxrin.ql.repository.TableRepository;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.ResourceLoaderAware;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.util.ClassUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Registers LxrinQL repositories as beans: from {@link EnableLxrinRepositories} or from the generated index.
 * Classes and index files are loaded with the bean factory's class loader, not with the class loader of this
 * library: under Spring Boot DevTools, the application's classes are only visible to the restart class loader.
 */
final class RepositoryRegistrar implements ImportBeanDefinitionRegistrar, BeanClassLoaderAware, ResourceLoaderAware {

    static final String INDEX = "META-INF/lxrin-ql/repositories";

    private static final Log LOG = LogFactory.getLog(RepositoryRegistrar.class);

    private ClassLoader classLoader = ClassUtils.getDefaultClassLoader();
    private ResourceLoader resourceLoader;

    @Override
    public void setBeanClassLoader(ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    @Override
    public void setResourceLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    @Override
    public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
        Map<String, Object> attributes = metadata.getAnnotationAttributes(EnableLxrinRepositories.class.getName());
        String[] packages = attributes == null ? new String[0] : (String[]) attributes.get("basePackages");
        if (packages.length == 0) packages = new String[]{ClassUtils.getPackageName(metadata.getClassName())};
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        if (resourceLoader != null) scanner.setResourceLoader(resourceLoader);
        scanner.addIncludeFilter(new AssignableTypeFilter(TableRepository.class));
        scanner.addIncludeFilter(new AssignableTypeFilter(ReadOnlyRepository.class));
        Set<String> classes = new LinkedHashSet<>();
        for (String p : packages) {
            for (BeanDefinition candidate : scanner.findCandidateComponents(p)) classes.add(candidate.getBeanClassName());
        }
        register(registry, classes, classLoader);
    }

    /** Registers the repositories of the generated index files visible to the given (the bean factory's) class loader. */
    static void registerIndexed(BeanDefinitionRegistry registry, ClassLoader loader) {
        Set<String> classes = new LinkedHashSet<>();
        try {
            Enumeration<URL> urls = loader.getResources(INDEX);
            while (urls.hasMoreElements()) {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(urls.nextElement().openStream(), StandardCharsets.UTF_8))) {
                    in.lines().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#")).forEach(classes::add);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        register(registry, classes, loader);
    }

    private static void register(BeanDefinitionRegistry registry, Set<String> classes, ClassLoader loader) {
        for (String className : classes) {
            Class<?> type;
            try {
                type = ClassUtils.forName(className, loader);
            } catch (ClassNotFoundException | LinkageError e) {
                LOG.warn("LxrinQL repository " + className + " is listed in " + INDEX + " but cannot be loaded with "
                        + loader + "; it is not registered as a bean", e);
                continue;
            }
            if (java.lang.reflect.Modifier.isAbstract(type.getModifiers()) || alreadyDefined(registry, type)) continue;
            RootBeanDefinition definition = new RootBeanDefinition(type);
            definition.setAutowireMode(RootBeanDefinition.AUTOWIRE_CONSTRUCTOR);
            registry.registerBeanDefinition(beanName(type), definition);
        }
    }

    private static boolean alreadyDefined(BeanDefinitionRegistry registry, Class<?> type) {
        for (String name : registry.getBeanDefinitionNames()) {
            if (type.getName().equals(registry.getBeanDefinition(name).getBeanClassName())) return true;
        }
        return false;
    }

    private static String beanName(Class<?> type) {
        String simple = type.getSimpleName();
        return Character.toLowerCase(simple.charAt(0)) + simple.substring(1);
    }
}
