/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.msfjarvis.spliit.android.R

/** Immutable display data for one remembered group. */
data class GroupListItem(
  val id: String,
  val name: String,
  val instanceUrl: String = "",
  val groupId: String = "",
  val participantCount: Int? = null,
  val createdAt: String? = null,
  val section: GroupListSection = GroupListSection.RECENT,
)

enum class GroupListSection {
  STARRED,
  RECENT,
  ARCHIVED,
}

/** State consumed by [GroupsListScreen]; errors may coexist with usable local group entries. */
data class GroupsListUiState(
  val groups: List<GroupListItem> = emptyList(),
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val errorMessage: String? = null,
)

/**
 * Groups-list screen boundary. The caller owns data, loading, errors and refresh/add operations;
 * this composable only owns the temporary URL-dialog input and visibility.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsListScreen(
  state: GroupsListUiState,
  onRefresh: () -> Unit,
  onAddGroupUrl: (String) -> Unit,
  onCreateGroup: () -> Unit,
  onSettings: () -> Unit,
  onScanGroup: () -> Unit,
  onOpenGroup: (GroupListItem) -> Unit,
  onStar: (GroupListItem) -> Unit,
  onArchive: (GroupListItem) -> Unit,
  onForget: (GroupListItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isAddDialogVisible by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.groups_title)) },
        actions = {
          var expanded by rememberSaveable { mutableStateOf(false) }
          Box {
            IconButton(onClick = { expanded = true }) {
              Icon(
                Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.groups_actions),
              )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.groups_refresh)) },
                onClick = {
                  expanded = false
                  onRefresh()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_title)) },
                onClick = {
                  expanded = false
                  onSettings()
                },
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(onClick = { isAddDialogVisible = true }) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.groups_add_url))
      }
    },
  ) { contentPadding ->
    PullToRefreshBox(
      isRefreshing = state.isRefreshing,
      onRefresh = onRefresh,
      modifier = Modifier.fillMaxSize().padding(contentPadding),
    ) {
      GroupsListContent(
        state = state,
        onRefresh = onRefresh,
        onOpenGroup = onOpenGroup,
        onStar = onStar,
        onArchive = onArchive,
        onForget = onForget,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }

  if (isAddDialogVisible) {
    AddGroupUrlDialog(
      onDismiss = { isAddDialogVisible = false },
      onScan = {
        isAddDialogVisible = false
        onScanGroup()
      },
      onCreate = {
        isAddDialogVisible = false
        onCreateGroup()
      },
      onSubmit = { url ->
        isAddDialogVisible = false
        onAddGroupUrl(url)
      },
    )
  }
}

@Composable
private fun GroupsListContent(
  state: GroupsListUiState,
  onRefresh: () -> Unit,
  onOpenGroup: (GroupListItem) -> Unit,
  onStar: (GroupListItem) -> Unit,
  onArchive: (GroupListItem) -> Unit,
  onForget: (GroupListItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(modifier = modifier.fillMaxSize()) {
    if (state.errorMessage != null) {
      item(key = "groups-error") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
          Text(state.errorMessage, color = MaterialTheme.colorScheme.error)
          TextButton(onClick = onRefresh) {
            Text(stringResource(R.string.groups_refresh))
          }
        }
      }
    }
    when {
      state.isLoading && state.groups.isEmpty() -> {
        item(key = "groups-initial-loading") {
          Box(
            Modifier.fillParentMaxSize(),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      }
      state.groups.isEmpty() && state.errorMessage == null -> {
        item(key = "groups-empty") {
          Column(
            modifier = Modifier.fillParentMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              stringResource(R.string.groups_empty_title),
              style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.size(8.dp))
            Text(
              stringResource(R.string.groups_empty_description),
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      }
      else -> {
        GroupListSection.entries.forEach { section ->
          val rows = state.groups.filter { it.section == section }
          if (rows.isNotEmpty()) {
            item(key = "section-${section.name}") {
              Text(
                text = stringResource(section.titleResource()),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                  Modifier.padding(
                    start = 16.dp,
                    top = 16.dp,
                    bottom = 8.dp,
                  ),
              )
            }
            items(rows, key = { it.id }) { group ->
              GroupListRow(group, onOpenGroup, onStar, onArchive, onForget)
            }
          }
        }
      }
    }
    if (state.isLoading && state.groups.isNotEmpty()) {
      item(key = "groups-loading") {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
    }
  }
}

@Composable
private fun GroupListRow(
  group: GroupListItem,
  onOpen: (GroupListItem) -> Unit,
  onStar: (GroupListItem) -> Unit,
  onArchive: (GroupListItem) -> Unit,
  onForget: (GroupListItem) -> Unit,
) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  var confirmForget by rememberSaveable { mutableStateOf(false) }
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(
      Modifier.weight(1f).clickable { onOpen(group) }.padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
      Text(group.name, style = MaterialTheme.typography.titleMedium)
      if (group.participantCount != null || group.createdAt != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          group.participantCount?.let { count ->
            Text(
              pluralStringResource(R.plurals.groups_participants, count, count),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          group.createdAt?.let { date ->
            Text(
              stringResource(R.string.groups_created, date),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
    Box {
      IconButton(onClick = { expanded = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.groups_actions))
      }
      DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
          text = {
            Text(
              stringResource(
                if (group.section == GroupListSection.STARRED) R.string.groups_unstar
                else R.string.groups_star
              )
            )
          },
          onClick = {
            expanded = false
            onStar(group)
          },
        )
        DropdownMenuItem(
          text = {
            Text(
              stringResource(
                if (group.section == GroupListSection.ARCHIVED) R.string.groups_unarchive
                else R.string.groups_archive
              )
            )
          },
          onClick = {
            expanded = false
            onArchive(group)
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.groups_forget)) },
          onClick = {
            expanded = false
            confirmForget = true
          },
        )
      }
    }
  }
  HorizontalDivider()
  if (confirmForget) {
    AlertDialog(
      onDismissRequest = { confirmForget = false },
      title = { Text(stringResource(R.string.groups_forget)) },
      text = { Text(stringResource(R.string.groups_forget_warning)) },
      confirmButton = {
        TextButton(
          onClick = {
            confirmForget = false
            onForget(group)
          }
        ) {
          Text(stringResource(R.string.groups_forget))
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmForget = false }) {
          Text(stringResource(R.string.groups_cancel))
        }
      },
    )
  }
}

@Composable
private fun GroupListSection.titleResource(): Int =
  when (this) {
    GroupListSection.STARRED -> R.string.groups_starred
    GroupListSection.RECENT -> R.string.groups_recent
    GroupListSection.ARCHIVED -> R.string.groups_archived
  }

@Composable
private fun AddGroupUrlDialog(
  onDismiss: () -> Unit,
  onScan: () -> Unit,
  onCreate: () -> Unit,
  onSubmit: (String) -> Unit,
) {
  var url by rememberSaveable { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.groups_add_url_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = url,
          onValueChange = { url = it },
          label = { Text(stringResource(R.string.groups_url_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
          Text(stringResource(R.string.qr_title))
        }
        FilledTonalButton(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
          Text(stringResource(R.string.create_group))
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onSubmit(url.trim()) }, enabled = url.isNotBlank()) {
        Text(stringResource(R.string.groups_add))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.groups_cancel)) }
    },
  )
}

@Preview(showBackground = true)
@Composable
private fun GroupsListScreenPreview() {
  MaterialTheme {
    GroupsListScreen(
      state = GroupsListUiState(),
      onRefresh = {},
      onAddGroupUrl = {},
      onCreateGroup = {},
      onSettings = {},
      onScanGroup = {},
      onOpenGroup = {},
      onStar = {},
      onArchive = {},
      onForget = {},
    )
  }
}
