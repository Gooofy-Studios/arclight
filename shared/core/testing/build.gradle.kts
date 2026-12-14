plugins {
    id("arclight.kmp.library")
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:core:common"))
        api(project(":shared:core:model"))
        api(project(":shared:core:player"))
        api(project(":shared:core:storage"))
        api(libs.kotlinx.coroutines.test)
        api(libs.lifecycle.viewmodel)
    }
}
