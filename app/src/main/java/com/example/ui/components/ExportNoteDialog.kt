package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.NoteBackupManager
import com.example.data.export.ExportFormat
import com.example.data.export.NoteExporter
import com.example.data.local.NoteWithItems
import kotlinx.coroutines.launch

enum class ShareSaveDialogMode {
    SHARE,
    SAVE,
    BOTH
}

@Composable
fun ExportNoteDialog(
    notes: List<NoteWithItems>,
    noteExporter: NoteExporter,
    isDark: Boolean,
    mode: ShareSaveDialogMode = ShareSaveDialogMode.BOTH,
    backupFolderUri: String? = null,
    backupFolderName: String = "",
    onDismiss: () -> Unit,
    onCompleted: () -> Unit = onDismiss
) {
    if (notes.isEmpty()) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedFormat by remember { mutableStateOf(ExportFormat.PDF) }
    var isProcessing by remember { mutableStateOf(false) }

    val singleNote = notes.first()
    val storageLabel = backupFolderName.ifBlank { NoteBackupManager.DOWNLOADS_DISPLAY_PATH }

    val fallbackSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isProcessing = true
                val result = noteExporter.exportToUri(uri, singleNote, selectedFormat, isDark)
                isProcessing = false
                result.onSuccess {
                    Toast.makeText(context, "Saved as ${selectedFormat.label}", Toast.LENGTH_SHORT).show()
                    onCompleted()
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: "Unable to save note",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val performShare: () -> Unit = {
        coroutineScope.launch {
            isProcessing = true
            val shareResult = noteExporter.createBatchShareIntent(
                notes = notes,
                format = selectedFormat,
                isDark = isDark
            )
            isProcessing = false
            shareResult.onSuccess { intent ->
                context.startActivity(intent)
                onCompleted()
            }.onFailure { error ->
                Toast.makeText(
                    context,
                    error.localizedMessage ?: "Unable to share",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val performSave: () -> Unit = {
        coroutineScope.launch {
            isProcessing = true
            val saveResult = noteExporter.saveNoteToSelectedLocation(
                noteWithItems = singleNote,
                format = selectedFormat,
                isDark = isDark,
                backupFolderUri = backupFolderUri,
                backupFolderName = backupFolderName
            )
            isProcessing = false
            saveResult.onSuccess { savedLocation ->
                Toast.makeText(
                    context,
                    "Saved ${selectedFormat.label} to $savedLocation",
                    Toast.LENGTH_SHORT
                ).show()
                onCompleted()
            }.onFailure {
                val suggested = NoteExporter.buildSuggestedFileName(singleNote, selectedFormat)
                fallbackSaveLauncher.launch(suggested)
            }
        }
    }

    val dialogTitle = when (mode) {
        ShareSaveDialogMode.SHARE -> {
            if (notes.size > 1) "Share ${notes.size} Notes" else "Share Note"
        }
        ShareSaveDialogMode.SAVE -> "Save Note"
        ShareSaveDialogMode.BOTH -> "Share or Save Note"
    }

    val dialogSubtitle = if (notes.size > 1) {
        "${notes.size} selected notes"
    } else {
        singleNote.note.title.ifBlank { "Untitled" }
    }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = dialogSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExportFormat.entries.forEach { format ->
                    val isSelected = selectedFormat == format
                    val icon = when (format) {
                        ExportFormat.PDF -> Icons.Outlined.PictureAsPdf
                        ExportFormat.IMAGE -> Icons.Outlined.Image
                        ExportFormat.TEXT -> Icons.Outlined.Description
                    }
                    val optionLabel = when (mode) {
                        ShareSaveDialogMode.SHARE -> "Share as ${format.label}"
                        ShareSaveDialogMode.SAVE -> "Save as ${format.label}"
                        ShareSaveDialogMode.BOTH -> "Share or save as ${format.label}"
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isProcessing) { selectedFormat = format }
                            .testTag("export_format_${format.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = optionLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = format.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (mode != ShareSaveDialogMode.SHARE) {
                    Text(
                        text = "Storage folder: $storageLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                val isCompactRow = mode == ShareSaveDialogMode.BOTH
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactRow) 8.dp else 10.dp)
                ) {
                    CancelPillButton(
                        enabled = !isProcessing,
                        compact = isCompactRow,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )

                    if (mode == ShareSaveDialogMode.SHARE || mode == ShareSaveDialogMode.BOTH) {
                        ExportActionPillButton(
                            label = "Share",
                            icon = Icons.Outlined.Share,
                            isPrimary = mode == ShareSaveDialogMode.SHARE,
                            isProcessing = isProcessing && mode == ShareSaveDialogMode.SHARE,
                            enabled = !isProcessing,
                            compact = isCompactRow,
                            onClick = performShare,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_share_button")
                        )
                    }

                    if (mode == ShareSaveDialogMode.SAVE || mode == ShareSaveDialogMode.BOTH) {
                        ExportActionPillButton(
                            label = "Save",
                            icon = Icons.Outlined.Save,
                            isPrimary = true,
                            isProcessing = isProcessing,
                            enabled = !isProcessing,
                            compact = isCompactRow,
                            onClick = performSave,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_save_file_button")
                        )
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun CancelPillButton(
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        enabled = enabled,
        onClick = onClick,
        shape = CircleShape,
        contentPadding = if (compact) PaddingValues(horizontal = 8.dp) else ButtonDefaults.ContentPadding,
        modifier = modifier
            .height(48.dp)
            .testTag("export_cancel_button")
    ) {
        Text("Cancel", maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ExportActionPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPrimary: Boolean,
    isProcessing: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        val iconSize = if (compact) 16.dp else 18.dp
        if (isProcessing) {
            CircularProgressIndicator(
                modifier = Modifier.size(iconSize),
                strokeWidth = 2.dp,
                color = if (isPrimary) {
                    MaterialTheme.colorScheme.onSecondary
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(iconSize)
            )
            Spacer(modifier = Modifier.width(if (compact) 4.dp else 8.dp))
            Text(label, maxLines = 1, softWrap = false)
        }
    }

    val horizontalPadding = if (compact) PaddingValues(horizontal = 8.dp) else ButtonDefaults.ContentPadding
    if (isPrimary) {
        Button(
            enabled = enabled,
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ),
            shape = CircleShape,
            contentPadding = horizontalPadding,
            modifier = modifier.height(48.dp),
            content = content
        )
    } else {
        OutlinedButton(
            enabled = enabled,
            onClick = onClick,
            shape = CircleShape,
            contentPadding = horizontalPadding,
            modifier = modifier.height(48.dp),
            content = content
        )
    }
}
