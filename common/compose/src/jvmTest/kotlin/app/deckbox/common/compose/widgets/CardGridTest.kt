package app.deckbox.common.compose.widgets

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.paging.LoadState as PagingLoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import app.deckbox.core.cards.Card
import app.deckbox.core.coroutines.LoadState
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class CardGridTest {

  private val clicks = mutableListOf<String>()

  @BeforeTest
  fun setUp() {
    useTestImages()
    // Paging uses it, and a desktop test has none
    Dispatchers.setMain(UnconfinedTestDispatcher())
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun pagesShowTheirCardsWithCounts() = runComposeUiTest {
    val pages = flowOf(PagingData.from(listOf(Loads, Japanese)))
    setScene {
      CardGrid(
        cards = rememberRetainedPagingItems(pages),
        onClick = { clicks += it.name },
        onLongClick = { clicks += "long ${it.name}" },
        counts = { key -> CardCounts(count = 2, collected = 5).takeIf { key == Japanese.key } },
      )
    }

    waitUntilExactlyOneExists(hasText("リザードンex, Charizard ex"))
    onNodeWithText("リザードンex, Charizard ex").assertTextEquals("リザードンex, Charizard ex", "2", "5").performClick()
    onNodeWithContentDescription("Charizard").assertTextEquals().performTouchInput { longClick() }
    assertThat(clicks).containsExactly("リザードンex", "long Charizard")
  }

  @Test
  fun pagesCanHaveAHeaderAndTheirOwnTiles() = runComposeUiTest {
    val pages = flowOf(PagingData.from(listOf(Loads, NoImage)))
    setScene {
      CardGrid(
        cards = rememberRetainedPagingItems(pages),
        onClick = {},
        headerContent = { item(span = { GridItemSpan(maxLineSpan) }) { Text("Header") } },
        itemContent = { Text("Tile of ${it.name}") },
      )
    }

    waitUntilExactlyOneExists(hasText("Tile of Charizard"))
    onNodeWithText("Tile of Hitmonchan").assertIsDisplayed()
    onNodeWithText("Header").assertIsDisplayed()
    onNodeWithContentDescription("Charizard").assertDoesNotExist()
  }

  @Test
  fun pagesWithoutCardsShowTheEmptyContent() {
    val states = mapOf(
      PagingLoadState.NotLoading(endOfPaginationReached = true) to true,
      PagingLoadState.Error(IllegalStateException("offline")) to true,
      PagingLoadState.Loading to false,
    )
    states.forEach { (refresh, isEmptyShown) ->
      runComposeUiTest {
        val idle = PagingLoadState.NotLoading(endOfPaginationReached = true)
        val pages = flowOf(PagingData.empty<Card>(LoadStates(refresh, idle, idle)))
        setScene {
          CardGrid(rememberRetainedPagingItems(pages), onClick = {}, emptyContent = { Text("Nothing") })
        }

        if (isEmptyShown) {
          waitUntilExactlyOneExists(hasText("Nothing"))
        } else {
          waitForIdle()
          onNodeWithText("Nothing").assertDoesNotExist()
        }
      }
    }
  }

  @Test
  fun storedPagesThatAreStillBeingReadDoNotCountAsEmpty() = runComposeUiTest {
    val idle = PagingLoadState.NotLoading(endOfPaginationReached = false)
    val pages = flowOf(
      PagingData.empty<Card>(
        sourceLoadStates = LoadStates(PagingLoadState.Loading, idle, idle),
        mediatorLoadStates = LoadStates(idle, idle, idle),
      ),
    )
    setScene {
      CardGrid(rememberRetainedPagingItems(pages), onClick = {}, emptyContent = { Text("Nothing") })
    }

    waitForIdle()
    onNodeWithText("Nothing").assertDoesNotExist()
  }

  @Test
  fun pagesAreCollectedOnceWhenTheScreenComesBack() = runComposeUiTest {
    var collections = 0
    val pages: Flow<PagingData<Card>> = flow {
      collections++
      emit(PagingData.from(listOf(Loads)))
    }
    val retained = RetainedStateRegistry()
    var isShown by mutableStateOf(true)
    setScene {
      CompositionLocalProvider(LocalRetainedStateRegistry provides retained) {
        if (isShown) CardGrid(rememberRetainedPagingItems(pages), onClick = {})
      }
    }
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))

    retained.saveAll()
    isShown = false
    waitForIdle()
    isShown = true

    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    assertThat(collections).isEqualTo(1)
  }

  @Test
  fun aLoadedListShowsItsHeaderAndCards() = runComposeUiTest {
    setScene {
      CardGrid(
        cards = LoadState.Loaded(listOf(Loads, NoImage)),
        onClick = { clicks += it.name },
        headerContent = { item(span = { GridItemSpan(maxLineSpan) }) { Text("Header") } },
      )
    }

    onNodeWithText("Header").assertIsDisplayed()
    onNodeWithContentDescription("Hitmonchan").performClick()
    assertThat(clicks).containsExactly("Hitmonchan")
  }

  @Test
  fun aListThatIsEmptyOrFailedShowsTheEmptyContent() {
    val states = mapOf(LoadState.Loaded(emptyList<Card>()) to true, LoadState.Error to true, LoadState.Loading to false)
    states.forEach { (state, isEmptyShown) ->
      runComposeUiTest {
        setScene { CardGrid(state, onClick = {}, emptyContent = { Text("Nothing") }) }

        if (isEmptyShown) {
          onNodeWithText("Nothing").assertIsDisplayed()
        } else {
          onNodeWithText("Nothing").assertDoesNotExist()
        }
      }
    }
  }
}
