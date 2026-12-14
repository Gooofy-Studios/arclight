package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow

interface SearchHistory {
    val terms: StateFlow<List<String>>

    fun add(term: String)
    fun remove(term: String)
    fun clear()
}
