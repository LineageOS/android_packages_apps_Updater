/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.updater.R
import org.lineageos.updater.deviceinfo.DeviceInfoBanner
import org.lineageos.updater.updates.action.AlertDialogState
import org.lineageos.updater.updates.action.UpdateAction
import org.lineageos.updater.updates.state.ProgressState
import org.lineageos.updater.updates.state.UpdateItemState
import org.lineageos.updater.updatescheck.UpdatesCheckModel
import org.lineageos.updater.updatescheck.UpdatesCheckState
import org.lineageos.updater.updatescheck.UpdatesCheckUiState
import org.lineageos.updater.updatescheck.formatLastCheckedText

private const val KEY_CHECK = "check"
private const val KEY_LOCAL_UPDATE = "local_update"
private const val KEY_PREFERENCES = "preferences"

/**
 * The updates screen on TVs: the current build on the start side, and on the end side a list
 * of focusable rows. Opening an update shows its details and actions in place of the list, and
 * confirmations replace both, as TV Settings does; Back returns to the previous step.
 */
@Composable
fun TvUpdatesScreen(
    title: String,
    checkModel: UpdatesCheckModel,
    checkUiState: UpdatesCheckUiState,
    items: List<UpdateItemState>,
    dialog: AlertDialogState?,
    onDismissDialog: () -> Unit,
    onAction: (UpdateAction, String) -> Unit,
    onRefreshClick: () -> Unit,
    onLocalUpdateClick: () -> Unit,
    onPreferencesClick: () -> Unit,
) {
    // The update whose details are shown, if any
    var openUpdateId by rememberSaveable { mutableStateOf<String?>(null) }
    // The row to focus when the list is shown again
    var listFocusKey by rememberSaveable { mutableStateOf<String?>(null) }

    // Null too once the update is gone, for instance deleted
    val openUpdate = items.firstOrNull { it.downloadId == openUpdateId }

    BackHandler(enabled = dialog != null, onBack = onDismissDialog)
    BackHandler(enabled = dialog == null && openUpdate != null) { openUpdateId = null }

    TvTwoPaneScaffold(
        title = title,
        start = { DeviceInfoBanner() },
    ) {
        when {
            dialog != null -> TvConfirmation(dialog = dialog, onDismiss = onDismissDialog)

            openUpdate != null -> TvUpdateDetails(
                state = openUpdate,
                onAction = { action -> onAction(action, openUpdate.downloadId) },
            )

            else -> TvUpdatesList(
                checkModel = checkModel,
                checkUiState = checkUiState,
                items = items,
                focusKey = listFocusKey,
                onUpdateClick = { downloadId ->
                    listFocusKey = downloadId
                    openUpdateId = downloadId
                },
                onRefreshClick = {
                    listFocusKey = KEY_CHECK
                    onRefreshClick()
                },
                onLocalUpdateClick = {
                    listFocusKey = KEY_LOCAL_UPDATE
                    onLocalUpdateClick()
                },
                onPreferencesClick = {
                    listFocusKey = KEY_PREFERENCES
                    onPreferencesClick()
                },
            )
        }
    }
}

@Composable
private fun TvUpdatesList(
    checkModel: UpdatesCheckModel,
    checkUiState: UpdatesCheckUiState,
    items: List<UpdateItemState>,
    focusKey: String?,
    onUpdateClick: (String) -> Unit,
    onRefreshClick: () -> Unit,
    onLocalUpdateClick: () -> Unit,
    onPreferencesClick: () -> Unit,
) {
    val context = LocalContext.current
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    fun requester(key: String) = focusRequesters.getOrPut(key) { FocusRequester() }

    val checking = checkUiState.displayedState == UpdatesCheckState.Checking
    val checkSummary = when (checkUiState.displayedState) {
        UpdatesCheckState.Checking -> stringResource(R.string.checking_for_updates)
        UpdatesCheckState.NoInternet -> stringResource(R.string.check_your_internet_connection)
        UpdatesCheckState.Error -> stringResource(R.string.updates_check_failed)
        UpdatesCheckState.Idle -> remember(checkModel.lastCheckedTimestamp) {
            formatLastCheckedText(context, checkModel.lastCheckedTimestamp)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TvListItem(
            title = stringResource(R.string.check_for_updates),
            summary = checkSummary,
            enabled = checkModel.canCheckForUpdates,
            onClick = { if (!checking) onRefreshClick() },
            modifier = Modifier.focusRequester(requester(KEY_CHECK)),
            trailing = if (checking) {
                {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = LocalContentColor.current,
                        strokeWidth = 3.dp,
                    )
                }
            } else {
                null
            },
        )

        if (items.isEmpty() && !checkUiState.isStatusVisible) {
            TvMessage(
                title = stringResource(R.string.updates_zero_state_title),
                description = stringResource(R.string.updates_zero_state_description),
            )
        }

        items.forEach { item ->
            TvUpdateRow(
                state = item,
                onClick = { onUpdateClick(item.downloadId) },
                modifier = Modifier.focusRequester(requester(item.downloadId)),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        TvListItem(
            title = stringResource(R.string.local_update_import),
            summary = stringResource(R.string.local_update_import_summary),
            onClick = onLocalUpdateClick,
            modifier = Modifier.focusRequester(requester(KEY_LOCAL_UPDATE)),
        )
        TvListItem(
            title = stringResource(R.string.menu_preferences),
            summary = stringResource(R.string.preferences_summary),
            onClick = onPreferencesClick,
            modifier = Modifier.focusRequester(requester(KEY_PREFERENCES)),
        )
    }

    // Focus the row we came back to, else the newest update, else the update check
    val initialKey = focusKey?.takeIf { key ->
        key == KEY_CHECK || key == KEY_LOCAL_UPDATE || key == KEY_PREFERENCES ||
                items.any { it.downloadId == key }
    } ?: items.firstOrNull()?.downloadId ?: KEY_CHECK
    LaunchedEffect(Unit) {
        focusRequesters[initialKey]?.requestFocus()
    }
}

@Composable
private fun TvUpdateRow(
    state: UpdateItemState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvListItem(
        title = state.buildDate,
        summary = updateSummary(state),
        onClick = onClick,
        modifier = modifier,
        icon = {
            Icon(
                imageVector = if (state.isLocal) {
                    Icons.Outlined.Archive
                } else {
                    Icons.Outlined.CloudDownload
                },
                contentDescription = null,
            )
        },
        below = state.progress?.let { progress ->
            {
                Spacer(modifier = Modifier.height(10.dp))
                TvProgressBar(progress)
            }
        },
    )
}

@Composable
private fun TvUpdateDetails(
    state: UpdateItemState,
    onAction: (UpdateAction) -> Unit,
) {
    val context = LocalContext.current
    val primaryFocus = remember { FocusRequester() }
    val actions = listOfNotNull(state.actions.primary, state.actions.secondary) +
            state.actions.overflow

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = state.buildDate,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = updateSummary(state),
                style = TvSummaryStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            when (val progress = state.progress) {
                is ProgressState.Determinate -> {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${progress.percent.toInt()}%",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = listOf(progress.downloadedSize, progress.eta)
                                .filter { it.isNotEmpty() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TvProgressBar(progress)
                }

                ProgressState.Indeterminate -> TvProgressBar(progress)

                null -> {
                    TvDetail(stringResource(R.string.list_update_size, state.fileSize))
                    if (state.androidUpdateInfo.isNotEmpty()) {
                        TvDetail(state.androidUpdateInfo)
                    }
                    if (state.securityUpdate.isNotEmpty()) {
                        TvDetail(stringResource(R.string.list_security_update, state.securityUpdate))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TvDetail(
                        if (state.installNote == R.string.list_major_upgrade_recovery_install) {
                            stringResource(
                                state.installNote,
                                stringResource(R.string.brand_name),
                            )
                        } else {
                            stringResource(state.installNote)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            actions.forEachIndexed { index, action ->
                TvListItem(
                    title = action.type.title(context),
                    enabled = action.enabled,
                    onClick = { onAction(action) },
                    modifier = if (index == 0) {
                        Modifier.focusRequester(primaryFocus)
                    } else {
                        Modifier
                    },
                )
            }
        }
    }

    LaunchedEffect(state.downloadId) {
        primaryFocus.requestFocus()
    }
}

/** A confirmation step, shown in place of a dialog. */
@Composable
private fun TvConfirmation(
    dialog: AlertDialogState,
    onDismiss: () -> Unit,
) {
    val confirmFocus = remember { FocusRequester() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = dialog.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = dialog.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TvListItem(
                title = stringResource(android.R.string.ok),
                onClick = {
                    onDismiss()
                    dialog.onConfirm()
                },
                modifier = Modifier.focusRequester(confirmFocus),
            )
            if (dialog.showDismiss) {
                TvListItem(
                    title = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                )
            }
        }
    }

    LaunchedEffect(dialog) {
        confirmFocus.requestFocus()
    }
}

@Composable
private fun TvDetail(text: String) {
    Text(
        text = text,
        style = TvSummaryStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TvProgressBar(progress: ProgressState) {
    when (progress) {
        is ProgressState.Determinate -> LinearProgressIndicator(
            progress = { progress.percent / 100f },
            modifier = Modifier.fillMaxWidth(),
        )

        ProgressState.Indeterminate -> LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun updateSummary(state: UpdateItemState) = buildString {
    append(state.buildVersion)
    if (state.status.isNotEmpty()) {
        append(" • ")
        append(state.status)
    }
}
