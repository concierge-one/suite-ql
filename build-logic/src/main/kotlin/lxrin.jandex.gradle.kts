// Writes META-INF/jandex.idx into the jar, like the jandex-maven-plugin of Scout modules: Eclipse Scout only finds
// the beans (config properties, @ApplicationScoped classes) of jars that carry an index.
import org.jboss.jandex.IndexWriter
import org.jboss.jandex.Indexer

plugins {
    java
}

abstract class JandexIndex : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val classes: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun index() {
        val indexer = Indexer()
        classes.asFileTree.matching { include("**/*.class") }.files.sorted().forEach { file ->
            file.inputStream().use { indexer.index(it) }
        }
        val target = outputDir.get().file("META-INF/jandex.idx").asFile
        target.parentFile.mkdirs()
        target.outputStream().use { IndexWriter(it).write(indexer.complete()) }
    }
}

val jandex = tasks.register<JandexIndex>("jandex") {
    classes.from(sourceSets.main.map { it.output.classesDirs })
    outputDir.set(layout.buildDirectory.dir("generated/jandex"))
}

sourceSets.main {
    output.dir(mapOf("builtBy" to jandex), jandex.flatMap { it.outputDir })
}
