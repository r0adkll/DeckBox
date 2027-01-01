package app.deckbox.sharing.test

import app.deckbox.sharing.api.ShareAction
import app.deckbox.sharing.api.ShareManager

class FakeShareManager : ShareManager {

  val shared = mutableListOf<ShareAction>()

  override suspend fun share(shareAction: ShareAction) {
    shared += shareAction
  }
}
