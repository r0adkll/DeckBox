package app.deckbox.core.parcelize

/**
 * Generates a `Parcelable` implementation on Android, in modules that apply the `app.deckbox.parcelize` plugin. Does
 * nothing on other platforms.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Parcelize
