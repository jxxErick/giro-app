package br.dev.erick.giro

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.Test
import kotlin.test.assertTrue

/** Locks the layer folders and naming rules from docs/04-code-standards.md. */
class ArchitectureTest {

    private val root = "br.dev.erick.giro"

    private val classes: JavaClasses = ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .withImportOption { location -> !location.contains("UnitTest") }
        .importPackages(root)

    private val appClasses = classes.filter { !it.packageName.startsWith("$root.engine") }

    private val layers = setOf("config", "dto", "exception", "model", "repository", "service", "ui", "viewmodel")
    private val uiFolders = setOf("chart", "component", "navigation", "screen", "theme")
    private val rootClasses = setOf("GiroApp", "MainActivity", "BuildConfig", "R", "ComposableSingletons")

    @Test
    fun `the app classes are imported`() {
        assertTrue(appClasses.any { it.name == "$root.MainActivity" }, "ArchUnit did not see the app classes")
    }

    @Test
    fun `app code lives only in layer folders`() {
        val offenders = appClasses.mapNotNull { javaClass ->
            val pkg = javaClass.packageName
            when {
                pkg == root -> javaClass.takeUnless { topName(it) in rootClasses }?.name
                else -> pkg.removePrefix("$root.").substringBefore('.').takeUnless { it in layers }
            }
        }.toSet()
        assertTrue(offenders.isEmpty(), "Outside the layer folders: $offenders")
    }

    @Test
    fun `ui has only screen, component, chart, theme and navigation folders`() {
        val offenders = appClasses
            .map { it.packageName }
            .filter { it.startsWith("$root.ui.") }
            .map { it.removePrefix("$root.ui.").substringBefore('.') }
            .filter { it !in uiFolders }
            .toSet()
        assertTrue(offenders.isEmpty(), "Unknown ui folders: $offenders")
    }

    @Test
    fun `layer classes carry the layer suffix`() {
        val suffixes = mapOf("service" to "Service", "viewmodel" to "ViewModel", "repository" to "Repository")
        val offenders = appClasses
            .filter { it.isTopLevelClass && isHandWritten(it) }
            .filter { javaClass ->
                val layer = javaClass.packageName.removePrefix("$root.").substringBefore('.')
                val suffix = suffixes[layer] ?: return@filter false
                !javaClass.simpleName.endsWith(suffix)
            }
            .map { it.name }
        assertTrue(offenders.isEmpty(), "Missing layer suffix: $offenders")
    }

    @Test
    fun `lower layers never reach the ui or the view models`() {
        noClasses().that()
            .resideInAnyPackage("$root.model..", "$root.dto..", "$root.repository..", "$root.service..", "$root.config..", "$root.engine..")
            .should().dependOnClassesThat().resideInAnyPackage("$root.ui..", "$root.viewmodel..")
            .allowEmptyShould(true)
            .check(classes)
    }

    @Test
    fun `engine never depends on the app`() {
        noClasses().that().resideInAPackage("$root.engine..")
            .should().dependOnClassesThat().resideInAnyPackage(
                *layers.map { "$root.$it.." }.toTypedArray(),
            )
            .allowEmptyShould(true)
            .check(classes)
    }

    private fun topName(javaClass: JavaClass) = javaClass.name.removePrefix("$root.")
        .substringBefore('$')

    // Kotlin file facades (FooKt) and Room/Compose generated classes are not hand-written types.
    private fun isHandWritten(javaClass: JavaClass) =
        !javaClass.simpleName.endsWith("Kt") && !javaClass.simpleName.contains('_') &&
            !javaClass.simpleName.startsWith("ComposableSingletons")
}
