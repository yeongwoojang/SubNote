package dev.ywjang.subnote.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ywjang.subnote.R
import dev.ywjang.subnote.ui.format.formatDate
import dev.ywjang.subnote.ui.format.formatWon
import dev.ywjang.subnote.ui.format.labelRes

@Composable
fun SubscriptionListRoute(
    viewModel: SubscriptionListViewModel,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val showPermissionPrompt by viewModel.showPermissionPrompt.collectAsStateWithLifecycle()

    // 화면에 돌아올 때마다 오늘 날짜 기준으로 다시 계산한다(자정이나 달이 바뀐 경우).
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    SubscriptionListScreen(
        state = state,
        onAdd = onAdd,
        onOpen = onOpen,
        onDelete = viewModel::requestDelete,
        onOpenSettings = onOpenSettings,
    )

    if (showPermissionPrompt) {
        NotificationPermissionPrompt(onDone = viewModel::onPermissionPromptDone)
    }

    state.pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            text = { Text(stringResource(R.string.delete_dialog_message, item.name)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(stringResource(R.string.delete_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) {
                    Text(stringResource(R.string.delete_dialog_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionListScreen(
    state: SubscriptionListUiState,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val showList = !state.isLoading && state.items.isNotEmpty()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
        floatingActionButton = {
            if (showList) {
                FloatingActionButton(onClick = onAdd) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.list_add))
                }
            }
        },
    ) { innerPadding ->
        when {
            state.isLoading -> Box(Modifier.padding(innerPadding))
            state.items.isEmpty() -> EmptyState(onAdd = onAdd, modifier = Modifier.padding(innerPadding))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    // FAB에 마지막 항목이 가리지 않도록 여유를 둔다.
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                ),
            ) {
                item { DueTotalCard(state.dueTotalThisMonthWon) }
                items(state.items, key = { it.id }) { item ->
                    SubscriptionRow(item = item, onOpen = onOpen, onDelete = onDelete)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.list_empty_message),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAdd) { Text(stringResource(R.string.list_add)) }
    }
}

@Composable
private fun DueTotalCard(totalWon: Long) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.list_due_total_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = formatWon(totalWon),
                style = MaterialTheme.typography.headlineMedium,
            )
        }
    }
}

@Composable
private fun SubscriptionRow(
    item: SubscriptionListItem,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onOpen(item.id) },
        headlineContent = { Text(item.name) },
        supportingContent = {
            Text(
                stringResource(
                    R.string.list_item_detail,
                    stringResource(item.cycle.labelRes),
                    formatDate(item.nextBillingDate),
                ),
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatWon(item.amountWon), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { onDelete(item.id) }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.list_delete, item.name),
                    )
                }
            }
        },
    )
}
