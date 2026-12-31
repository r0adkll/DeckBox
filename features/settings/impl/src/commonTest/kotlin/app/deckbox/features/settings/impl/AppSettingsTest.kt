package app.deckbox.features.settings.impl

import app.cash.turbine.test
import app.deckbox.core.settings.EnumSetting
import app.deckbox.core.settings.EnumSettingProvider
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.ObservableSettings
import kotlin.reflect.KMutableProperty0
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest

class AppSettingsTest {

  private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
  private val store = MapSettings()
  private val settings = TestAppSettings(scope, store)

  @AfterTest
  fun tearDown() {
    scope.cancel()
  }

  @Test
  fun booleanSetting() = testSetting(settings::enabled, settings::observeEnabled, default = false, true, false)

  @Test
  fun longSetting() = testSetting(settings::count, settings::observeCount, default = 42L, 100L, 7L)

  @Test
  fun stringSetting() = testSetting(settings::name, settings::observeName, default = "default", "one", "two")

  @Test
  fun stringSettingWithInitializer() =
    testSetting(settings::generatedId, settings::observeGeneratedId, default = "generated-1", "one", "two")

  @Test
  fun stringOrNullSetting() = testSetting(settings::note, settings::observeNote, default = null, "one", null)

  @Test
  fun enumSetting() =
    testSetting(settings::color, settings::observeColor, default = TestColor.Red, TestColor.Blue, TestColor.Green)

  @Test
  fun customSetting() =
    testSetting(settings::numbers, settings::observeNumbers, default = listOf(0), listOf(1, 2), listOf(3))

  @Test
  fun anInitializerRunsOnceAndItsValueIsStored() {
    assertThat(settings.generatedId).isEqualTo("generated-1")
    assertThat(settings.generatedId).isEqualTo("generated-1")
    assertThat(TestAppSettings(scope, store).observeGeneratedId().value).isEqualTo("generated-1")
    assertThat(store.getStringOrNull("generatedId")).isEqualTo("generated-1")
  }

  @Test
  fun settingNullRemovesTheStoredValue() {
    settings.note = "one"
    settings.note = null

    assertThat(store.hasKey("note")).isFalse()
    assertThat(settings.note).isNull()
  }

  @Test
  fun aFlowStaysLiveWithoutCollectors() {
    val observed = settings.observeEnabled()

    settings.enabled = true

    assertThat(observed.value).isTrue()
  }

  @Test
  fun aCustomValueThatDoesNotDecodeReadsAsTheDefault() = runTest {
    store.putString("numbers", "not a number")

    assertThat(settings.numbers).isEqualTo(listOf(0))
    settings.observeNumbers().test {
      assertThat(awaitItem()).isEqualTo(listOf(0))
      settings.numbers = listOf(1)
      assertThat(awaitItem()).isEqualTo(listOf(1))
      store.putString("numbers", "1,x")
      assertThat(awaitItem()).isEqualTo(listOf(0))
    }
  }

  /** The default, a round trip through a second instance, the flow's values, and the flow's identity. */
  private fun <T> testSetting(
    property: KMutableProperty0<T>,
    observe: () -> StateFlow<T>,
    default: T,
    vararg changes: T,
  ) = runTest {
    assertThat(property.get()).isEqualTo(default)
    assertThat(observe()).isSameInstanceAs(observe())

    observe().test {
      assertThat(awaitItem()).isEqualTo(default)
      changes.forEach { change ->
        property.set(change)
        assertThat(property.get()).isEqualTo(change)
        assertThat(awaitItem()).isEqualTo(change)
      }
      expectNoEvents()
    }
  }
}

private class TestAppSettings(
  override val scope: CoroutineScope,
  override val settings: ObservableSettings,
) : AppSettings() {

  private val enabledProperty = booleanSetting("enabled")
  var enabled by enabledProperty
  fun observeEnabled() = enabledProperty.observe()

  private val countProperty = longSetting("count", defaultValue = 42L)
  var count by countProperty
  fun observeCount() = countProperty.observe()

  private val nameProperty = stringSetting("name", defaultValue = "default")
  var name by nameProperty
  fun observeName() = nameProperty.observe()

  private var generated = 0
  private val generatedIdProperty = stringSetting("generatedId") { "generated-${++generated}" }
  var generatedId by generatedIdProperty
  fun observeGeneratedId() = generatedIdProperty.observe()

  private val noteProperty = stringOrNullSetting("note")
  var note by noteProperty
  fun observeNote() = noteProperty.observe()

  private val colorProperty = enumSetting("color", TestColor)
  var color by colorProperty
  fun observeColor() = colorProperty.observe()

  private val numbersProperty = customSetting(
    key = "numbers",
    defaultValue = listOf(0),
    getter = { stored -> stored.split(",").map { it.toInt() } },
    setter = { it.joinToString(",") },
  )
  var numbers by numbersProperty
  fun observeNumbers() = numbersProperty.observe()
}

private enum class TestColor(override val storageKey: String) : EnumSetting {
  Red("red"),
  Green("green"),
  Blue("blue"),
  ;

  companion object : EnumSettingProvider<TestColor> {
    override fun fromStorageKey(key: String?): TestColor = entries.find { it.storageKey == key } ?: Red
  }
}
