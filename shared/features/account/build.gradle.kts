plugins {
    id("arclight.kmp.feature")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(project(":shared:core:storage"))
        implementation(project(":shared:core:network"))
        implementation(project.dependencies.platform(libs.supabase.bom))
        implementation(libs.supabase.auth)
        implementation(libs.supabase.functions)
        implementation(libs.supabase.postgrest)
        implementation(libs.supabase.realtime)
        implementation(libs.libsodium)
        implementation(libs.kotlinx.serialization.json)
    }
}
