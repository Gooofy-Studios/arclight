plugins {
    id("arclight.kmp.compose")
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:core:common"))
        api(project(":shared:core:model"))
        api(project(":shared:features:sources"))
        api(project(":shared:features:library"))
        implementation(compose.runtime)
        implementation(compose.foundation)
        api(compose.material3)
        implementation(compose.materialIconsExtended)
        implementation(libs.lifecycle.runtime.compose)
        implementation(libs.coil.compose)
        implementation(libs.coil.network.ktor)
    }
}
