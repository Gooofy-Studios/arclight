package studio.gooofy.arclight.umbrella

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore

class ViewModelOwner(viewModel: ViewModel) {
    private val store = ViewModelStore().apply { put(KEY, viewModel) }

    fun clear() = store.clear()

    private companion object {
        const val KEY = "viewModel"
    }
}
