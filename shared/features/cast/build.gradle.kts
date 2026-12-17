plugins {
    id("arclight.kmp.feature")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:core:storage"))
            api(project(":shared:core:player"))
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.network)
        }
    }
}
