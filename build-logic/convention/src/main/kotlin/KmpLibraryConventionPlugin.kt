import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.get
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        pluginManager.apply("com.android.kotlin.multiplatform.library")

        extensions.configure<KotlinMultiplatformExtension> {
            iosArm64()
            iosSimulatorArm64()
            (this as org.gradle.api.plugins.ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                namespace = "studio.gooofy.arclight." + path.removePrefix(":").replace(":", ".").replace("-", "")
                compileSdk {
                    version = release(intVersion("androidCompileSdk")) { minorApiLevel = intVersion("androidCompileSdkMinor") }
                }
                minSdk = intVersion("androidMinSdk")
                withHostTest {}
            }
            sourceSets["commonTest"].dependencies {
                implementation(kotlin("test"))
                implementation(library("kotlinx-coroutines-test"))
            }
            compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }
}
