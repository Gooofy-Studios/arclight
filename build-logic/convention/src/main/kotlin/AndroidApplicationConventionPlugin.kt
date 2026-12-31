import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import java.util.Properties

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        extensions.configure<ApplicationExtension> {
            compileSdk {
                version = release(intVersion("androidCompileSdk")) { minorApiLevel = intVersion("androidCompileSdkMinor") }
            }
            defaultConfig {
                minSdk = intVersion("androidMinSdk")
                targetSdk = intVersion("androidTargetSdk")
                val appVersion = readProperties("Version.xcconfig")
                versionName = appVersion.getProperty("MARKETING_VERSION")
                versionCode = appVersion.getProperty("CURRENT_PROJECT_VERSION").toInt()
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_21
                targetCompatibility = JavaVersion.VERSION_21
            }
            buildFeatures.compose = true
            buildFeatures.buildConfig = true
            configureReleaseSigning(this)
        }
        configureSentryMappingUpload()
    }

    private fun Project.configureReleaseSigning(android: ApplicationExtension) {
        val properties = readProperties("local.properties")
        val storeFile = properties.getProperty("arclight.upload.storeFile") ?: return
        val upload = android.signingConfigs.create("upload") {
            this.storeFile = file(storeFile)
            storePassword = properties.getProperty("arclight.upload.storePassword")
            keyAlias = properties.getProperty("arclight.upload.keyAlias")
            keyPassword = properties.getProperty("arclight.upload.keyPassword")
        }
        android.buildTypes.getByName("release").signingConfig = upload
    }

    private fun Project.readProperties(fileName: String) = Properties().apply {
        rootProject.file(fileName).takeIf { it.exists() }?.reader()?.use(::load)
    }
}
