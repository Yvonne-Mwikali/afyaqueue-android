package com.afyaqueue.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.afyaqueue.app.AfyaQueueApp
import com.afyaqueue.app.AppContainer

@Composable
fun container(): AppContainer = (LocalContext.current.applicationContext as AfyaQueueApp).container

/**
 * A ViewModel built from the app container (manual DI). `key` scopes it,
 * e.g. per appointment id or hospital, so a new key gets a fresh instance.
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val c = container()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(c) } })
}

/** Simple async UI state for one-off loads. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}
