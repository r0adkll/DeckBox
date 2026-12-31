package app.deckbox.ui.pricing

/** Runs a test where the platform's own formats are available. */
expect abstract class FormattingTestCase()

/** The yen sign on a Japanese device, which is full-width on some platforms. */
internal expect val japaneseYenSign: String
