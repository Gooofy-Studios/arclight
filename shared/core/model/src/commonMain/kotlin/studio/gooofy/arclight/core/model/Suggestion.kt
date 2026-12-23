package studio.gooofy.arclight.core.model

data class Suggestion(val reason: SuggestionReason? = null, val basedOn: String? = null)

enum class SuggestionReason { Watched, Liked, Director, Actor }
