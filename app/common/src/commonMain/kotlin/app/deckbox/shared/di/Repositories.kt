package app.deckbox.shared.di

import app.deckbox.core.di.AppScope
import app.deckbox.core.di.UserScope
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.decks.api.user.UserDeckRepository
import dev.zacsweers.metro.ContributesTo

/** The repositories over the catalog, for code that has a graph and no screen, such as the tests of the graph. */
@ContributesTo(AppScope::class)
interface CatalogRepositories {
  val catalogCards: CatalogCardRepository
  val catalogExpansions: CatalogExpansionRepository
}

/** The same for the user's own data. */
@ContributesTo(UserScope::class)
interface UserRepositories {
  val decks: UserDeckRepository
  val boosterPacks: UserBoosterPackRepository
  val collection: UserCollectionRepository
  val favorites: FavoriteRepository
}
