package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.library.domain.SearchHistory

internal class DefaultSearchHistory(private val store: PreferenceStore) : SearchHistory {
    private val _terms = MutableStateFlow(load())

    override val terms: StateFlow<List<String>> = _terms.asStateFlow()

    override fun add(term: String) {
        val trimmed = term.trim().ifEmpty { return }
        save((listOf(trimmed) + _terms.value.filterNot { it.equals(trimmed, ignoreCase = true) }).take(MAX_TERMS))
    }

    override fun remove(term: String) = save(_terms.value - term)

    override fun clear() = save(emptyList())

    private fun save(terms: List<String>) {
        store.putString(KEY, terms.joinToString(SEPARATOR))
        _terms.value = terms
    }

    private fun load(): List<String> =
        store.getString(KEY)?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()

    private companion object {
        const val KEY = "search_recent_terms"
        const val SEPARATOR = "\n"
        const val MAX_TERMS = 8
    }
}
