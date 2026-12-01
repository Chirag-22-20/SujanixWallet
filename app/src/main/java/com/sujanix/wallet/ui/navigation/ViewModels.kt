package com.sujanix.wallet.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sujanix.wallet.SujanixApp
import com.sujanix.wallet.di.AppContainer

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as SujanixApp).container

/** Creates a ViewModel with access to the [AppContainer], optionally scoped to a nav-graph entry. */
@Composable
inline fun <reified VM : ViewModel> sxViewModel(
    owner: ViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current),
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = appContainer()
    return viewModel(viewModelStoreOwner = owner) { create(container) }
}

/** Same as [sxViewModel] but also hands over a [SavedStateHandle] that survives process death. */
@Composable
inline fun <reified VM : ViewModel> sxSavedViewModel(
    owner: ViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current),
    crossinline create: (AppContainer, SavedStateHandle) -> VM,
): VM {
    val container = appContainer()
    return viewModel(viewModelStoreOwner = owner) { create(container, createSavedStateHandle()) }
}
