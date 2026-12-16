plugins {
    id("lxrin.java-conventions")
    id("lxrin.publish-conventions")
    id("lxrin.jandex")
}

description = "LxrinQL: a typed query language for Eclipse Scout and PostgreSQL. Entities are defined as annotated interfaces; queries run in the Scout transaction."

dependencies {
    api(libs.scout.server.jdbc)
    api(libs.scout.shared)
    api(libs.slf4j.api)

    testAnnotationProcessor(project(":lxrin-ql-processor"))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.postgresql)
    testImplementation(libs.testcontainers.postgresql)
    testRuntimeOnly(libs.slf4j.simple)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "ch.lxrin.ql")
    }
}

// Eclipse Scout scans the classpath roots that contain META-INF/scout.xml. Gradle keeps classes and resources in
// separate directories, so the tests run against the jar (classes, scout.xml and jandex.idx in one root) and the
// test resources are written into the test classes directory.
sourceSets.test {
    output.setResourcesDir(java.destinationDirectory)
}
tasks.test {
    classpath = files(tasks.jar) + (classpath - sourceSets.main.get().output)
}
