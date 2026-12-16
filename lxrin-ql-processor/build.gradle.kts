plugins {
    id("lxrin.java-conventions")
    id("lxrin.publish-conventions")
}

description = "LxrinQL annotation processor: generates the query model (Uc_) and the entity implementation for every @QlTable interface."

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(project(":lxrin-ql"))
    testRuntimeOnly(libs.junit.launcher)
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "ch.lxrin.ql.processor")
    }
}
