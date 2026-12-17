/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.receipt

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ReceiptPhotoTest {
  @Test
  fun readsGrandTotalRatherThanTax() = runBlocking {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val photo = File.createTempFile("receipt-test-", ".jpg", instrumentation.targetContext.cacheDir)
    instrumentation.context.assets.open("receipt-total.jpg").use { input ->
      photo.outputStream().use { input.copyTo(it) }
    }
    val scanner = MlKitReceiptScanner(instrumentation.targetContext)
    try {
      val scan = scanner.scan(Uri.fromFile(photo), emptyList())
      assertEquals("111.39", scan.total?.toPlainString())
    } finally {
      scanner.close()
      photo.delete()
    }
  }
}
