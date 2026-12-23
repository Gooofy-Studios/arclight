package studio.gooofy.arclight.features.settings.presentation

enum class AppShortcut(val key: String, val title: String) {
    Home("1", "Home"),
    Library("2", "Library"),
    Search("3", "Search"),
    Settings("4", "Settings"),
    Find("f", "Find a title"),
    Back("[", "Back"),
    Refresh("r", "Refresh Home"),
    ;

    fun label(modifier: String): String = "$modifier${key.uppercase()}" + if (this == Back) " or Esc" else ""

    companion object {
        fun of(key: String): AppShortcut? = entries.firstOrNull { it.key == key.lowercase() }
    }
}
