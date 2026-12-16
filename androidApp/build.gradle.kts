import java.util.Properties

plugins {
    id("arclight.android.application")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "studio.gooofy.arclight.android"
    defaultConfig {
        applicationId = "com.gooofystudios.arclight"
    }
    sourceSets.getByName("main").assets.srcDir(rootProject.file("design/fonts"))
    val billing = Properties().apply { rootProject.file("Billing.xcconfig").reader().use(::load) }
    buildTypes {
        getByName("debug") { buildConfigField("String", "REVENUECAT_KEY", "\"${billing.getProperty("REVENUECAT_TEST_KEY")}\"") }
        getByName("release") { buildConfigField("String", "REVENUECAT_KEY", "\"${billing.getProperty("REVENUECAT_GOOGLE_KEY")}\"") }
    }
}

dependencies {
    implementation(project(":shared:umbrella"))
    implementation(project(":ui-compose"))
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui.compose)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.revenuecat)
    implementation(files("ffmpeg/libs/media3-decoder-ffmpeg.aar"))
}
