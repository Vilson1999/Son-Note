package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.NoteBackupManager
import com.example.data.export.ExportFormat
import com.example.data.export.NoteExporter
import com.example.data.local.NoteWithItems
import kotlinx.coroutines.launch

enum class ShareSaveDialogMode {
    SHARE,
    SAVE
}

@Composable
fun ExportNoteDialog(
    notes: List<NoteWithItems>,
    noteExporter: NoteExporter,
    isDark: Boolean,
    mode: ShareSaveDialogMode = ShareSaveDialogMode.SHARE,
    backupFolderUri: String? = null,
    backupFolderName: String = "",
    onDismiss: () -> Unit,
    onCompleted: () -> Unit = onDismiss
) {
    if (notes.isEmpty()) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedFormat by remember { mutableStateOf(ExportFormat.PDF) }
    var hasManualHeadingChoice by remember { mutableStateOf(false) }
    var includeHeading by remember { mutableStateOf(true) }
    var isProcessing by remember { mutableStateOf(false) }

    val singleNote = notes.first()
    val storageLabel = NoteBackupManager.formatStorageLocationPath(
        treeUriString = backupFolderUri,
        displayName = backupFolderName
    )

    val fallbackSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isProcessing = true
                val result = noteExporter.exportToUri(
                    uri = uri,
                    noteWithItems = singleNote,
                    format = selectedFormat,
                    isDark = isDark,
                    includeHeading = includeHeading
                )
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
                isDark = isDark,
                includeHeading = includeHeading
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
                backupFolderName = backupFolderName,
                includeHeading = includeHeading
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
                            .clickable(enabled = !isProcessing) {
                                selectedFormat = format
                                if (!hasManualHeadingChoice) {
                                    includeHeading = format != ExportFormat.TEXT
                                }
                            }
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

                if (mode == ShareSaveDialogMode.SAVE) {
                    Text(
                        text = "Storage folder: $storageLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (includeHeading) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (includeHeading) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .toggleable(
                            value = includeHeading,
                            enabled = !isProcessing,
                            role = Role.Checkbox,
                            onValueChange = { checked ->
                                hasManualHeadingChoice = true
                                includeHeading = checked
                            }
                        )
                        .testTag("include_heading_checkbox_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeHeading,
                            onCheckedChange = null,
                            enabled = !isProcessing,
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.secondary,
                                checkmarkColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier.testTag("include_heading_checkbox")
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Include Heading",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                val isShareMode = mode == ShareSaveDialogMode.SHARE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isProcessing,
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_cancel_button")
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }

                    Button(
                        enabled = !isProcessing,
                        onClick = if (isShareMode) performShare else performSave,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(if (isShareMode) "export_share_button" else "export_save_file_button")
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                        } else {
                            Icon(
                                imageVector = if (isShareMode) Icons.Outlined.Share else Icons.Outlined.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isShareMode) "Share" else "Save", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )
}
