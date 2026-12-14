package studio.gooofy.arclight.features.playback.domain

data class AudioLanguage(val code: String, val name: String, private val aliases: Set<String>) {
    fun matches(code: String?): Boolean = code != null && code.lowercase() in aliases

    companion object {
        val all: List<AudioLanguage> = listOf(
            language("ara", "Arabic", "ar"),
            language("chi", "Chinese", "zh", "zho"),
            language("dan", "Danish", "da"),
            language("dut", "Dutch", "nl", "nld"),
            language("eng", "English", "en"),
            language("fin", "Finnish", "fi"),
            language("fre", "French", "fr", "fra"),
            language("ger", "German", "de", "deu"),
            language("gre", "Greek", "el", "ell"),
            language("heb", "Hebrew", "he"),
            language("hin", "Hindi", "hi"),
            language("hun", "Hungarian", "hu"),
            language("ind", "Indonesian", "id"),
            language("ita", "Italian", "it"),
            language("jpn", "Japanese", "ja"),
            language("kor", "Korean", "ko"),
            language("nor", "Norwegian", "no", "nb", "nob"),
            language("per", "Persian", "fa", "fas"),
            language("pol", "Polish", "pl"),
            language("por", "Portuguese", "pt"),
            language("rus", "Russian", "ru"),
            language("spa", "Spanish", "es"),
            language("swe", "Swedish", "sv"),
            language("tha", "Thai", "th"),
            language("tur", "Turkish", "tr"),
            language("ukr", "Ukrainian", "uk"),
            language("vie", "Vietnamese", "vi"),
        )

        fun find(code: String?): AudioLanguage? = all.firstOrNull { it.matches(code) }

        private fun language(code: String, name: String, vararg aliases: String) =
            AudioLanguage(code, name, setOf(code, *aliases))
    }
}
