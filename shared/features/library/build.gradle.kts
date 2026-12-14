plugins {
    id("arclight.kmp.feature")
}

kotlin {
    sourceSets.commonMain.dependencies {
        implementation(project(":shared:core:storage"))
        api(project(":shared:core:player"))
    }
}
