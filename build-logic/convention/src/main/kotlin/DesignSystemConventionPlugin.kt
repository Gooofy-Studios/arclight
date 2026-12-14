import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.register
import java.io.File

interface DesignSystemExtension {
    val tokens: RegularFileProperty
    val icons: DirectoryProperty
    val composePackage: Property<String>
    val composeDirectory: DirectoryProperty
    val swiftFile: RegularFileProperty
    val xcassetsIconsDirectory: DirectoryProperty
}

class DesignSystemConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val extension = extensions.create<DesignSystemExtension>("designSystem")
        tasks.register<GenerateThemeTask>("generateTheme") {
            description = "Generates the Compose and SwiftUI themes from design/tokens.json and design/icons."
            configure(extension)
        }
        tasks.register<CheckThemeTask>("checkTheme") {
            description = "Fails when the generated themes are out of date with the design folder."
            configure(extension)
        }
        Unit
    }

    private fun ThemeTask.configure(extension: DesignSystemExtension) {
        group = "design"
        tokens.set(extension.tokens)
        icons.set(extension.icons)
        composePackage.set(extension.composePackage)
        composeDirectory.set(extension.composeDirectory)
        swiftFile.set(extension.swiftFile)
        xcassetsIconsDirectory.set(extension.xcassetsIconsDirectory)
        rootDirectory.set(project.rootProject.layout.projectDirectory)
        doNotTrackState("Writes into source folders")
    }
}

abstract class ThemeTask : DefaultTask() {
    @get:InputFile abstract val tokens: RegularFileProperty
    @get:InputDirectory abstract val icons: DirectoryProperty
    @get:Input abstract val composePackage: Property<String>
    @get:Internal abstract val composeDirectory: DirectoryProperty
    @get:Internal abstract val swiftFile: RegularFileProperty
    @get:Internal abstract val xcassetsIconsDirectory: DirectoryProperty
    @get:Internal abstract val rootDirectory: DirectoryProperty

    @get:Internal protected val xcassetsIcons: File get() = xcassetsIconsDirectory.get().asFile

    protected fun generatedFiles(): Map<File, String> {
        val designTokens = readDesignTokens(tokens.get().asFile)
        val svgIcons = readSvgIcons(icons.get().asFile)
        val composeDir = composeDirectory.get().asFile
        return buildMap {
            put(composeDir.resolve("ArclightTokens.kt"), composeTokensSource(composePackage.get(), designTokens))
            put(composeDir.resolve("ArclightIcons.kt"), composeIconsSource(composePackage.get(), svgIcons))
            put(swiftFile.get().asFile, swiftTokensSource(designTokens, svgIcons))
            xcassetsIconFiles(svgIcons).forEach { (path, content) -> put(xcassetsIcons.resolve(path), content) }
        }
    }
}

abstract class GenerateThemeTask : ThemeTask() {
    @TaskAction
    fun generate() {
        val files = generatedFiles()
        xcassetsIcons.deleteRecursively()
        files.forEach { (file, content) ->
            file.parentFile.mkdirs()
            file.writeText(content)
        }
        logger.lifecycle("Generated ${files.size} theme files")
    }
}

abstract class CheckThemeTask : ThemeTask() {
    @TaskAction
    fun check() {
        val expected = generatedFiles()
        val stale = expected.filter { (file, content) -> !file.exists() || file.readText() != content }.keys
        val extra = xcassetsIcons.walkTopDown().filter { it.isFile && it.name != ".DS_Store" && it !in expected }.toList()
        if (stale.isNotEmpty() || extra.isNotEmpty()) {
            val root = rootDirectory.get().asFile
            val listed = (stale + extra).joinToString("\n") { "  " + it.relativeTo(root) }
            throw GradleException("Generated theme files are out of date. Run ./gradlew generateTheme.\n$listed")
        }
    }
}
