plugins {
    id("arclight.kmp.library")
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:sources:embycommon"))
        implementation(project(":shared:core:network"))
    }
}
