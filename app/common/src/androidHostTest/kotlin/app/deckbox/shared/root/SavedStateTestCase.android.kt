package app.deckbox.shared.root

import android.os.Parcel
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
actual abstract class SavedStateTestCase {
  actual fun throughProcessDeath(state: Map<String, List<Any?>>): Map<String, List<Any?>> {
    val bytes = Parcel.obtain().run {
      writeMap(state)
      marshall().also { recycle() }
    }
    return Parcel.obtain().run {
      unmarshall(bytes, 0, bytes.size)
      setDataPosition(0)
      val restored = mutableMapOf<String, List<Any?>>()
      readMap(restored, SavedStateTestCase::class.java.classLoader, String::class.java, List::class.java)
      restored.also { recycle() }
    }
  }
}
