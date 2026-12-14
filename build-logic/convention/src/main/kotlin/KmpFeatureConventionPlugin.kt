import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.get
import org.gradle.kotlin.dsl.project
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class KmpFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("arclight.kmp.library")

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets["commonMain"].dependencies {
                implementation(project(":shared:core:common"))
                implementation(project(":shared:core:model"))
                implementation(library("kotlinx-coroutines-core"))
                implementation(library("koin-core"))
                implementation(library("koin-core-viewmodel"))
                api(library("lifecycle-viewmodel"))
            }
            sourceSets["commonTest"].dependencies {
                implementation(project(":shared:core:testing"))
            }
        }
    }
}
