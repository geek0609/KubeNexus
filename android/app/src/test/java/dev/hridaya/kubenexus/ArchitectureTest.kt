package dev.hridaya.kubenexus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Keeps the modules' layering honest. The domain and core modules are plain Kotlin, so the
 * compiler already stops them depending on Android or the data layer; the app module has to
 * depend on :data for dependency injection, so its imports are checked here instead.
 */
class ArchitectureTest {

    private data class Import(val from: String, val to: String, val text: String)

    /** The composition root, which starts the data layer and so may name it. */
    private val compositionRoot = "KubeNexusApp.kt"

    @Test
    fun `the UI never reaches into the data layer`() {
        val reached = importsOf("app", "dev.hridaya.kubenexus")
            .filter { it.to == "data" && !it.text.startsWith(compositionRoot) }
        assertEquals(emptyList<String>(), reached.map { it.text })
    }

    @Test
    fun `feature packages do not depend on each other in a circle`() {
        val circular = listOf("app" to "presentation", "domain" to "domain", "data" to "data")
            .flatMap { (module, layer) -> circular(importsOf(module, "dev.hridaya.kubenexus.$layer")) }
        assertEquals(emptyList<String>(), circular.map { it.text })
    }

    /** What is left once every import from or to a package that is in no circle is dropped. */
    private fun circular(imports: List<Import>): List<Import> {
        val left = imports.filter { import ->
            imports.any { it.from == import.to } && imports.any { it.to == import.from }
        }
        return if (left.size == imports.size) left else circular(left)
    }

    /** The imports of a [module] between the packages directly under [root]. */
    private fun importsOf(module: String, root: String): List<Import> {
        // Unit tests run with the module directory as the working directory.
        val sources = File("../$module/src/main/java/${root.replace('.', '/')}")
        assertTrue("sources not found at ${sources.absolutePath}", sources.isDirectory)
        return sources.walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
            val from = file.relativeTo(sources).path.substringBefore('/')
            file.readLines().filter { it.startsWith("import $root.") }.map {
                val name = it.removePrefix("import $root.")
                Import(from, to = name.substringBefore('.'), text = "${file.relativeTo(sources)}: $name")
            }.filter { it.from != it.to }
        }.toList()
    }
}
