import com.android.build.api.dsl.VariantDimension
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
    sourceSets.getByName("main").assets.srcDirs(rootProject.file("design/fonts"), rootProject.file("design/licenses"))
    val services = Properties().apply {
        listOf("Services.xcconfig", "Services.local.xcconfig").map(rootProject::file).filter { it.exists() }.forEach { file -> file.reader().use(::load) }
    }
    fun VariantDimension.service(field: String, key: String) = buildConfigField("String", field, "\"${services.getProperty(key)}\"")
    defaultConfig.service("SENTRY_DSN", "SENTRY_ANDROID_DSN")
    buildTypes {
        getByName("debug") {
            service("REVENUECAT_KEY", "REVENUECAT_TEST_KEY")
            service("SUPABASE_PROJECT", "SUPABASE_DEV_PROJECT")
            service("SUPABASE_KEY", "SUPABASE_DEV_KEY")
            service("TRAKT_CLIENT_ID", "TRAKT_DEV_CLIENT_ID")
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            service("REVENUECAT_KEY", "REVENUECAT_GOOGLE_KEY")
            service("SUPABASE_PROJECT", "SUPABASE_PROD_PROJECT")
            service("SUPABASE_KEY", "SUPABASE_PROD_KEY")
            service("TRAKT_CLIENT_ID", "TRAKT_PROD_CLIENT_ID")
        }
    }
}

dependencies {
    implementation(project(":shared:umbrella"))
    implementation(project(":shared:core:network"))
    implementation(project(":ui-compose"))
    implementation(libs.activity.compose)
    implementation(libs.browser)
    implementation(libs.coil.compose)
    implementation(libs.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui.compose)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.cast)
    implementation(libs.mediarouter)
    implementation(libs.revenuecat)
    implementation(libs.sentry.android)
    implementation(libs.libsodium)
    implementation(libs.zxing)
    implementation(libs.tweetnacl)
    implementation(files("ffmpeg/libs/media3-decoder-ffmpeg.aar"))
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.kotlinx.coroutines.test)
}
