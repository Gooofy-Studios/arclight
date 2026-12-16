plugins {
    id("arclight.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:sources:embycommon"))
        implementation(project(":shared:core:network"))
        implementation(libs.kotlinx.serialization.json)
    }
}
