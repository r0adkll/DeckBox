package app.deckbox.core.di

/**
 * Dependencies that live as long as the process and are the same for every user: the network client, the
 * database driver, the card catalog and image loading.
 */
object AppScope
