plugins {
    id("arclight.kmp.feature")
}

kotlin {
    sourceSets.commonMain.dependencies {
        implementation(project(":shared:core:storage"))
        implementation(project(":shared:core:network"))
        implementation(project.dependencies.platform(libs.supabase.bom))
        implementation(libs.supabase.auth)
        implementation(libs.supabase.functions)
        implementation(libs.libsodium)
    }
}
