package studio.gooofy.arclight.features.settings.presentation

enum class License(val title: String, val file: String) {
    Apache("Apache License 2.0", "apache-2.0"),
    Mit("MIT License", "mit"),
    Lgpl("LGPL 2.1 or later", "lgpl-2.1"),
    Isc("ISC License", "isc"),
    Unlicense("The Unlicense", "unlicense"),
    Onest("SIL Open Font License 1.1", "OFL-Onest"),
    YoungSerif("SIL Open Font License 1.1", "OFL-YoungSerif"),
}

enum class AppPlatform { Apple, Android }

data class OpenSourceLibrary(
    val name: String,
    val license: License,
    val notice: String,
    val source: String,
    val platform: AppPlatform? = null,
) {
    fun fullText(licenseText: String): String =
        listOf(license.title, notice, licenseText.withoutHardWraps()).filter { it.isNotEmpty() }.joinToString("\n\n")
}

private fun String.withoutHardWraps(): String = split(BLANK_LINES)
    .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }
    .filter { it.isNotEmpty() }
    .joinToString("\n\n")

private val BLANK_LINES = Regex("""\n\s*\n""")

object OpenSourceLibraries {
    private val all = listOf(
        ffmpeg("without changes, as separate libraries inside the app", AppPlatform.Apple),
        ffmpeg("without changes, through the Media3 decoder extension", AppPlatform.Android),
        OpenSourceLibrary("AndroidX, Jetpack Compose and Media3", License.Apache, "Copyright The Android Open Source Project", "https://github.com/androidx", AppPlatform.Android),
        OpenSourceLibrary("AndroidX Lifecycle", License.Apache, "Copyright The Android Open Source Project", "https://github.com/androidx/androidx", AppPlatform.Apple),
        OpenSourceLibrary("Accompanist", License.Apache, "Copyright The Android Open Source Project", "https://github.com/google/accompanist", AppPlatform.Android),
        OpenSourceLibrary("Coil", License.Apache, "Copyright Coil Contributors", "https://github.com/coil-kt/coil", AppPlatform.Android),
        OpenSourceLibrary("Compose Multiplatform", License.Apache, "Copyright JetBrains s.r.o. and contributors", "https://github.com/JetBrains/compose-multiplatform", AppPlatform.Android),
        OpenSourceLibrary("cryptography-kotlin", License.Apache, "Copyright Oleg Yukhnevich", "https://github.com/whyoleg/cryptography-kotlin"),
        OpenSourceLibrary("Guava", License.Apache, "Copyright The Guava Authors", "https://github.com/google/guava", AppPlatform.Android),
        OpenSourceLibrary("Java Native Access", License.Apache, "Copyright Timothy Wall and contributors", "https://github.com/java-native-access/jna", AppPlatform.Android),
        OpenSourceLibrary("Kermit, Stately and SKIE", License.Apache, "Copyright Touchlab", "https://github.com/touchlab"),
        OpenSourceLibrary("Koin", License.Apache, "Copyright Koin and contributors", "https://github.com/InsertKoinIO/koin"),
        OpenSourceLibrary("Kotlin and kotlinx libraries", License.Apache, "Copyright JetBrains s.r.o. and contributors", "https://github.com/Kotlin"),
        OpenSourceLibrary("Ktor", License.Apache, "Copyright JetBrains s.r.o. and contributors", "https://github.com/ktorio/ktor"),
        OpenSourceLibrary("libdovi", License.Mit, "Copyright (c) quietvoid\n\nIncludes Rust crates used under the MIT License: anyhow, bitstream-io, bitvec, crc, funty, hashbrown, indexmap, itoa, memchr, radium, serde, serde_json, tinyvec and wyz.", "https://github.com/quietvoid/dovi_tool", AppPlatform.Apple),
        OpenSourceLibrary("libsodium", License.Isc, "Copyright (c) 2013-2026 Frank Denis", "https://github.com/jedisct1/libsodium"),
        OpenSourceLibrary("libsodium bindings for Kotlin", License.Apache, "Copyright Ugljesa Jovanovic", "https://github.com/ionspin/kotlin-multiplatform-libsodium"),
        OpenSourceLibrary("Multiplatform Settings", License.Apache, "Copyright Russell Wolf", "https://github.com/russhwolf/multiplatform-settings"),
        OpenSourceLibrary("OkHttp and Okio", License.Apache, "Copyright Square, Inc.", "https://github.com/square", AppPlatform.Android),
        OpenSourceLibrary("Okio", License.Apache, "Copyright Square, Inc.", "https://github.com/square/okio", AppPlatform.Apple),
        OpenSourceLibrary("Onest", License.Onest, "", "https://github.com/googlefonts/onest"),
        OpenSourceLibrary("RevenueCat", License.Mit, "Copyright (c) 2024 RevenueCat, Inc.", "https://github.com/RevenueCat/purchases-ios", AppPlatform.Apple),
        OpenSourceLibrary("RevenueCat", License.Mit, "Copyright (c) 2018 RevenueCat, Inc.", "https://github.com/RevenueCat/purchases-android", AppPlatform.Android),
        OpenSourceLibrary("Sentry", License.Mit, "Copyright (c) 2015 Sentry", "https://github.com/getsentry/sentry-cocoa", AppPlatform.Apple),
        OpenSourceLibrary("Sentry", License.Mit, "Copyright (c) 2019 Sentry\nCopyright (c) 2015 Salomon BRYS for Android ANRWatchDog", "https://github.com/getsentry/sentry-java", AppPlatform.Android),
        OpenSourceLibrary("SLF4J", License.Mit, "Copyright (c) 2004-2022 QOS.ch Sarl (Switzerland)", "https://github.com/qos-ch/slf4j", AppPlatform.Android),
        OpenSourceLibrary("supabase-kt", License.Mit, "Copyright (c) 2025 Jan Tennert", "https://github.com/supabase-community/supabase-kt"),
        OpenSourceLibrary("TweetNaCl.js", License.Unlicense, "Public domain. By Dmitry Chestnykh, Devi Mandiri and the TweetNaCl authors.", "https://github.com/dchest/tweetnacl-js", AppPlatform.Android),
        OpenSourceLibrary("Young Serif", License.YoungSerif, "", "https://github.com/noirblancrouge/YoungSerif"),
        OpenSourceLibrary("ZXing", License.Apache, "Copyright ZXing authors", "https://github.com/zxing/zxing", AppPlatform.Android),
    )

    fun on(platform: AppPlatform): List<OpenSourceLibrary> =
        all.filter { it.platform == null || it.platform == platform }.sortedBy { it.name.lowercase() }

    fun named(name: String, platform: AppPlatform): OpenSourceLibrary = on(platform).first { it.name == name }

    private fun ffmpeg(use: String, platform: AppPlatform) = OpenSourceLibrary(
        "FFmpeg",
        License.Lgpl,
        "Copyright (c) the FFmpeg developers\n\nArclight uses FFmpeg 7.1 (tag n7.1) $use. It's built without any GPL or non-free parts. Email gooofy.dev@gmail.com for the exact source and build scripts we used.",
        "https://git.ffmpeg.org/ffmpeg.git",
        platform,
    )
}
