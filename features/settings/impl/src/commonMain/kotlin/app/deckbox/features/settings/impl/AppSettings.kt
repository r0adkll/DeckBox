package app.deckbox.features.settings.impl

import app.deckbox.core.settings.EnumSetting
import app.deckbox.core.settings.EnumSettingProvider
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.ObservableSettings
import com.russhwolf.settings.coroutines.getBooleanFlow
import com.russhwolf.settings.coroutines.getLongFlow
import com.russhwolf.settings.coroutines.getStringFlow
import com.russhwolf.settings.coroutines.getStringOrNullFlow
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalSettingsApi::class)
abstract class AppSettings {
  abstract val scope: CoroutineScope
  abstract val settings: ObservableSettings

  fun booleanSetting(key: String, defaultValue: Boolean = false) = object : SettingsProperty<Boolean> {
    override fun getValue(thisRef: AppSettings, property: KProperty<*>): Boolean {
      return settings.getBoolean(key, defaultValue)
    }

    override fun setValue(thisRef: AppSettings, property: KProperty<*>, value: Boolean) {
      settings.putBoolean(key, value)
    }

    private val flow: StateFlow<Boolean> by lazy {
      settings.getBooleanFlow(key, defaultValue)
        .stateIn(scope, SharingStarted.Eagerly, settings.getBoolean(key, defaultValue))
    }

    override fun observe(): StateFlow<Boolean> = flow
  }

  fun longSetting(key: String, defaultValue: Long = 0L) = object : SettingsProperty<Long> {
    override fun getValue(thisRef: AppSettings, property: KProperty<*>): Long {
      return settings.getLong(key, defaultValue)
    }

    override fun setValue(thisRef: AppSettings, property: KProperty<*>, value: Long) {
      settings.putLong(key, value)
    }

    private val flow: StateFlow<Long> by lazy {
      settings.getLongFlow(key, defaultValue)
        .stateIn(scope, SharingStarted.Eagerly, settings.getLong(key, defaultValue))
    }

    override fun observe(): StateFlow<Long> = flow
  }

  fun stringSetting(key: String, defaultValue: String = "") = object : SettingsProperty<String> {
    override fun getValue(thisRef: AppSettings, property: KProperty<*>): String {
      return settings.getString(key, defaultValue)
    }

    override fun setValue(thisRef: AppSettings, property: KProperty<*>, value: String) {
      settings.putString(key, value)
    }

    private val flow: StateFlow<String> by lazy {
      settings.getStringFlow(key, defaultValue)
        .stateIn(scope, SharingStarted.Eagerly, settings.getString(key, defaultValue))
    }

    override fun observe(): StateFlow<String> = flow
  }

  /**
   * A setting whose value [initializer] creates when none is stored. [onInitialized] runs once that value is
   * written, and before it is first returned.
   */
  fun stringSetting(
    key: String,
    onInitialized: () -> Unit = {},
    initializer: () -> String,
  ) = object : SettingsProperty<String> {
    private fun initialize(): String {
      val value = initializer()
      settings.putString(key, value)
      onInitialized()
      return value
    }

    override fun getValue(thisRef: AppSettings, property: KProperty<*>): String {
      if (!settings.hasKey(key)) {
        initialize()
      }
      return settings.getStringOrNull(key)
        ?: throw IllegalStateException("This value should have been initialized")
    }

    override fun setValue(thisRef: AppSettings, property: KProperty<*>, value: String) {
      settings.putString(key, value)
    }

    private val flow: StateFlow<String> by lazy {
      val defaultValue = if (!settings.hasKey(key)) {
        initialize()
      } else {
        settings.getStringOrNull(key)!!
      }
      settings.getStringOrNullFlow(key)
        .filterNotNull()
        .stateIn(scope, SharingStarted.Eagerly, defaultValue)
    }

    override fun observe(): StateFlow<String> = flow
  }

  fun stringOrNullSetting(key: String) = object : SettingsProperty<String?> {
    override fun getValue(thisRef: AppSettings, property: KProperty<*>): String? {
      return settings.getStringOrNull(key)
    }

    override fun setValue(thisRef: AppSettings, property: KProperty<*>, value: String?) {
      if (value == null) {
        settings.remove(key)
      } else {
        settings.putString(key, value)
      }
    }

    private val flow: StateFlow<String?> by lazy {
      settings.getStringOrNullFlow(key)
        .stateIn(scope, SharingStarted.Eagerly, settings.getStringOrNull(key))
    }

    override fun observe(): StateFlow<String?> = flow
  }

  inline fun <reified T> enumSetting(
    key: String,
    provider: EnumSettingProvider<T>,
  ) where T : Enum<T>, T : EnumSetting = object : SettingsProperty<T> {
    override fun getValue(thisRef: AppSettings, property: KProperty<*>): T {
      return settings.getStringOrNull(key).let { storageKey ->
        provider.fromStorageKey(storageKey)
      }
    }

    override fun setValue(thisRef: AppSettings, property: KProperty<*>, value: T) {
      settings.putString(key, value.storageKey)
    }

    private val flow: StateFlow<T> by lazy {
      val currentValue = settings.getStringOrNull(key).let(provider::fromStorageKey)
      settings.getStringOrNullFlow(key)
        .map(provider::fromStorageKey)
        .stateIn(scope, SharingStarted.Eagerly, currentValue)
    }

    override fun observe(): StateFlow<T> = flow
  }

  /** A setting stored as text. A stored value that [getter] cannot decode reads as [defaultValue]. */
  inline fun <reified T> customSetting(
    key: String,
    defaultValue: T,
    crossinline getter: (String) -> T,
    crossinline setter: (T) -> String,
  ) = object : SettingsProperty<T> {
    override fun getValue(thisRef: AppSettings, property: KProperty<*>): T {
      return decode(settings.getStringOrNull(key))
    }

    override fun setValue(thisRef: AppSettings, property: KProperty<*>, value: T) {
      settings.putString(key, setter(value))
    }

    private val flow: StateFlow<T> by lazy {
      val currentValue = decode(settings.getStringOrNull(key))
      settings.getStringOrNullFlow(key)
        .map(::decode)
        .stateIn(scope, SharingStarted.Eagerly, currentValue)
    }

    override fun observe(): StateFlow<T> = flow

    // SerializationException and NumberFormatException are both IllegalArgumentExceptions
    private fun decode(raw: String?): T = try {
      raw?.let(getter) ?: defaultValue
    } catch (_: IllegalArgumentException) {
      defaultValue
    }
  }

  interface SettingsProperty<V> : ReadWriteProperty<AppSettings, V> {
    /**
     * The setting's value, kept live from the first call onwards.
     *
     * Every call returns the same flow. Callers observe settings from composition, where a
     * fresh flow per call would restart collection on every recomposition and leave behind
     * another collector and preferences listener in the app scope each time.
     */
    fun observe(): StateFlow<V>
  }
}
