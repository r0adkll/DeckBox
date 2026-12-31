package app.deckbox.ui.pricing

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

/**
 * The size of text the user chose, 1 being the default.
 *
 * `Density.fontScale` is public. Lint reports it on the JVM because the interface that declares it is not.
 */
@Suppress("RestrictedApi")
@Composable
internal fun fontScale(): Float = LocalDensity.current.fontScale
