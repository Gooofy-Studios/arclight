plugins {
    id("arclight.kmp.compose")
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:core:common"))
        api(project(":shared:core:model"))
        api(project(":shared:features:sources"))
        api(project(":shared:features:library"))
        api(project(":shared:features:settings"))
        api(project(":shared:features:playback"))
        api(project(":shared:features:pro"))
        api(project(":shared:features:account"))
        api(project(":shared:features:profiles"))
        api(project(":shared:features:trakt"))
        implementation(compose.runtime)
        implementation(compose.foundation)
        implementation(compose.components.resources)
        api(compose.material3)
        implementation(libs.compose.ui.backhandler)
        implementation(libs.lifecycle.runtime.compose)
        implementation(libs.coil.compose)
        implementation(libs.coil.network.ktor)
    }
}

compose.resources {
    packageOfResClass = "studio.gooofy.arclight.ui.resources"
}
