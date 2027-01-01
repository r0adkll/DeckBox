package app.deckbox.ui.decks.list

import app.deckbox.common.test.turbine.awaitItemMatching
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.stack
import app.deckbox.core.games.Game
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.core.settings.SortOption
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import app.deckbox.features.decks.api.ui.DeckExportOption
import app.deckbox.features.decks.api.ui.events.DeckCardEvent
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.test.FakeDeckCardConfigurator
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.sharing.api.DeckShareAction
import app.deckbox.sharing.api.DeckShareAction.ExportType
import app.deckbox.sharing.test.FakeShareManager
import app.deckbox.ui.decks.GameWithLegalities
import app.deckbox.ui.decks.builder.charmander
import app.deckbox.ui.decks.builder.contentsOf
import app.deckbox.ui.decks.builder.unnamed
import app.deckbox.ui.decks.deckSummary
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import assertk.assertions.prop
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class DecksPresenterTest {

  private val screen = DecksScreen(Game.Pokemon)
  private val navigator = FakeNavigator(screen)
  private val deckRepository = FakeUserDeckRepository()
  private val deckCardConfigurator = FakeDeckCardConfigurator()
  private val settings = FakeDisplaySettings()
  private val shareManager = FakeShareManager()

  private val presenter = presenter(PokemonGameDefinition)

  private fun presenter(definition: GameDefinition?, repository: UserDeckRepository = deckRepository) = DecksPresenter(
    navigator = navigator,
    screen = screen,
    deckRepository = repository,
    games = GameDefinitions(listOfNotNull(definition).associateBy { it.game }),
    deckCardConfigurator = deckCardConfigurator,
    settings = settings,
    shareManager = shareManager,
  )

  // Alphabetical, creation and update orders all differ
  private val alpha = deckSummary("1", name = "Alpha", createdAt = day(2), updatedAt = day(4))
  private val bravo = deckSummary("2", name = "Bravo", createdAt = day(3), updatedAt = day(6))
  private val charlie = deckSummary("3", name = "Charlie", createdAt = day(1), updatedAt = day(5))

  @Test
  fun showsLoadingUntilDecksArrive() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.isLoading).isTrue()
      assertThat(state.decks).isEmpty()
      assertThat(state.deckCardConfig).isEqualTo(DeckCardConfig.DEFAULT)
      assertThat(state.deckSortOrder).isEqualTo(SortOption.UpdatedAt)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun showsDecksMostRecentlyUpdatedFirstByDefault() = runTest {
    deckRepository.decks.value = listOf(alpha, bravo, charlie)

    presenter.test {
      val state = awaitItemMatching(pending = { it.decks.isEmpty() }) { it.decks.isNotEmpty() }

      assertThat(state.isLoading).isFalse()
      assertThat(state.decks).containsExactly(bravo, charlie, alpha)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsNoDecksWhenThereAreNone() = runTest {
    deckRepository.decks.value = emptyList()

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).isEmpty()
      cancelAndConsumeSettledItems(this@runTest).forEach {
        assertThat(it.isLoading).isFalse()
        assertThat(it.decks).isEmpty()
      }
    }
  }

  @Test
  fun updatesWhenTheRepositoryEmitsAgain() = runTest {
    deckRepository.decks.value = listOf(alpha)

    presenter.test {
      awaitItemMatching(pending = { it.decks.isEmpty() }) { it.decks == listOf(alpha) }

      deckRepository.decks.value = listOf(bravo)

      awaitItemMatching(pending = { it.decks == listOf(alpha) }) { it.decks == listOf(bravo) }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aLoadFailureIsNotAnEmptyList() = runTest {
    val failing = object : UserDeckRepository by deckRepository {
      override fun observeDecks(): Flow<List<DeckSummary>> = flow { error("failed to load") }
    }

    presenter(PokemonGameDefinition, failing).test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.isFailed).isTrue()
      assertThat(state.decks).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changeSortOrderAlphabetically() = testSortOrder(
    SortOption.Alphabetically,
    decks = listOf(charlie, bravo, alpha),
    expected = listOf(alpha, bravo, charlie),
  )

  @Test
  fun currentBehaviour_changeSortOrderToCreatedAtListsOldestFirst() = testSortOrder(
    SortOption.CreatedAt,
    decks = listOf(alpha, bravo, charlie),
    expected = listOf(charlie, alpha, bravo),
  )

  @Test
  fun listsOnlyTheDecksOfItsGame() = runTest {
    deckRepository.decks.value = listOf(alpha, deckSummary("4", game = Game.Lorcana))

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).containsExactly(alpha)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun legalityListsDecksWithoutATagFirstAndStandardLast() {
    val delta = deckSummary("4", updatedAt = day(7))
    val echo = deckSummary("5", updatedAt = day(8))
    deckRepository.deckValidations.value = mapOf(
      "1" to legalIn("standard", "expanded", "unlimited"),
      "2" to legalIn("expanded", "unlimited"),
      "3" to legalIn("unlimited"),
      "4" to legalIn(),
      "5" to legalIn(),
    )
    testSortOrder(
      SortOption.Legality,
      decks = listOf(alpha, bravo, delta, charlie, echo),
      // Delta and Echo keep the order they came in
      expected = listOf(delta, echo, charlie, bravo, alpha),
      presenter = presenter(GameWithLegalities),
    )
  }

  @Test
  fun withoutLegalityData_theLegalityOrderIsTheRepositorysAndChecksNothing() = runTest {
    settings.deckSortOrder = SortOption.Legality
    deckRepository.validations.value = legalIn("standard")
    deckRepository.decks.value = listOf(charlie, alpha, bravo)

    presenter.test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.decks).containsExactly(charlie, alpha, bravo)

      state.eventSink(DecksUiEvent.DecksShown(setOf("1", "2", "3")))
      advanceUntilIdle()
      assertThat(deckRepository.checkedDecks).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aDeckIsTaggedWithTheFirstFormatItIsLegalIn() = testTags(
    "1" to legalIn("standard", "expanded", "unlimited"),
    "2" to legalIn("expanded", "unlimited"),
    "3" to legalIn("unlimited"),
  ) { tags ->
    assertThat(tags).isEqualTo(mapOf("1" to "standard", "2" to "expanded", "3" to "unlimited"))
  }

  @Test
  fun anUnfinishedDeckKeepsItsTagAndOneWithNoLegalFormatHasNone() {
    val tooSmall = ValidationIssue.DeckSize(actual = 12, min = 60, max = 60)
    testTags(
      "1" to legalIn("standard").mapValues { (_, check) -> Validation(listOf(tooSmall) + check.issues) },
      "2" to legalIn(),
    ) { tags -> assertThat(tags).isEqualTo(mapOf("1" to "standard")) }
  }

  @Test
  fun aGameWithoutADefinitionHasNoTags() = testTags(
    "1" to legalIn("standard"),
    definition = null,
  ) { tags -> assertThat(tags).isEmpty() }

  @Test
  fun onlyTheDecksOnScreenAreChecked() = runTest {
    deckRepository.validations.value = legalIn("standard")
    deckRepository.decks.value = listOf(alpha, bravo, charlie)

    presenter(GameWithLegalities).test {
      val state = awaitSettledItem(this@runTest)
      assertThat(deckRepository.checkedDecks).isEmpty()

      state.eventSink(DecksUiEvent.DecksShown(setOf("1", "2")))
      assertThat(awaitSettledItem(this@runTest).formatTags.keys).isEqualTo(setOf("1", "2"))
      assertThat(deckRepository.checkedDecks).containsExactly("1", "2")

      // The first stays known after it was scrolled away
      state.eventSink(DecksUiEvent.DecksShown(setOf("3")))
      assertThat(awaitSettledItem(this@runTest).formatTags.keys).isEqualTo(setOf("1", "2", "3"))
      assertThat(deckRepository.checkedDecks).containsExactly("1", "2", "3")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aTagFollowsTheCheck() = runTest {
    deckRepository.validations.value = legalIn("standard")
    deckRepository.decks.value = listOf(alpha)

    presenter(GameWithLegalities).test {
      awaitSettledItem(this@runTest).eventSink(DecksUiEvent.DecksShown(setOf("1")))
      assertThat(awaitSettledItem(this@runTest).formatTags.keys).isEqualTo(setOf("1"))

      deckRepository.validations.value = legalIn()
      assertThat(awaitSettledItem(this@runTest).formatTags.keys).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aDeckThatFailsToBeCheckedHasNoTagAndStaysInTheList() = runTest {
    settings.deckSortOrder = SortOption.Legality
    deckRepository.validations.value = legalIn("standard")
    deckRepository.decks.value = listOf(alpha, bravo)
    val failing = object : UserDeckRepository by deckRepository {
      override fun observeValidations(deckId: String, formats: Set<String?>): Flow<Map<String?, Validation>?> =
        if (deckId == "2") flow { error("broken") } else deckRepository.observeValidations(deckId, formats)
    }

    presenter(GameWithLegalities, failing).test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.decks).containsExactly(bravo, alpha)

      state.eventSink(DecksUiEvent.DecksShown(setOf("1", "2")))
      assertThat(awaitSettledItem(this@runTest).formatTags.keys).isEqualTo(setOf("1"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsTheSavedSortOrder() = runTest {
    settings.deckSortOrder = SortOption.Alphabetically

    presenter.test {
      awaitItemMatching(
        pending = { it.deckSortOrder == SortOption.UpdatedAt },
      ) { it.deckSortOrder == SortOption.Alphabetically }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsTheConfiguredDeckCard() = runTest {
    val config = DeckCardConfig(listOf(DeckCardSlice.Tags))
    deckCardConfigurator.update(config)

    presenter.test {
      awaitItemMatching(
        pending = { it.deckCardConfig == DeckCardConfig.DEFAULT },
      ) { it.deckCardConfig == config }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clickingADeckOpensIt() = testEvent(DecksUiEvent.CardEvent("1", DeckCardEvent.Clicked)) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen("1"))
  }

  @Test
  fun createNewDeckOpensADraftOfTheGame() = testEvent(DecksUiEvent.CreateNewDeck) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen(deckRepository.draftId))
    assertThat(deckRepository.invocations).containsExactly(Invocation.CreateDraft(Game.Pokemon))
  }

  @Test
  fun openAppSettingsNavigatesToSettings() = testEvent(DecksUiEvent.OpenAppSettings) {
    assertThat(navigator.awaitNextScreen()).isInstanceOf<SettingsScreen>()
  }

  @Test
  fun importDeckNavigatesToTheTextImporter() = testEvent(DecksUiEvent.ImportDeck) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckTextImporterScreen(Game.Pokemon))
  }

  @Test
  fun deleteRemovesTheDeck() = testEvent(DecksUiEvent.CardEvent("1", DeckCardEvent.Delete)) {
    assertThat(deckRepository.invocations).containsExactly(Invocation.Delete("1"))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun duplicateCopiesTheDeckWithoutOpeningIt() = testEvent(
    DecksUiEvent.CardEvent("1", DeckCardEvent.Duplicate),
  ) {
    assertThat(deckRepository.invocations).containsExactly(Invocation.Duplicate("1"))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun exportSharesTheDeckAsTextOrImage() {
    deckRepository.deck.value = alpha.deck
    deckRepository.contents.value = contentsOf(charmander.stack(4))

    testEvent(DecksUiEvent.CardEvent("1", DeckCardEvent.Export(DeckExportOption.Text))) {
      assertThat(shareManager.shared).containsExactly(DeckShareAction(alpha.deck, ExportType.Text))
    }
    shareManager.shared.clear()
    testEvent(DecksUiEvent.CardEvent("1", DeckCardEvent.Export(DeckExportOption.Image))) {
      assertThat(shareManager.shared).containsExactly(DeckShareAction(alpha.deck, ExportType.Image))
    }
  }

  @Test
  fun aDeckWithJapaneseCardsIsSharedAsTextOnlyAfterTheWarning() = runTest {
    deckRepository.deck.value = alpha.deck
    deckRepository.contents.value = contentsOf(charmander.stack(4), unnamed.stack())
    deckRepository.decks.value = listOf(alpha)
    val exportText = DecksUiEvent.CardEvent("1", DeckCardEvent.Export(DeckExportOption.Text))

    presenter.test {
      awaitSettledItem(this@runTest).eventSink(exportText)
      val warned = awaitSettledItem(this@runTest)
      assertThat(warned.isTextExportWarningShown).isTrue()
      warned.eventSink(DecksUiEvent.DismissTextExport)

      val dismissed = awaitSettledItem(this@runTest)
      assertThat(dismissed.isTextExportWarningShown).isFalse()
      assertThat(shareManager.shared).isEmpty()

      dismissed.eventSink(exportText)
      awaitSettledItem(this@runTest).eventSink(DecksUiEvent.ConfirmTextExport)
      assertThat(awaitSettledItem(this@runTest).isTextExportWarningShown).isFalse()
      assertThat(shareManager.shared).containsExactly(DeckShareAction(alpha.deck, ExportType.Text))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun anImageOfADeckWithJapaneseCardsNeedsNoWarning() {
    deckRepository.deck.value = alpha.deck
    deckRepository.contents.value = contentsOf(unnamed.stack())

    testEvent(DecksUiEvent.CardEvent("1", DeckCardEvent.Export(DeckExportOption.Image))) {
      assertThat(shareManager.shared).containsExactly(DeckShareAction(alpha.deck, ExportType.Image))
    }
  }

  private fun testSortOrder(
    sortOrder: SortOption,
    decks: List<DeckSummary>,
    expected: List<DeckSummary>,
    presenter: DecksPresenter = this.presenter,
  ) = runTest {
    deckRepository.decks.value = decks

    presenter.test {
      val loaded = awaitItemMatching(pending = { it.decks.isEmpty() }) { it.decks.isNotEmpty() }
      loaded.eventSink(DecksUiEvent.ChangeSortOrder(sortOrder))

      val sorted = awaitSettledItem(this@runTest)
      assertThat(sorted.deckSortOrder).isEqualTo(sortOrder)
      assertThat(sorted).prop(DecksUiState::decks).isEqualTo(expected)
      assertThat(settings.deckSortOrder).isEqualTo(sortOrder)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testEvent(
    event: DecksUiEvent,
    assertions: suspend TestScope.() -> Unit,
  ) = runTest {
    presenter.test {
      awaitItem().eventSink(event)
      advanceUntilIdle()
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testTags(
    vararg checks: Pair<String, Map<String?, Validation>>,
    definition: GameDefinition? = GameWithLegalities,
    assertion: (Map<String, String>) -> Unit,
  ) = runTest {
    deckRepository.deckValidations.value = checks.toMap()
    deckRepository.decks.value = checks.map { (id) -> deckSummary(id) }

    presenter(definition).test {
      awaitSettledItem(this@runTest).eventSink(DecksUiEvent.DecksShown(checks.map { it.first }.toSet()))
      advanceUntilIdle()
      val tags = cancelAndConsumeSettledItems(this@runTest).lastOrNull()?.formatTags.orEmpty()
      assertion(tags.mapValues { it.value.id })
    }
  }

  /** The checks of a deck whose cards are legal in these formats only. */
  private fun legalIn(vararg formats: String): Map<String?, Validation> = buildMap {
    put(null, Validation.Valid)
    PokemonGameDefinition.formats.map { it.id }.forEach { id ->
      val notLegal = ValidationIssue.GameSpecific("not_legal", args = listOf(id), cards = emptyList())
      put(id, Validation(listOf(notLegal).filter { id !in formats }))
    }
  }

  private fun day(number: Int) = Instant.fromEpochSeconds(0) + number.days
}
