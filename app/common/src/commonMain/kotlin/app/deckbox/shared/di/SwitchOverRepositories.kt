package app.deckbox.shared.di

import app.deckbox.core.di.AppScope
import app.deckbox.core.di.UiScope
import app.deckbox.core.di.UserScope
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.sharing.api.ShareManager
import dev.zacsweers.metro.ContributesTo

/**
 * The repositories that the screens move to in #440. Until each has a screen that uses it, this makes every platform's
 * graph build it, so a missing binding fails the build and not the first screen that moves. The user's half is
 * [UserSwitchOverRepositories].
 */
@ContributesTo(AppScope::class)
interface CatalogSwitchOverRepositories {
  val catalogCards: CatalogCardRepository
  val catalogExpansions: CatalogExpansionRepository
}

/** See [CatalogSwitchOverRepositories]. */
@ContributesTo(UserScope::class)
interface UserSwitchOverRepositories {
  val decks: UserDeckRepository
  val boosterPacks: UserBoosterPackRepository
  val collection: UserCollectionRepository
  val favorites: FavoriteRepository
}

/**
 * The deck list shares nothing until export reads the new decks (#485). This keeps every platform's [ShareManager] in
 * its graph until then.
 */
@ContributesTo(UiScope::class)
interface SwitchOverSharing {
  val shareManager: ShareManager
}
