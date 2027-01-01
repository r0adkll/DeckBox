package app.deckbox.shared

import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.games.Game
import app.deckbox.core.session.UserSession
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.network.catalog.CatalogUnavailableException
import app.deckbox.network.demo.DemoImageFetcher
import app.deckbox.shared.di.CatalogSwitchOverRepositories
import app.deckbox.shared.di.UserComponent
import app.deckbox.shared.di.UserSwitchOverRepositories
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The repositories that #440 moves the screens to, from the real desktop graph and over the demo catalog. */
class SwitchOverGraphTest {

  private val directory = Files.createTempDirectory("deckbox-switch-over-test").toFile()
  private val graph by lazy { createDesktopGraph(File(directory, "deckbox.db")) }
  private val catalog by lazy { graph as CatalogSwitchOverRepositories }
  private val charizard = CardKey.of(Game.Pokemon, "en", "sv3-125")

  @AfterTest
  fun tearDown() {
    directory.deleteRecursively()
  }

  @Test
  fun theCatalogRepositoriesReadTheDemoCatalog() = runBlocking<Unit> {
    val expansions = catalog.catalogExpansions.observeExpansions(Game.Pokemon, "en").first().value
    val card = catalog.catalogCards.observeCard(charizard).first()

    assertThat(expansions.map { it.key.id }).containsExactly("sv3", "sve", "base1")
    assertThat(card.card.name).isEqualTo("Charizard ex")
    assertThat(card.hasAllPrices).isTrue()
  }

  @Test
  fun theUserRepositoriesKeepACardOfTheDemoCatalog() = runBlocking<Unit> {
    withUserSession { user ->
      val card = catalog.catalogCards.observeCard(charizard).first().card

      user.favorites.add(card)
      user.collection.quickAdd(card, variant = card.variants.first().name)
      val deck = user.decks.import(Game.Pokemon, "Demo", listOf(Stacked(card, 2)))
      val pack = user.boosterPacks.createDraft(Game.Pokemon)
      user.boosterPacks.addCards(pack, listOf(Stacked(card, 1)))

      assertThat(user.favorites.observeFavoriteKeys().first()).isEqualTo(setOf(charizard))
      assertThat(user.collection.observeCounts().first()).isEqualTo(mapOf(charizard to 1))
      assertThat(user.decks.observeContents(deck).first()).isNotNull()
      assertThat(user.decks.removeCopies(deck, charizard, board = MAIN_BOARD)).isTrue()
      assertThat(user.boosterPacks.observeCards(pack).first().map { it.card.key }).containsExactly(charizard)
    }
  }

  @Test
  fun aPackagedAppHasNoCatalog() = runBlocking<Unit> {
    System.setProperty("jpackage.app-path", "/Applications/DeckBox.app")
    try {
      assertFailure { catalog.catalogExpansions.observeExpansions(Game.Pokemon, "en").first() }
        .isInstanceOf<CatalogUnavailableException>()
      assertThat(catalog.catalogCards.refresh(listOf(charizard), withPrices = true).exceptionOrNull())
        .isNotNull().isInstanceOf<CatalogUnavailableException>()
    } finally {
      System.clearProperty("jpackage.app-path")
    }
  }

  /** As after an update from a development build: the user's data is there, and the catalog is not. */
  @Test
  fun withoutACatalogTheUsersDataStays() = runBlocking<Unit> {
    lateinit var deck: String
    lateinit var pack: String
    withUserSession { user ->
      val card = catalog.catalogCards.observeCard(charizard).first().card
      user.favorites.add(card)
      user.collection.quickAdd(card, variant = card.variants.first().name)
      deck = user.decks.import(Game.Pokemon, "Demo", listOf(Stacked(card, 2)))
      pack = user.boosterPacks.createDraft(Game.Pokemon)
      user.boosterPacks.addCards(pack, listOf(Stacked(card, 1)))
    }
    directory.walk().filter { "catalog" in it.name && it.isFile }.forEach { it.delete() }

    System.setProperty("jpackage.app-path", "/Applications/DeckBox.app")
    try {
      val packaged = createDesktopGraph(File(directory, "deckbox.db"))
      withUserSession(packaged) { user ->
        assertThat(user.decks.observeDecks().first().map { it.deck.name }).containsExactly("Demo")
        assertThat(user.decks.observeContents(deck).first()?.cards?.get(MAIN_BOARD)?.map { it.card.key })
          .isEqualTo(listOf(charizard))
        assertThat(user.boosterPacks.observeCards(pack).first().map { it.card.key }).containsExactly(charizard)
        assertThat(user.favorites.observeFavorites(Game.Pokemon).first().map { it.key }).containsExactly(charizard)
        assertThat(user.collection.observeCounts().first()).isEqualTo(mapOf(charizard to 1))
        assertThat(user.decks.removeCopies(deck, charizard, board = MAIN_BOARD)).isTrue()
      }
    } finally {
      System.clearProperty("jpackage.app-path")
    }
  }

  @Test
  fun aDemoImageIsDrawnAndDecoded() = runBlocking<Unit> {
    val card = catalog.catalogCards.observeCard(charizard).first().card
    val loader = ImageLoader.Builder(PlatformContext.INSTANCE).components { add(DemoImageFetcher.Factory()) }.build()

    val result = loader.execute(ImageRequest.Builder(PlatformContext.INSTANCE).data(card.images.first().large).build())

    assertThat(result).isInstanceOf<SuccessResult>()
  }

  private suspend fun withUserSession(
    graph: DesktopApplicationComponent = this.graph,
    block: suspend (UserSwitchOverRepositories) -> Unit,
  ) {
    graph.userComponentManager.create(UserSession.Anonymous(id = "test-session"))
    try {
      block(ComponentHolder.component<UserSwitchOverRepositories>())
    } finally {
      ComponentHolder.component<UserComponent>().coroutineScope.cancel()
    }
  }
}
