package app.deckbox.sharing.api

interface ShareManager {

  suspend fun share(shareAction: ShareAction)
}
