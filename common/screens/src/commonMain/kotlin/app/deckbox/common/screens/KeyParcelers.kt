package app.deckbox.common.screens

import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey

/**
 * Parcelize does not support value classes, so a screen that holds a [CardKey] is annotated with
 * `@CommonTypeParceler<CardKey, CardKeyParceler>`. The key is written as its string.
 */
expect object CardKeyParceler : CommonParceler<CardKey>

/** The same for a screen that holds an [ExpansionKey]. */
expect object ExpansionKeyParceler : CommonParceler<ExpansionKey>
