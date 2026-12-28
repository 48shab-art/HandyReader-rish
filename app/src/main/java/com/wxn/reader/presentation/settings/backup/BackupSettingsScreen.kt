package com.wxn.reader.presentation.settings.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.util.sync.BackupProgressState

private fun backupSegmentedShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

/**
 * Backup & Restore settings screen styled with M3 Expressive segmented tonal cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSettingsScreen(
    viewModel: BackupSettingsViewModel = hiltViewModel(),
) {
    val navController: NavHostController = LocalNavController.current
    val progress by viewModel.progressEmitter.state.collectAsStateWithLifecycle()
    val lastBackupTime by viewModel.lastBackupTimeFlow.collectAsState(initial = null as String?)
    val restoreInProgress by viewModel.restoreInProgressFlow.collectAsState(initial = false)
    val canTrigger = progress is BackupProgressState.Idle

    LaunchedEffect(Unit) {
        viewModel.cleanupResidue()
    }

    val pickDir = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let { viewModel.persistAndStartBackup(it) }
    }
    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let { viewModel.startRestore(it) }
    }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow
    val infoCardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainer
    val stackCount = if (lastBackupTime != null) 3 else 2

    ExpressiveSubPageScaffold(
        title = stringResource(R.string.backup_restore_title),
        onBack = { navController.navigateUp() },
        isScrolled = isScrolled,
    ) { topContentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topContentPadding + 8.dp,
                end = 16.dp,
                bottom = navBottom + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BackupActionRow(
                        title = stringResource(R.string.backup_action),
                        subtitle = stringResource(R.string.backup_action_desc),
                        icon = Icons.Outlined.Backup,
                        shape = backupSegmentedShape(0, stackCount),
                        cardColor = cardColor,
                        enabled = canTrigger,
                        showChevron = true,
                        onClick = { pickDir.launch(null) },
                    )
                    BackupActionRow(
                        title = stringResource(R.string.restore_action),
                        subtitle = stringResource(R.string.restore_action_desc),
                        icon = Icons.Outlined.Restore,
                        shape = backupSegmentedShape(1, stackCount),
                        cardColor = cardColor,
                        enabled = canTrigger,
                        showChevron = true,
                        onClick = { pickFile.launch(arrayOf("*/*")) },
                    )
                    lastBackupTime?.let { timestamp ->
                        BackupActionRow(
                            title = stringResource(R.string.last_backup),
                            subtitle = timestamp,
                            icon = Icons.Outlined.History,
                            shape = backupSegmentedShape(2, stackCount),
                            cardColor = cardColor,
                            enabled = true,
                            showChevron = false,
                            onClick = null,
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = infoCardColor,
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.backup_scope_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        if (progress !is BackupProgressState.Idle) {
            BackupRestoreProgressDialog(
                state = progress,
                onComplete = viewModel::onComplete,
                onHashPartialContinue = viewModel::onHashPartialContinue,
                onHashPartialCancel = viewModel::onHashPartialCancel,
                onRestoreConfirm = viewModel::onRestoreConfirm,
                onRestoreCancel = viewModel::onRestoreCancel,
                onCancelActive = viewModel::cancelPendingOperation,
            )
        }

        if (canTrigger && restoreInProgress) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.restore_incomplete_title)) },
                text = { Text(stringResource(R.string.restore_incomplete_msg)) },
                confirmButton = {
                    Button(onClick = viewModel::dismissRestoreIncomplete) {
                        Text(stringResource(R.string.done))
                    }
                },
            )
        }
    }
}

@Composable
private fun BackupActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    shape: RoundedCornerShape,
    cardColor: Color,
    enabled: Boolean,
    showChevron: Boolean,
    onClick: (() -> Unit)?,
) {
    Surface(
        shape = shape,
        color = cardColor,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.55f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(enabled = enabled, onClick = onClick)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shadowElevation = 0.dp,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
