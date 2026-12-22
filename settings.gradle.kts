pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "arclight"

include(
    ":shared:core:common",
    ":shared:core:model",
    ":shared:core:network",
    ":shared:core:storage",
    ":shared:core:player",
    ":shared:core:testing",
    ":shared:sources:embycommon",
    ":shared:sources:emby",
    ":shared:sources:jellyfin",
    ":shared:sources:plex",
    ":shared:features:sources",
    ":shared:features:library",
    ":shared:features:playback",
    ":shared:features:settings",
    ":shared:features:pro",
    ":shared:features:account",
    ":shared:features:profiles",
    ":shared:features:cast",
    ":shared:features:trakt",
    ":shared:umbrella",
    ":ui-compose",
    ":androidApp",
)
