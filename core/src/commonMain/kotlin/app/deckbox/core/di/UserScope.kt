package app.deckbox.core.di

/**
 * Dependencies that belong to one [app.deckbox.core.session.UserSession]: decks, booster packs, the collection
 * and settings.
 *
 * There is one anonymous session for now, so today this lives as long as [AppScope]. Do not rely on that.
 */
object UserScope
