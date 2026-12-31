package app.deckbox.ui.pricing

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric has the ICU of a real Android version. */
@RunWith(RobolectricTestRunner::class)
actual abstract class FormattingTestCase

internal actual val japaneseYenSign: String = "\uFFE5"
