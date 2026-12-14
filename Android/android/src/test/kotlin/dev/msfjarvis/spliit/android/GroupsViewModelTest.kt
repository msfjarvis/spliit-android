/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android

import dev.msfjarvis.spliit.android.storage.RememberedGroup
import dev.msfjarvis.spliit.android.ui.GroupListItem
import dev.msfjarvis.spliit.android.ui.GroupListSection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GroupsViewModelTest {
  @Test
  fun `local membership and sections reconcile immediately using cached summaries`() {
    val remote =
      GroupListItem(
        id = "https://spliit.app/|home",
        instanceUrl = "https://spliit.app/",
        groupId = "home",
        name = "Remote name",
        participantCount = 4,
      )
    val saved =
      listOf(
        RememberedGroup(
          instanceUrl = "https://spliit.app/",
          groupId = "home",
          name = "Local name",
          isStarred = true,
        ),
        RememberedGroup("https://self-hosted.example/", "new", "New group"),
      )

    assertEquals(
      listOf(
        remote.copy(section = GroupListSection.STARRED),
        GroupListItem(
          id = "https://self-hosted.example/|new",
          instanceUrl = "https://self-hosted.example/",
          groupId = "new",
          name = "New group",
          section = GroupListSection.RECENT,
        ),
      ),
      reconcileGroups(
        saved,
        mapOf((remote.instanceUrl to remote.groupId) to remote),
      ),
    )
  }

  @Test
  fun `forgotten membership disappears even while stale summary remains cached`() {
    val cached =
      GroupListItem(
        id = "https://spliit.app/|forgotten",
        instanceUrl = "https://spliit.app/",
        groupId = "forgotten",
        name = "Cached group",
        participantCount = 3,
      )

    assertEquals(
      emptyList<GroupListItem>(),
      reconcileGroups(emptyList(), mapOf((cached.instanceUrl to cached.groupId) to cached)),
    )
  }
}
