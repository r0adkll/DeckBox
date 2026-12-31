package app.deckbox.shared

import assertk.assertThat
import assertk.assertions.isTrue
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * Paging uses [Dispatchers.Main], which throws on desktop unless `kotlinx-coroutines-swing` is on the runtime classpath.
 */
class MainDispatcherTest {

  @Test
  fun mainDispatcherRunsOnTheSwingEventThread() {
    val isEventThread = runBlocking {
      withContext(Dispatchers.Main) { SwingUtilities.isEventDispatchThread() }
    }

    assertThat(isEventThread).isTrue()
  }
}
