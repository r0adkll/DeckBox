package app.deckbox.ui.decks.importer

import androidx.compose.ui.text.input.TextFieldValue
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.import.CardSpec
import app.deckbox.features.decks.api.import.CardSpec.ParseResult
import app.deckbox.features.decks.api.import.CardSpec.Validation
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.features.decks.api.import.LookUpCost
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.test.import.FakeDeckTextParser
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.ui.decks.builder.charmander
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class DeckTextImporterPresenterTest {

  private val screen = DeckTextImporterScreen(Game.Pokemon)
  private val navigator = FakeNavigator(screen)
  private val parser = FakeDeckTextParser()
  private val repository = FakeUserDeckRepository()
  private val connection = FakeCatalogConnection()
  private val status = CatalogStatusPresenter(connection, CatalogMode.Direct, FakeFatherTime(), NoChargedFailures)
  private val presenter = DeckTextImporterPresenter(navigator, screen, parser, repository, status)

  private val line = "4 Charmander OBF 26"
  private val found = content(Validation.Success(charmander.stack(4)))

  @Test
  fun aTextIsLookedUpOnceTypingStops() = runTest {
    presenter.test {
      var state = awaitItem()
      advanceUntilIdle()
      parser.parsedTexts.clear()

      listOf("4 Charmander OBF 1", "4 Charmander OBF 12", "4 Charmander OBF 125").forEach { text ->
        state.type(text)
        state = awaitItem()
        advanceTimeBy(ParseDelay / 2)
        assertThat(state.isLoading).isTrue()
      }
      assertThat(parser.parsedTexts).isEmpty()

      advanceUntilIdle()
      assertThat(parser.parsedTexts).containsExactly("4 Charmander OBF 125")
      assertThat(expectMostRecentItem().isLoading).isFalse()
    }
  }

  @Test
  fun importStoresTheDeckAndOpensItInPlaceOfTheImporter() = runTest {
    parser.content = found
    presenter.test {
      val ready = settleOn(line, this@runTest)
      assertThat(ready.isImportEnabled).isTrue()

      // A second tap does not make a second deck
      ready.eventSink(DeckTextImporterUiEvent.Import)
      expectMostRecentItemOrNull()?.eventSink?.invoke(DeckTextImporterUiEvent.Import)
      advanceUntilIdle()

      assertThat(repository.invocations)
        .containsExactly(Invocation.Import(Game.Pokemon, "", listOf(charmander.stack(4))))
      navigator.awaitPop()
      assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen("imported-deck"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aChangedTextCannotBeImportedUntilItIsLookedUp() = runTest {
    parser.content = found
    presenter.test {
      settleOn(line, this@runTest).type("3 Charmander OBF 26")

      assertThat(awaitItem().isImportEnabled).isFalse()
      advanceUntilIdle()
      assertThat(expectMostRecentItem().isImportEnabled).isTrue()
    }
  }

  @Test
  fun aLineWhoseCardIsNotFoundIsMarkedAndBlocksTheImport() = runTest {
    parser.content = content(Validation.Failure.InvalidNumber("OBF", "26"))
    presenter.test {
      val state = settleOn(line, this@runTest)

      assertThat(state.isImportEnabled).isFalse()
      val marked = state.textField.annotatedString.spanStyles.filter { it.item.textDecoration != null }
      assertThat(marked.map { line.substring(it.start, it.end) }).containsExactly("26")
    }
  }

  @Test
  fun aLineWithNoCardOfItsNameAndNumberIsMarkedAndSaidSoUntilTheTextChanges() = runTest {
    parser.content = content(Validation.Failure.InvalidNameAndNumber("OBF", "26"))
    presenter.test {
      val state = settleOn(line, this@runTest)

      assertThat(state.isImportEnabled).isFalse()
      assertThat(state.unmatchedLines).containsExactly(line)
      val marked = state.textField.annotatedString.spanStyles.filter { it.item.textDecoration != null }
      assertThat(marked.map { line.substring(it.start, it.end) }).containsExactly("Charmander", "26")

      // Not about a text that is no longer shown
      state.type("3 Charmander OBF 26")
      assertThat(awaitItem().unmatchedLines).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun linesThatAreNotLookedUpAreGreyedAndImportLooksThemUpFirst() = runTest {
    parser.content = content(Validation.None)
    parser.canLookUp = true
    parser.lookUpCost = LookUpCost(2, isMinimum = true)
    parser.onLookUp = { DeckSpec(it, found) }
    presenter.test {
      val unchecked = settleOn(line, this@runTest)
      val span = unchecked.textField.annotatedString.spanStyles.single()
      assertThat(line.substring(span.start, span.end)).isEqualTo(line)
      assertThat(span.item.textDecoration).isNull()
      assertThat(unchecked.isImportEnabled).isTrue()
      assertThat(unchecked.lookUpCost).isEqualTo(parser.lookUpCost)
      assertThat(parser.lookedUpTexts).isEmpty()

      unchecked.eventSink(DeckTextImporterUiEvent.Import)
      expectMostRecentItemOrNull()?.eventSink?.invoke(DeckTextImporterUiEvent.Import)
      advanceUntilIdle()

      assertThat(parser.lookedUpTexts).containsExactly(line)
      assertThat(repository.invocations)
        .containsExactly(Invocation.Import(Game.Pokemon, "", listOf(charmander.stack(4))))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aCardThatTheImportDoesNotFindIsMarkedAndNoDeckIsMade() = runTest {
    parser.content = content(Validation.None)
    parser.canLookUp = true
    parser.onLookUp = { DeckSpec(it, content(Validation.Failure.InvalidNumber("OBF", "26"))) }
    presenter.test {
      settleOn(line, this@runTest).eventSink(DeckTextImporterUiEvent.Import)
      advanceUntilIdle()

      val state = expectMostRecentItem()
      assertThat(state.isImportEnabled).isFalse()
      val marked = state.textField.annotatedString.spanStyles.filter { it.item.textDecoration != null }
      assertThat(marked.map { line.substring(it.start, it.end) }).containsExactly("26")
      assertThat(repository.invocations).isEmpty()
    }
  }

  @Test
  fun aLookUpThatFailedCanBeRetriedWithoutImporting() = runTest {
    parser.content = content(Validation.None)
    parser.isLookUpFailed = true
    parser.onLookUp = { DeckSpec(it, found) }
    presenter.test {
      val failed = settleOn(line, this@runTest)
      assertThat(failed.isLookUpFailed).isTrue()
      assertThat(failed.catalog.blocked).isNull()
      assertThat(failed.isImportEnabled).isFalse()
      assertThat(failed.textField.annotatedString.spanStyles.none { it.item.textDecoration != null }).isTrue()

      failed.eventSink(DeckTextImporterUiEvent.RetryLookUp)
      failed.eventSink(DeckTextImporterUiEvent.RetryLookUp)
      advanceUntilIdle()

      val state = expectMostRecentItem()
      assertThat(state.isLookUpFailed).isFalse()
      assertThat(state.isImportEnabled).isTrue()
      assertThat(parser.lookedUpTexts).containsExactly(line)
      assertThat(repository.invocations).isEmpty()
    }
  }

  @Test
  fun cardsThatAreNotStoredSayWhyTheCatalogCannotBeAsked() {
    parser.content = content(Validation.None)
    parser.canLookUp = true
    val notices = mapOf(
      CatalogAccess.NotInBuild to CatalogNotice.NotInBuild,
      CatalogAccess.NoKey to CatalogNotice.NoKey,
      CatalogAccess.LimitReached to CatalogNotice.LimitReached,
    )
    for ((access, notice) in notices) {
      connection.access = access
      runTest {
        presenter.test {
          val state = settleOn(line, this@runTest)
          assertThat(state.isLookUpFailed).isTrue()
          assertThat(state.catalog.blocked).isEqualTo(notice)
          assertThat(state.isImportEnabled).isFalse()

          state.eventSink(DeckTextImporterUiEvent.Import)
          state.eventSink(DeckTextImporterUiEvent.RetryLookUp)
          advanceUntilIdle()
          cancelAndIgnoreRemainingEvents()
        }
      }
    }
    assertThat(parser.lookedUpTexts).isEmpty()
    assertThat(repository.invocations).isEmpty()
  }

  @Test
  fun aTextOfStoredCardsIsImportedWithoutTheCatalog() = runTest {
    connection.access = CatalogAccess.NotInBuild
    parser.content = found
    presenter.test {
      val state = settleOn(line, this@runTest)
      assertThat(state.isLookUpFailed).isFalse()

      state.eventSink(DeckTextImporterUiEvent.Import)
      advanceUntilIdle()

      assertThat(repository.invocations.size).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aTextThatChangesWhileTheImportLooksItUpIsNotImported() = runTest {
    parser.content = content(Validation.None)
    parser.canLookUp = true
    val answer = CompletableDeferred<Unit>()
    parser.onLookUp = {
      answer.await()
      DeckSpec(it, found)
    }
    presenter.test {
      settleOn(line, this@runTest).eventSink(DeckTextImporterUiEvent.Import)
      advanceUntilIdle()
      expectMostRecentItem().type("3 Charmander OBF 26")
      answer.complete(Unit)
      advanceUntilIdle()

      assertThat(repository.invocations).isEmpty()
      assertThat(expectMostRecentItem().isImportEnabled).isTrue()
    }
  }

  @Test
  fun everyPartOfALineIsStyledWhateverIsAroundIt() = runTest {
    val text = "Pokemon: 4\r\n\r\n* 4  Charmander OBF 26 "
    parser.content = DeckSpec.Content.Parsed(
      listOf(
        CardSpec("Pokemon: 4", ParseResult.Error.Invalid),
        CardSpec("", ParseResult.Error.Invalid),
        found.cards.single().copy(line = "* 4  Charmander OBF 26 "),
      ),
    )
    presenter.test {
      val spans = settleOn(text, this@runTest).textField.annotatedString.spanStyles

      assertThat(spans.map { text.substring(it.start, it.end) }).containsExactly("4", "Charmander", "OBF", "26")
    }
  }

  private fun DeckTextImporterUiState.type(text: String) =
    eventSink(DeckTextImporterUiEvent.TextFieldUpdated(TextFieldValue(text)))

  private suspend fun CircuitReceiveTurbine<DeckTextImporterUiState>.settleOn(
    text: String,
    scope: TestScope,
  ): DeckTextImporterUiState {
    awaitItem().type(text)
    scope.advanceUntilIdle()
    return expectMostRecentItem()
  }

  private fun CircuitReceiveTurbine<DeckTextImporterUiState>.expectMostRecentItemOrNull() =
    runCatching { expectMostRecentItem() }.getOrNull()

  private fun content(validation: Validation) = DeckSpec.Content.Parsed(
    listOf(CardSpec(line, ParseResult.Success(4, "Charmander", "OBF", "26"), validation)),
  )
}
