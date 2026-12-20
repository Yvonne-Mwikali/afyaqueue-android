package com.afyaqueue.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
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

/**
 * ViewModels shared by one workspace area (patient, staff, doctor): created
 * with the area and cleared when it goes away (sign-out, workspace switch),
 * so tabs share one set of live queries instead of re-subscribing on every
 * tab switch, and nothing from a previous workspace survives.
 */
val LocalAreaViewModelStoreOwner = staticCompositionLocalOf<ViewModelStoreOwner?> { null }

@Composable
fun AreaViewModelScope(content: @Composable () -> Unit) {
    val owner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalAreaViewModelStoreOwner provides owner, content = content)
}

/** An area-scoped ViewModel (see [AreaViewModelScope]); falls back to the screen's owner outside an area. */
@Composable
inline fun <reified VM : ViewModel> areaViewModel(key: String, crossinline create: (AppContainer) -> VM): VM {
    val c = container()
    val owner = LocalAreaViewModelStoreOwner.current
        ?: checkNotNull(androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current)
    return viewModel(viewModelStoreOwner = owner, key = key, factory = viewModelFactory { initializer { create(c) } })
}
