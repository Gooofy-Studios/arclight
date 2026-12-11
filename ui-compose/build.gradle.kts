plugins {
    id("arclight.kmp.compose")
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:umbrella"))
        implementation(compose.runtime)
        implementation(compose.foundation)
        api(compose.material3)
        implementation(compose.materialIconsExtended)
        implementation(libs.lifecycle.runtime.compose)
        implementation(libs.coil.compose)
        implementation(libs.coil.network.ktor)
    }
}
