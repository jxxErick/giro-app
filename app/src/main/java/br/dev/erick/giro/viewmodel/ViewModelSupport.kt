package br.dev.erick.giro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.dev.erick.giro.GiroApp
import br.dev.erick.giro.config.AppContainer

/** Builds a ViewModel factory with access to the app container and the navigation arguments. */
inline fun <reified VM : ViewModel> containerFactory(
    crossinline create: (AppContainer, SavedStateHandle) -> VM,
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create(container(), createSavedStateHandle()) }
}

fun CreationExtras.container(): AppContainer =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as GiroApp).container

/** Navigation arguments arrive as strings in the route. */
fun SavedStateHandle.longArg(name: String): Long =
    get<String>(name)?.toLongOrNull() ?: get<Long>(name) ?: 0L
