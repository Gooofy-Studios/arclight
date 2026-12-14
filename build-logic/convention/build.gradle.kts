plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.compose.compiler.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "arclight.kmp.library"
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("kmpFeature") {
            id = "arclight.kmp.feature"
            implementationClass = "KmpFeatureConventionPlugin"
        }
        register("kmpCompose") {
            id = "arclight.kmp.compose"
            implementationClass = "KmpComposeConventionPlugin"
        }
        register("designSystem") {
            id = "arclight.design.system"
            implementationClass = "DesignSystemConventionPlugin"
        }
        register("androidApplication") {
            id = "arclight.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
    }
}
