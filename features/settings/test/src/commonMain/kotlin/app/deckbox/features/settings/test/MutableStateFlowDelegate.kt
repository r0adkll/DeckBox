package app.deckbox.features.settings.test

import kotlin.reflect.KProperty
import kotlinx.coroutines.flow.MutableStateFlow

internal operator fun <T> MutableStateFlow<T>.getValue(thisRef: Any?, property: KProperty<*>): T = value

internal operator fun <T> MutableStateFlow<T>.setValue(thisRef: Any?, property: KProperty<*>, value: T) {
  this.value = value
}
