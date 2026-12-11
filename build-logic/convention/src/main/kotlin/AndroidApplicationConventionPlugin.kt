import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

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
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_21
                targetCompatibility = JavaVersion.VERSION_21
            }
            buildFeatures.compose = true
            buildFeatures.buildConfig = true
        }
    }
}
