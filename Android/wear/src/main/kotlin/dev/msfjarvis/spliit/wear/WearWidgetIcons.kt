/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import androidx.compose.remote.creation.compose.capture.RemoteImageVector
import androidx.compose.remote.creation.compose.capture.path
import androidx.compose.remote.creation.compose.shaders.RemoteBrush
import androidx.compose.remote.creation.compose.shaders.solidColor
import androidx.compose.remote.creation.compose.state.RemoteColor
import androidx.compose.remote.creation.compose.state.RemoteStrokeCap
import androidx.compose.remote.creation.compose.state.RemoteStrokeJoin
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.vector.RemotePathScope

internal object WearWidgetIcons {
  val Handshake: RemoteImageVector by lazy {
    strokeIcon("Handshake", strokeWidth = 1.75f) {
      moveTo(2.5f.rf, 10.5f.rf)
      lineTo(6.2f.rf, 7.2f.rf)
      lineTo(9.8f.rf, 7.2f.rf)
      moveTo(21.5f.rf, 10.5f.rf)
      lineTo(17.8f.rf, 7.2f.rf)
      lineTo(13.8f.rf, 7.2f.rf)
      lineTo(10.2f.rf, 10.4f.rf)
      quadTo(9.2f.rf, 11.4f.rf, 10.4f.rf, 12.3f.rf)
      quadTo(11.3f.rf, 12.9f.rf, 12.4f.rf, 11.9f.rf)
      lineTo(14.5f.rf, 10.0f.rf)
      moveTo(14.5f.rf, 10.0f.rf)
      lineTo(18.0f.rf, 13.5f.rf)
      quadTo(18.8f.rf, 14.3f.rf, 17.8f.rf, 15.2f.rf)
      quadTo(16.9f.rf, 15.9f.rf, 16.0f.rf, 15.1f.rf)
      lineTo(14.3f.rf, 13.5f.rf)
      moveTo(16.0f.rf, 15.1f.rf)
      quadTo(16.6f.rf, 16.1f.rf, 15.7f.rf, 16.9f.rf)
      quadTo(14.8f.rf, 17.6f.rf, 13.9f.rf, 16.8f.rf)
      lineTo(12.2f.rf, 15.2f.rf)
      moveTo(13.9f.rf, 16.8f.rf)
      quadTo(14.2f.rf, 17.8f.rf, 13.2f.rf, 18.4f.rf)
      quadTo(12.2f.rf, 18.9f.rf, 11.3f.rf, 18.1f.rf)
      lineTo(6.2f.rf, 13.6f.rf)
      lineTo(2.5f.rf, 10.5f.rf)
      moveTo(21.5f.rf, 10.5f.rf)
      lineTo(18.0f.rf, 13.5f.rf)
    }
  }

  val Receipt: RemoteImageVector by lazy {
    strokeIcon("Receipt", strokeWidth = 1.9f) {
      moveTo(6f.rf, 3.5f.rf)
      lineTo(18f.rf, 3.5f.rf)
      lineTo(18f.rf, 20.5f.rf)
      lineTo(15.5f.rf, 18.5f.rf)
      lineTo(13.5f.rf, 20.5f.rf)
      lineTo(12f.rf, 18.5f.rf)
      lineTo(10.5f.rf, 20.5f.rf)
      lineTo(8.5f.rf, 18.5f.rf)
      lineTo(6f.rf, 20.5f.rf)
      close()
      moveTo(9f.rf, 8.5f.rf)
      lineTo(15f.rf, 8.5f.rf)
      moveTo(9f.rf, 12.5f.rf)
      lineTo(13.5f.rf, 12.5f.rf)
    }
  }

  val Swap: RemoteImageVector by lazy {
    strokeIcon("Swap", strokeWidth = 2f) {
      moveTo(5f.rf, 9f.rf)
      lineTo(19f.rf, 9f.rf)
      moveTo(15f.rf, 5f.rf)
      lineTo(19f.rf, 9f.rf)
      lineTo(15f.rf, 13f.rf)
      moveTo(19f.rf, 15f.rf)
      lineTo(5f.rf, 15f.rf)
      moveTo(9f.rf, 11f.rf)
      lineTo(5f.rf, 15f.rf)
      lineTo(9f.rf, 19f.rf)
    }
  }

  val Add: RemoteImageVector by lazy {
    strokeIcon("Add", strokeWidth = 2.4f) {
      moveTo(12f.rf, 5.5f.rf)
      lineTo(12f.rf, 18.5f.rf)
      moveTo(5.5f.rf, 12f.rf)
      lineTo(18.5f.rf, 12f.rf)
    }
  }

  val ArrowForward: RemoteImageVector by lazy {
    strokeIcon("ArrowForward", strokeWidth = 2.1f) {
      moveTo(5f.rf, 12f.rf)
      lineTo(19f.rf, 12f.rf)
      moveTo(13f.rf, 6f.rf)
      lineTo(19f.rf, 12f.rf)
      lineTo(13f.rf, 18f.rf)
    }
  }

  private fun strokeIcon(
    name: String,
    strokeWidth: Float,
    pathBuilder: RemotePathScope.() -> Unit,
  ): RemoteImageVector =
    RemoteImageVector.Builder(
        name = name,
        defaultWidth = 24.rdp,
        defaultHeight = 24.rdp,
        viewportWidth = 24f.rf,
        viewportHeight = 24f.rf,
        tintColor = RemoteColor.White,
      )
      .path(
        fill = null,
        stroke = RemoteBrush.solidColor(RemoteColor.White),
        strokeLineWidth = strokeWidth.rf,
        strokeLineCap = RemoteStrokeCap.Round,
        strokeLineJoin = RemoteStrokeJoin.Round,
        pathBuilder = pathBuilder,
      )
      .build()
}
