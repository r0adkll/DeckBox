package app.deckbox.core.di

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Holds DI components so that code the graph does not construct, such as an activity, can reach what was
 * contributed to them.
 *
 * A component implements every interface contributed to its scope, so the holder is asked for the interface:
 * ```
 * ComponentHolder.component<WindowComponent.Factory>().create()
 * ```
 */
object ComponentHolder {

  @PublishedApi
  internal val components = MutableStateFlow<Set<Any>>(emptySet())

  /** Fetches the held component that is a [T]. */
  inline fun <reified T> component(): T {
    return components.value
      .filterIsInstance<T>()
      .firstOrNull()
      ?: throw NoSuchElementException("No component found for '${T::class.qualifiedName}'")
  }

  /** Holds [component], in place of any component of the same class. */
  fun updateComponent(component: Any) {
    components.update { held ->
      held.filterNot { it::class.isInstance(component) }.toSet() + component
    }
  }
}
