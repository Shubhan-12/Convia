package com.shubhan.convia.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shubhan.convia.R
import com.shubhan.convia.core.ThumbnailManager
import com.shubhan.convia.model.FileMetadata
import com.shubhan.convia.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    files        : List<FileMetadata>,
    serverRunning: Boolean,
    shareUrl     : String?,
    onPickFiles  : () -> Unit,
    onRemoveFile : (String) -> Unit,
    onClearAll   : () -> Unit,
) {
    val context = LocalContext.current
    val thumbManager = remember { ThumbnailManager.get(context) }
    var confirmClear by remember { mutableStateOf(false) }
    val canRemove = !serverRunning

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        StatusBarProtection()

        // CONVIA Editorial Header
        ConviaTopBar(
            title = stringResource(R.string.files_header_title),
            subtitle = if (files.isNotEmpty()) {
                if (files.size == 1) stringResource(R.string.files_count_singular)
                else stringResource(R.string.files_count_plural, files.size)
            } else "Ready to add files",
            actions = {
                FilledTonalButton(
                    onClick = onPickFiles,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_add_files), fontFamily = FontFamily.SansSerif, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        )

        // Sub-header status
        if (files.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (serverRunning) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.badge_live),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.server_running_hint),
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.weight(1f))

                if (!serverRunning) {
                    TextButton(
                        onClick = { confirmClear = true },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_clear_all),
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        // Main Content Area
        if (files.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.FolderOpen,
                title = stringResource(R.string.empty_title),
                description = stringResource(R.string.empty_description),
                actionText = stringResource(R.string.action_select_files),
                onAction = onPickFiles
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(count = 2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(files, key = { it.id }) { file ->
                    if (canRemove) {
                        val dismissState = rememberSwipeToDismissBoxState()
                        LaunchedEffect(dismissState.currentValue) {
                            if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart || dismissState.currentValue == SwipeToDismissBoxValue.StartToEnd) {
                                onRemoveFile(file.id)
                            }
                        }
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        ) {
                            FileThumbCard(
                                file = file,
                                thumbManager = thumbManager,
                                canRemove = canRemove,
                                shareUrl = shareUrl,
                                onRemove = { onRemoveFile(file.id) }
                            )
                        }
                    } else {
                        FileThumbCard(
                            file = file,
                            thumbManager = thumbManager,
                            canRemove = canRemove,
                            shareUrl = shareUrl,
                            onRemove = { onRemoveFile(file.id) }
                        )
                    }
                }
            }
        }

        if (confirmClear) {
            ConfirmationDialog(
                title = stringResource(R.string.dialog_clear_title),
                message = stringResource(R.string.dialog_clear_message),
                confirmText = stringResource(R.string.action_clear_all_confirm),
                onConfirm = {
                    confirmClear = false
                    onClearAll()
                },
                onDismiss = { confirmClear = false }
            )
        }
    }
}
