plugins {
    id("arclight.kmp.feature")
}

kotlin {
    sourceSets.commonMain.dependencies {
        implementation(project(":shared:core:storage"))
        implementation(libs.libsodium)
    }
}
