package studio.gooofy.arclight.features.settings

import studio.gooofy.arclight.features.settings.presentation.AppPlatform
import studio.gooofy.arclight.features.settings.presentation.OpenSourceLibraries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenSourceLibrariesTest {
    @Test
    fun everyLibraryIsListedOncePerPlatform() {
        AppPlatform.entries.forEach { platform ->
            val names = OpenSourceLibraries.on(platform).map { it.name }
            assertEquals(names.distinct(), names)
        }
    }

    @Test
    fun licenseParagraphsFillTheScreen() {
        val koin = OpenSourceLibraries.named("Koin", AppPlatform.Android)

        assertTrue(koin.fullText("  One line\nand its end.\n\n  Next.").endsWith("\n\nOne line and its end.\n\nNext."))
    }
}
