package app.deckbox.features.settings.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.screens.UrlScreen
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import app.deckbox.network.direct.CreditUsage
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.KeyCheck.FailureReason
import app.deckbox.network.direct.NoDirectModeUsage
import app.deckbox.network.direct.NoScrydexCredentials
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.slack.circuit.test.FakeNavigator
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking

/** The real presenter, panes and UI together, over the fake stores. */
@OptIn(ExperimentalTestApi::class)
class ScrydexPaneTest {

  private val store = FakeScrydexCredentialStore(SecretStorageKind.MacKeychain)
  private val usage = FakeDirectModeUsage()
  private val navigator = FakeNavigator(SettingsScreen(Page.Scrydex))

  @Test
  fun noKeyShowsTheFieldsAlone() = test {
    status("Enter your Scrydex team ID and API key to browse cards and prices.").assertIsDisplayed()
    teamId.assertExists()
    apiKey.assertExists()
    onNodeWithText("Save and check").assertExists()
    assertAbsent("Cancel", "Replace key", "Remove key", "Check again · 1 credit")
  }

  @Test
  fun aCheckThatRunsIsAnnounced() = test(saved(KeyCheck.Checking)) {
    status("Checking your key...", "Key ending in 4f2a")
    assertButtons("Replace key", "Remove key")
    assertAbsent("Check again · 1 credit", "Team ID")
  }

  @Test
  fun aKeyThatWorksShowsItsUsage() = test(saved(valid(used = 1_240))) {
    status("Key ending in 4f2a works.", "Stored in the macOS Keychain, not in DeckBox's files.")
      .assert(hasText("Checked ", substring = true))
    onNodeWithText("Credits used this billing cycle: 1,240 of 5,000.")
      .assert(hasText("Scrydex updates this figure every 20 to 30 minutes."))
    assertButtons("Replace key", "Remove key", "Check again · 1 credit")
    assertAbsent("You are past your plan's credits. Scrydex bills the extra.", "Team ID", "API key")
  }

  @Test
  fun aKeyPastItsPlanSaysSo() = test(saved(valid(used = 5_001))) {
    status("Key ending in 4f2a works.")
    onNodeWithText("You are past your plan's credits. Scrydex bills the extra.").assertExists()
  }

  @Test
  fun aKeyThatWorksWithoutFiguresShowsNone() = test(saved(KeyCheck.Valid(null, CheckedAt))) {
    status("Key ending in 4f2a works.")
    onNodeWithText("Credits used this billing cycle", substring = true).assertDoesNotExist()
  }

  @Test
  fun aKeyThatIsNotAcceptedIsAnErrorOfTheField() = test(saved(KeyCheck.NotAccepted)) {
    status(
      "Scrydex did not accept this key.",
      "Check the team ID and API key and try again. The key you saved is still stored.",
    )
    assertButtons("Replace key", "Remove key")
    assertAbsent("Check again · 1 credit")

    onNodeWithText("Replace key").performClick()

    apiKey.assertError("Scrydex did not accept this key.")
    apiKey.performTextInput("x")
    apiKey.assertError(null)
  }

  @Test
  fun aReachedCreditCapIsExplained() = test(saved(KeyCheck.CreditCapReached)) {
    status(
      "Your Scrydex credit cap has been reached.",
      "Scrydex will not answer requests until your billing cycle resets or you raise the cap.",
    )
    assertButtons("Replace key", "Remove key", "Check again · 1 credit")
  }

  @Test
  fun aFailedCheckKeepsTheKey() {
    for (reason in listOf(FailureReason.Network, FailureReason.Server)) {
      test(saved(KeyCheck.Failed(reason))) {
        status("Could not reach Scrydex.", "Your key is saved and has not been checked.")
        assertButtons("Replace key", "Remove key", "Check again · 1 credit")
      }
    }
  }

  @Test
  fun aCheckStoppedByTheDailyLimitDoesNotBlameScrydex() = test(saved(KeyCheck.Failed(FailureReason.DailyLimit))) {
    status("Today's credit limit is reached.", "Your key is saved and has not been checked.")
    assertAbsent("Could not reach Scrydex.")
  }

  @Test
  fun anUncheckedKeySaysSo() = test(saved(KeyCheck.NotChecked)) {
    status("Your key is saved and has not been checked.", "Key ending in 4f2a")
    assertButtons("Replace key", "Remove key", "Check again · 1 credit")
  }

  @Test
  fun aKeyKeptForThisRunSaysSo() = test(saved(valid(), SecretStorageKind.ThisRunOnly)) {
    status(
      "Key ending in 4f2a works.",
      "DeckBox cannot keep your key in this computer's credential store. " +
        "Your key is kept until you quit and will be asked for again.",
    )
    onNodeWithText("Stored in", substring = true).assertDoesNotExist()
  }

  @Test
  fun everyStoreIsNamed() {
    val lines = mapOf(
      SecretStorageKind.LinuxSecretService to "Stored in your keyring, not in DeckBox's files.",
      SecretStorageKind.WindowsProtectedFile to "Stored in the file %LOCALAPPDATA%\\DeckBox\\scrydex.bin.",
    )
    for ((storage, line) in lines) test(saved(valid(), storage)) { status(line) }
  }

  @Test
  fun anUnreadableKeyCanBeReadAgain() {
    val stores = mapOf(
      SecretStorageKind.MacKeychain to "the macOS Keychain",
      SecretStorageKind.LinuxSecretService to "your keyring",
      SecretStorageKind.WindowsProtectedFile to "the file %LOCALAPPDATA%\\DeckBox\\scrydex.bin",
    )
    for ((storage, name) in stores) {
      test(ScrydexKeyState.Unreadable(storage, canRetry = true)) {
        status(
          "DeckBox could not read your key from $name.",
          "Try again and allow access if your computer asks. You can also replace or remove the key.",
        )
        assertButtons("Try again", "Replace key", "Remove key")
        assertAbsent("Check again · 1 credit")
        onNodeWithText("Key ending in", substring = true).assertDoesNotExist()
        onNodeWithText("Credits used this billing cycle", substring = true).assertDoesNotExist()
      }
    }
  }

  @Test
  fun tryAgainShowsTheKeyItRead() = test(unreadable) {
    store.onRetryRead = { saved(valid()) }

    onNodeWithText("Try again").performClick()
    waitForIdle()

    status("Key ending in 4f2a works.")
    assertThat(store.retryReadCount).isEqualTo(1)
    onNodeWithText("Replace key").assertIsFocused()
  }

  @Test
  fun aFailedTryAgainSaysSo() = test(unreadable) {
    store.onRetryRead = { unreadable }
    assertAbsent(STILL_UNREADABLE)

    onNodeWithText("Try again").performClick()
    waitForIdle()

    status("DeckBox could not read your key from the macOS Keychain.", STILL_UNREADABLE)
    onNodeWithText("Try again").assertExists()

    store.setState(saved(valid()))
    waitForIdle()
    status("Key ending in 4f2a works.")
    assertAbsent(STILL_UNREADABLE)
  }

  @Test
  fun aKeyIsRemovedOnceConfirmed() = test(saved(valid())) {
    onNodeWithText("Remove key").performClick()
    onNodeWithText(REMOVE_QUESTION).assertIsDisplayed()
    assertThat(store.removeCount, "before the answer").isEqualTo(0)

    onNodeWithText("Remove").performClick()
    waitForIdle()

    assertAbsent(REMOVE_QUESTION)
    assertThat(store.removeCount).isEqualTo(1)
    status("Enter your Scrydex team ID and API key to browse cards and prices.")
    teamId.assertIsFocused()
  }

  @Test
  fun cancellingARemovalChangesNothing() = test(saved(valid())) {
    val answers = listOf<ComposeUiTest.() -> Unit>(
      { onNodeWithText("Cancel").performClick() },
      { press(Key.Enter) }, // Cancel has the focus
    )
    for (answer in answers) {
      onNodeWithText("Remove key").performClick()
      onNodeWithText("Cancel").assertIsFocused()
      answer()
      waitForIdle()

      assertAbsent(REMOVE_QUESTION)
      status("Key ending in 4f2a works.")
    }
    assertThat(store.removeCount).isEqualTo(0)
  }

  @Test
  fun aDamagedKeyCanOnlyBeReplacedOrRemoved() = test(unreadable.copy(canRetry = false)) {
    status("The stored key could not be read on this computer.", "Replace it or remove it.")
    assertButtons("Replace key", "Remove key")
    assertAbsent("Try again", "Check again · 1 credit")
  }

  @Test
  fun aKeyThatCouldNotBeDeletedIsReported() = test(saved(valid())) {
    store.refusesToDelete = true

    onNodeWithText("Remove key").performClick()
    onNodeWithText("Remove").performClick()
    waitForIdle()

    status(
      "Enter your Scrydex team ID and API key to browse cards and prices.",
      "DeckBox no longer uses your key, but could not delete it from the macOS Keychain. " +
        "You can delete it there yourself.",
    )
    teamId.assertIsFocused()
  }

  @Test
  fun aSavedKeyIsNowhereOnTheScreen() = test {
    teamId.performTextInput(TEAM_ID)
    apiKey.performTextInput(API_KEY)
    assertThat(semantics(), "while it is masked").doesNotContain(API_KEY)

    onNodeWithContentDescription("Show API key").performScrollTo().performClick()
    assertThat(semantics(), "while it is shown").contains(API_KEY)

    onNodeWithText("Save and check").performScrollTo().performClick()
    waitForIdle()

    assertThat(runBlocking { store.credentials() }?.apiKey).isEqualTo(API_KEY)
    status("Key ending in 4f2a works.")
    assertHasNoKey()

    onNodeWithText("Replace key").performClick()
    waitForIdle()
    assertHasNoKey()
    for (field in listOf(teamId, apiKey)) field.assertText("")
    // Undo does not bring it back either
    apiKey.performKeyInput {
      keyDown(Key.MetaLeft)
      pressKey(Key.Z)
      keyUp(Key.MetaLeft)
    }
    waitForIdle()
    assertHasNoKey()
  }

  @Test
  fun aSaveShowsThatItRunsAndThenItsResult() = test {
    val answer = CompletableDeferred<KeyCheck>()
    store.onCheck = { answer.await() }

    teamId.performTextInput(TEAM_ID)
    apiKey.performTextInput("  $API_KEY ")
    onNodeWithText("Save and check").performScrollTo().performClick()
    waitForIdle()
    status("Checking your key...")
    assertHasNoKey()

    answer.complete(KeyCheck.NotAccepted)
    waitForIdle()
    status("Scrydex did not accept this key.")
    assertThat(runBlocking { store.credentials() }?.apiKey).isEqualTo(API_KEY)
  }

  @Test
  fun blankFieldsHaveAnErrorUntilTheyAreFilled() = test {
    onNodeWithText("Save and check").performScrollTo().performClick()
    waitForIdle()

    teamId.assertError("Enter your Scrydex team ID.")
    apiKey.assertError("Enter your Scrydex API key.")
    assertThat(store.saveCount).isEqualTo(0)

    teamId.performTextInput(TEAM_ID)
    teamId.assertError(null)
    apiKey.assertError("Enter your Scrydex API key.")
  }

  @Test
  fun replacingCanBeCancelled() = test(saved(valid())) {
    onNodeWithText("Replace key").performClick()
    apiKey.performTextInput(API_KEY)
    onNodeWithText("Cancel").performScrollTo().performClick()
    waitForIdle()

    assertHasNoKey()
    assertButtons("Replace key", "Remove key")
    onNodeWithText("Replace key").assertIsFocused().performClick()
    apiKey.assertText("")
    assertThat(store.saveCount).isEqualTo(0)
  }

  @Test
  fun aKeyIsCheckedAgain() = test {
    saveKey()
    store.onCheck = { KeyCheck.CreditCapReached }

    onNodeWithText("Check again · 1 credit").performScrollTo().performClick()
    waitForIdle()

    status("Your Scrydex credit cap has been reached.")
    assertThat(store.checkCount).isEqualTo(1)
  }

  @Test
  fun everythingWorksWithTheKeyboardAlone() = test {
    press(Key.Tab) // Back
    press(Key.Tab) // See Scrydex plans
    onNodeWithText("See Scrydex plans").assertIsFocused()
    press(Key.Tab)
    onNode(isFocused()).performTextInput(TEAM_ID)
    press(Key.Tab)
    onNode(isFocused()).performTextInput(API_KEY)
    press(Key.Tab)
    onNodeWithContentDescription("Show API key").assertIsFocused()
    press(Key.Spacebar)
    onNodeWithContentDescription("Hide API key").assertIsFocused()
    press(Key.Tab)
    onNodeWithText("Save and check").assertIsFocused()
    press(Key.Enter)
    status("Key ending in 4f2a works.")
    onNodeWithText("Replace key").assertIsFocused()

    repeat(2) { press(Key.Tab) }
    onNodeWithText("Check again · 1 credit").assertIsFocused()
    val answer = CompletableDeferred<KeyCheck>()
    store.onCheck = { answer.await() }
    press(Key.Enter)
    assertThat(store.checkCount).isEqualTo(1)
    assertAbsent("Check again · 1 credit")
    answer.complete(valid())
    waitForIdle()

    onNodeWithText("Replace key").assertIsFocused()
    press(Key.Enter)
    teamId.assertIsFocused().performTextInput(TEAM_ID)
    press(Key.Tab)
    onNode(isFocused()).performTextInput(API_KEY)
    press(Key.Enter) // Saves from the field
    assertThat(store.saveCount).isEqualTo(2)

    press(Key.Tab)
    onNodeWithText("Remove key").assertIsFocused()
    press(Key.Spacebar)
    onNodeWithText("Cancel").assertIsFocused()
    press(Key.Enter)
    onNodeWithText("Remove key").assertIsFocused()
    press(Key.Spacebar)
    press(Key.Tab)
    onNodeWithText("Remove").assertIsFocused()
    press(Key.Enter)
    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    teamId.assertIsFocused()
  }

  @Test
  fun theLimitIsSavedOnEnterAndOnLeavingTheField() = test {
    usage.spentToday = 37
    waitForIdle()
    limit.assertText("150")
    onNodeWithText("credits a day · 37 used today · resets at midnight").assertExists()

    limit.performTextClearance()
    limit.performTextInput("200")
    assertThat(usage.dailyCreditLimit, "while typing").isEqualTo(150)
    press(Key.Enter)
    assertThat(usage.dailyCreditLimit).isEqualTo(200)
    limit.assertText("200")

    limit.performTextClearance()
    limit.performTextInput("25")
    press(Key.Tab)
    assertThat(usage.dailyCreditLimit).isEqualTo(25)
  }

  @Test
  fun anEmptyLimitIsNone() = test {
    limit.performTextClearance()
    press(Key.Enter)

    assertThat(usage.dailyCreditLimit).isNull()
    onNodeWithText("0 used today · resets at midnight").assertExists()
    onNodeWithText("No limit").assertExists()
  }

  @Test
  fun theLimitTakesOnlyDigits() = test {
    for (text in listOf("-5", "1.5", "abc", "1234567")) {
      limit.performTextClearance()
      limit.performTextInput(text)
      limit.assertText("")
    }
  }

  @Test
  fun theNoticeTheLimitAndEveryCostAreThere() = test {
    onNodeWithText("The desktop app needs your own paid Scrydex plan.").assertExists()
    onNodeWithText(
      "DeckBox does not include or sell one. Every request this app sends is billed to your Scrydex account in " +
        "credits. Scrydex keeps charging past your plan's credits unless you set a cap in your Scrydex dashboard. " +
        "Set one. Decks, collections and favorites keep working without a key.",
    ).assertExists()
    onNodeWithText(
      "When the limit is reached this app stops sending requests until tomorrow or until you raise it. " +
        "This is DeckBox's own count, not Scrydex's.",
    ).assertExists()
    val costs = mapOf(
      "Open an expansion for the first time" to "1 credit per 100 cards, prices included",
      "Search" to "1 credit per page of 100 results",
      "Open a card that is not loaded yet" to "1 credit",
      "Refresh a card's prices, when you ask" to "1 credit",
      "Refresh an expansion or a deck's prices, when you ask" to "about 1 credit per 100 cards",
      "Load or refresh the expansion list" to "1 credit per page",
      "Show cards and prices already downloaded" to "Free. Never refreshed unless you ask",
      "Open, edit or validate a deck" to "Free",
      "Check this key" to "1 credit",
    )
    for ((action, cost) in costs) onNodeWithText(action).assert(hasText(cost))
    onNodeWithText("Estimates from Scrydex's published rates. Scrydex decides the actual charge.").assertExists()
  }

  @Test
  fun theNoticeLinksToScrydexsPlans() = test {
    onNodeWithText("See Scrydex plans").performClick()

    assertThat(runBlocking { navigator.awaitNextScreen() }).isEqualTo(UrlScreen(SCRYDEX_PRICING_URL))
  }

  /** What the desktop app shows until #496 binds a store that accepts keys. */
  @Test
  fun withAStoreThatAcceptsNoKeyThePaneIsNotThere() {
    for (size in listOf(phone, desktop)) {
      runComposeUiTest {
        setRealSettings(
          screen = SettingsScreen(Page.Scrydex),
          size = size,
          keyEntry = true,
          credentialStore = NoScrydexCredentials,
        )
        onNodeWithText("Settings").assertExists()
        assertAbsent("Scrydex connection", "Team ID")
      }
    }
  }

  /** Until #500 binds a limit that is kept. */
  @Test
  fun aLimitThatIsNotKeptGoesBack() = runComposeUiTest {
    setRealSettings(SettingsScreen(Page.Scrydex), keyEntry = true, directModeUsage = NoDirectModeUsage)

    limit.performTextInput("200")
    press(Key.Enter)

    limit.assertText("")
    onNodeWithText("No limit").assertExists()
  }

  private fun saved(check: KeyCheck, storage: SecretStorageKind = SecretStorageKind.MacKeychain) =
    ScrydexKeyState.Saved(keyHint = "4f2a", check = check, storage = storage)

  private fun valid(used: Int = 1_240) = KeyCheck.Valid(CreditUsage(used, total = 5_000), CheckedAt)

  private val unreadable = ScrydexKeyState.Unreadable(SecretStorageKind.MacKeychain, canRetry = true)

  private fun test(state: ScrydexKeyState = ScrydexKeyState.NoKey, block: ComposeUiTest.() -> Unit) =
    runComposeUiTest {
      store.setState(state)
      setRealSettings(
        screen = SettingsScreen(Page.Scrydex),
        keyEntry = true,
        credentialStore = store,
        directModeUsage = usage,
        navigator = navigator,
      )
      block()
    }

  private fun ComposeUiTest.saveKey() {
    teamId.performTextInput(TEAM_ID)
    apiKey.performTextInput(API_KEY)
    onNodeWithText("Save and check").performScrollTo().performClick()
    waitForIdle()
  }

  private val ComposeUiTest.teamId get() = onNode(hasSetTextAction() and hasText("Team ID"))
  private val ComposeUiTest.apiKey get() = onNode(hasSetTextAction() and hasText("API key"))
  private val ComposeUiTest.limit get() = onNode(hasSetTextAction() and hasText("Daily limit in this app"))

  /** The one node that announces the status, which has to hold all [texts]. */
  private fun ComposeUiTest.status(vararg texts: String): SemanticsNodeInteraction {
    val node = onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    for (text in texts) node.assert(hasText(text))
    return node
  }

  private fun ComposeUiTest.assertButtons(vararg texts: String) =
    texts.forEach { onNodeWithText(it).assertExists() }

  private fun ComposeUiTest.assertAbsent(vararg texts: String) =
    texts.forEach { onNodeWithText(it).assertDoesNotExist() }

  private fun SemanticsNodeInteraction.assertError(message: String?): SemanticsNodeInteraction {
    assertThat(fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error)).isEqualTo(message)
    return this
  }

  private fun SemanticsNodeInteraction.assertText(text: String): SemanticsNodeInteraction {
    assertThat(fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text).isEqualTo(text)
    return this
  }

  private fun ComposeUiTest.press(key: Key) {
    // A dialog is a second root, above the first
    onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
    waitForIdle()
  }

  private fun ComposeUiTest.assertHasNoKey() {
    assertThat(semantics()).doesNotContain(API_KEY)
    assertThat(semantics()).doesNotContain(TEAM_ID)
  }

  /** Every property of every node, as text. */
  private fun ComposeUiTest.semantics(): String =
    onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
      .flatMap { node -> node.config.map { (key, value) -> "${key.name}=$value" } }
      .joinToString("\n")
}

private const val STILL_UNREADABLE = "Still could not read your key."
private const val REMOVE_QUESTION = "Remove your Scrydex key from this computer?"
private const val TEAM_ID = "fake-team-id"
private const val API_KEY = "fake-api-key-4f2a"
private val CheckedAt = FakeScrydexCredentialStore.CheckedAt
