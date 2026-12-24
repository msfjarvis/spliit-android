/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import android.annotation.SuppressLint
import androidx.glance.wear.core.ContainerInfo
import androidx.glance.wear.core.WearWidgetParams
import androidx.glance.wear.core.WidgetInstanceId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@SuppressLint("RestrictedApi")
class WearWidgetsTest {
  @Test
  fun resolveWidgetLayoutModeDistinguishesSmallLargeAndFullRound() {
    assertEquals(
      WidgetLayoutMode.SMALL,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_SMALL, 162.8f, 44f)),
    )
    assertEquals(
      WidgetLayoutMode.SMALL,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_SMALL, 200f, 60f)),
    )
    assertEquals(
      WidgetLayoutMode.LARGE,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_LARGE, 150f, 120f)),
    )
    assertEquals(
      WidgetLayoutMode.LARGE,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_LARGE, 195f, 104f)),
    )
    assertEquals(
      WidgetLayoutMode.LARGE,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_TILE_COMPAT, 180f, 136f)),
    )
    assertEquals(
      WidgetLayoutMode.LARGE,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_SMALL, 180f, 130f)),
    )
    assertEquals(
      WidgetLayoutMode.FULL_ROUND,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_LARGE, 200f, 200f)),
    )
    assertEquals(
      WidgetLayoutMode.FULL_ROUND,
      resolveWidgetLayoutMode(params(ContainerInfo.CONTAINER_TYPE_LARGE, 227f, 227f)),
    )
  }

  @Test
  fun participantInitialsHandlesMultiWordSingleWordAndBlankNames() {
    assertEquals("SK", participantInitials("Sarah K."))
    assertEquals("AJ", participantInitials("  Alex   Jordan  "))
    assertEquals("BR", participantInitials("Bruno"))
    assertEquals("L", participantInitials("L"))
    assertEquals("$", participantInitials("   "))
  }

  private fun params(containerType: Int, widthDp: Float, heightDp: Float) =
    WearWidgetParams(
      instanceId = WidgetInstanceId(namespace = "test", id = 1),
      containerType = containerType,
      widthDp = widthDp,
      heightDp = heightDp,
      horizontalPaddingDp = 8f,
      verticalPaddingDp = 8f,
      cornerRadiusDp = 16f,
    )
}
