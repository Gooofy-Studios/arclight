plugins {
    id("arclight.kmp.library")
    alias(libs.plugins.skie)
}

val exported = listOf(
    ":shared:core:common",
    ":shared:core:model",
    ":shared:core:player",
    ":shared:features:sources",
    ":shared:features:library",
    ":shared:features:playback",
    ":shared:features:settings",
    ":shared:features:pro",
    ":shared:features:account",
    ":shared:features:profiles",
    ":shared:features:cast",
    ":shared:features:trakt",
)

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
            exported.forEach { export(project(it)) }
            export(libs.lifecycle.viewmodel)
        }
    }

    sourceSets.commonMain.dependencies {
        exported.forEach { api(project(it)) }
        implementation(project(":shared:core:network"))
        implementation(project(":shared:core:storage"))
        implementation(project(":shared:sources:emby"))
        implementation(project(":shared:sources:jellyfin"))
        implementation(project(":shared:sources:plex"))
        api(libs.koin.core)
    }

    sourceSets.commonTest.dependencies {
        implementation(project(":shared:core:testing"))
    }
}
