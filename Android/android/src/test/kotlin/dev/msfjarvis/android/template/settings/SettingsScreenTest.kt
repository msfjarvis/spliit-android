/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class SettingsScreenTest {
  @Test
  fun externalDestinationsAreAndroidAppropriateAndHaveNoUnpublishedStoreListing() {
    assertEquals(
      listOf(
        "https://spliit.app/?ref=android-app",
        "https://github.com/spliit-app",
        "https://github.com/spliit-app/spliit-ios/issues",
      ),
      SettingsLink.entries.map(SettingsLink::url),
    )
    assertFalse(SettingsLink.entries.any { "play.google.com" in it.url })
    assertFalse(SettingsLink.entries.any { "apps.apple.com" in it.url })
  }
}
