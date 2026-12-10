package pl.portfel.ui.common

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import pl.portfel.PortfelApp
import pl.portfel.di.AppContainer

/** Dostęp do kontenera zależności w fabrykach ViewModeli. */
val CreationExtras.container: AppContainer
    get() = (this[APPLICATION_KEY] as PortfelApp).container
