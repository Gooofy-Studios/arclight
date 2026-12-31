import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.util.Properties
import java.util.UUID
import javax.inject.Inject

private const val MAPPING_ID_FILE = "sentry-debug-meta.properties"
private const val MAPPING_ID_KEY = "io.sentry.ProguardUuids"

fun Project.configureSentryMappingUpload() {
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        val createId = tasks.register<CreateSentryMappingId>("createSentryMappingId")
        variant.sources.assets?.addGeneratedSourceDirectory(createId, CreateSentryMappingId::assets)
        val upload = tasks.register<UploadSentryMapping>("uploadSentryMapping") {
            mapping.set(variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE))
            idAssets.set(createId.flatMap { it.assets })
        }
        tasks.matching { it.name == "bundleRelease" }.configureEach { finalizedBy(upload) }
    }
}

@DisableCachingByDefault(because = "Every build needs its own ID")
abstract class CreateSentryMappingId : DefaultTask() {
    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    init {
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun create() = assets.file(MAPPING_ID_FILE).get().asFile.writeText("$MAPPING_ID_KEY=${UUID.randomUUID()}\n")
}

@DisableCachingByDefault(because = "Uploads to Sentry")
abstract class UploadSentryMapping @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mapping: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val idAssets: DirectoryProperty

    @TaskAction
    fun upload() {
        val result = exec.exec {
            isIgnoreExitValue = true
            commandLine("sh", "-c", UPLOAD, "sh", mappingId(), mapping.get().asFile.path)
        }
        if (result.exitValue != 0) logger.warn("warning: The mapping file was not uploaded, crash reports from this build will be unreadable")
    }

    private fun mappingId(): String =
        Properties().apply { idAssets.file(MAPPING_ID_FILE).get().asFile.reader().use(::load) }.getProperty(MAPPING_ID_KEY)

    private companion object {
        const val UPLOAD = "PATH=\"\$HOME/.local/bin:/opt/homebrew/bin:\$PATH\" sentry debug-files proguard upload --uuid \"\$1\" gooofy-studios/arclight-android \"\$2\""
    }
}
