package studio.gooofy.arclight.core.testing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
fun runViewModelTest(block: suspend TestScope.() -> Unit): TestResult {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    return try {
        runTest(dispatcher) { block() }
    } finally {
        Dispatchers.resetMain()
    }
}

fun ViewModel.clear() {
    ViewModelStore().apply { put("test", this@clear) }.clear()
}
