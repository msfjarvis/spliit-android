/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.qr

import dev.msfjarvis.android.template.parseLink

/** The server and group named by a Spliit share QR code. */
data class GroupQrPayload(val instanceUrl: String, val groupId: String)

/** A QR payload is untrusted input; accept only HTTPS Spliit-style group links. */
fun parseGroupQrPayload(payload: String): GroupQrPayload? {
  // Unlike pasted links, a QR code must name its server; a random word is not an invitation.
  if (!payload.trim().contains("://")) return null
  return parseLink(payload)?.let { (instance, groupId) -> GroupQrPayload(instance, groupId) }
}
