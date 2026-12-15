package com.wxn.reader.presentation.settings.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.presentation.settings.DeleteDirectoryState
import com.wxn.reader.presentation.settings.SettingsViewModel

@Composable
fun DeleteDirectoryDialogHost(
    deleteState: DeleteDirectoryState,
    viewModel: SettingsViewModel,
) {
    if (deleteState is DeleteDirectoryState.Idle) return

    val directoryName = when (deleteState) {
        is DeleteDirectoryState.Confirming -> deleteState.directoryName
        is DeleteDirectoryState.Deleting -> deleteState.directoryName
        is DeleteDirectoryState.TtsBlocked -> deleteState.directoryName
        is DeleteDirectoryState.Completed -> deleteState.directoryName
        else -> ""
    }

    AlertDialog(
        onDismissRequest = {
            when (deleteState) {
                is DeleteDirectoryState.Confirming,
                is DeleteDirectoryState.Deleting -> {}
                else -> viewModel.resetDeleteDirectoryState()
            }
        },
        title = {
            Text(stringResource(R.string.remove_directory, directoryName))
        },
        text = {
            Crossfade(
                targetState = deleteState,
                animationSpec = tween(durationMillis = 200),
                label = "deleteDialogContent",
            ) { state ->
                when (state) {
                    is DeleteDirectoryState.Confirming -> {
                        Text(
                            stringResource(
                                R.string.remove_directory_description,
                                state.bookCount,
                            )
                        )
                    }

                    is DeleteDirectoryState.Deleting -> {
                        Column {
                            if (state.total > 0) {
                                LinearProgressIndicator(
                                    progress = { state.current.toFloat() / state.total.toFloat() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    stringResource(
                                        R.string.removing_directory_books,
                                        state.current,
                                        state.total,
                                    )
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    stringResource(
                                        R.string.removing_book_title,
                                        state.bookTitle,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                Text(stringResource(R.string.loading))
                            }
                        }
                    }

                    is DeleteDirectoryState.TtsBlocked -> {
                        Text(stringResource(R.string.directory_remove_tts_blocked))
                    }

                    is DeleteDirectoryState.Completed -> {
                        if (state.totalBooks > 0) {
                            if (state.failedBooks > 0) {
                                Text(
                                    stringResource(
                                        R.string.deletion_partial_failure,
                                        state.deletedBooks,
                                        state.failedBooks,
                                    )
                                )
                            } else {
                                Text(
                                    stringResource(
                                        R.string.directory_removed_success,
                                        state.deletedBooks,
                                    )
                                )
                            }
                        } else {
                            Text(stringResource(R.string.directory_removed_no_books))
                        }
                    }

                    else -> {}
                }
            }
        },
        confirmButton = {
            Crossfade(
                targetState = deleteState,
                animationSpec = tween(durationMillis = 200),
                label = "deleteDialogConfirm",
            ) { state ->
                when (state) {
                    is DeleteDirectoryState.Confirming -> {
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                            onClick = { viewModel.confirmDeleteDirectory() },
                        ) {
                            Text(stringResource(R.string.delete))
                        }
                    }

                    is DeleteDirectoryState.Deleting -> {
                        Spacer(Modifier.width(1.dp))
                    }

                    is DeleteDirectoryState.TtsBlocked,
                    is DeleteDirectoryState.Completed -> {
                        Button(onClick = { viewModel.resetDeleteDirectoryState() }) {
                            Text(stringResource(R.string.ok))
                        }
                    }

                    else -> {}
                }
            }
        },
        dismissButton = {
            Crossfade(
                targetState = deleteState,
                animationSpec = tween(durationMillis = 200),
                label = "deleteDialogDismiss",
            ) { state ->
                when (state) {
                    is DeleteDirectoryState.Confirming -> {
                        TextButton(onClick = { viewModel.resetDeleteDirectoryState() }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }

                    else -> {
                        Spacer(Modifier.width(1.dp))
                    }
                }
            }
        },
    )
}
