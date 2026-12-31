package app.deckbox.android

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import app.deckbox.android.di.ActivityComponent
import app.deckbox.core.di.ComponentHolder
import app.deckbox.features.decks.api.screen.DecksScreen
import com.slack.circuit.backstack.rememberSaveableBackStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.foundation.rememberDefaultCircuitSaver

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val component = ComponentHolder.component<ActivityComponent.Factory>()
      .create(this)

    WindowCompat.setDecorFitsSystemWindows(window, false)

    setContent {
      val backstack = rememberSaveableBackStack(
        remember { listOf(DecksScreen()) },
        circuitSaver = rememberDefaultCircuitSaver(),
      )
      val navigator = rememberCircuitNavigator(backstack)

      component.deckBoxContent(
        backstack,
        navigator,
        { url ->
          val intent = CustomTabsIntent.Builder().build()
          intent.launchUrl(this@MainActivity, Uri.parse(url))
        },
        Modifier,
      )
    }
  }
}
