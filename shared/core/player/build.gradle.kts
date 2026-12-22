plugins {
    id("arclight.kmp.library")
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:core:model"))
        api(libs.kotlinx.coroutines.core)
    }
}
