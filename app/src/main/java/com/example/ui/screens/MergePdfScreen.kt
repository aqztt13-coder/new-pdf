package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pdf.FileExportHelper
import com.example.pdf.SelectedPdfFile
import com.example.ui.PdfToolsUiState
import com.example.ui.components.BottomPrimaryActionBar
import com.example.ui.components.EmptyFilePickerCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ProcessingOverlay
import com.example.ui.components.ToolTopBar
import com.example.ui.theme.MergeAccent
import com.example.ui.theme.MergeTintDark
import com.example.ui.theme.MergeTintLight

@Composable
fun MergePdfScreen(
    uiState: PdfToolsUiState,
    onAddFiles: (List<android.net.Uri>) -> Unit,
    onMoveFile: (Int, Int) -> Unit,
    onRemoveFile: (String) -> Unit,
    onClearAll: () -> Unit,
    onExecuteMerge: () -> Unit,
    onClearError: () -> Unit,
    onNewOperation: () -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isSystemInDarkTheme()
    val tint = if (isDark) MergeTintDark else MergeTintLight

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onAddFiles(uris)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                ToolTopBar(
                    title = stringResource(R.string.tool_merge_title),
                    onBack = onBack
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (uiState.result == null && uiState.mergeFiles.isNotEmpty()) {
                    val totalPages = uiState.mergeFiles.sumOf { it.pageCount }
                    BottomPrimaryActionBar(
                        label = "${stringResource(R.string.merge_cta)} (${uiState.mergeFiles.size} ملفات · ${FileExportHelper.formatPagesArabic(totalPages)})",
                        enabled = uiState.mergeFiles.size >= 2 && !uiState.isProcessing && !uiState.isLoadingFile,
                        accentColor = MergeAccent,
                        onClick = onExecuteMerge,
                        testTag = "merge_execute_button",
                        secondaryLabel = stringResource(R.string.action_add_more_pdfs),
                        onSecondaryClick = { pickerLauncher.launch(arrayOf("application/pdf")) }
                    )
                }
            }
        ) { innerPadding ->
            if (uiState.result != null) {
                ResultPanel(
                    result = uiState.result,
                    accentColor = MergeAccent,
                    snackbarHostState = snackbarHostState,
                    onNewOperation = onNewOperation,
                    onBackHome = onBack,
                    modifier = Modifier.padding(innerPadding)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp)
                ) {
                    ErrorBanner(
                        message = uiState.errorMessage,
                        onDismiss = onClearError,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    if (uiState.mergeFiles.isEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        EmptyFilePickerCard(
                            icon = Icons.Rounded.MergeType,
                            accentColor = MergeAccent,
                            accentTint = tint,
                            title = stringResource(R.string.tool_merge_title),
                            subtitle = stringResource(R.string.merge_empty_hint),
                            buttonLabel = stringResource(R.string.action_select_pdfs),
                            onPickClick = { pickerLauncher.launch(arrayOf("application/pdf")) },
                            testTag = "merge_pick_files_card"
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "الملفات المختارة (${uiState.mergeFiles.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onClearAll,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(
                                    text = "مسح الكل",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (uiState.mergeFiles.size == 1) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = tint
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = MergeAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.merge_need_two),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MergeAccent
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(
                                items = uiState.mergeFiles,
                                key = { _, item -> item.id }
                            ) { index, file ->
                                MergeFileRow(
                                    index = index,
                                    totalCount = uiState.mergeFiles.size,
                                    file = file,
                                    tint = tint,
                                    onMoveUp = { onMoveFile(index, -1) },
                                    onMoveDown = { onMoveFile(index, 1) },
                                    onRemove = { onRemoveFile(file.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        ProcessingOverlay(
            visible = uiState.isProcessing || uiState.isLoadingFile,
            progress = if (uiState.isProcessing) uiState.progress else 0f,
            title = if (uiState.isLoadingFile) "جارٍ فحص ملفات PDF…" else stringResource(R.string.processing_title)
        )
    }
}

@Composable
private fun MergeFileRow(
    index: Int,
    totalCount: Int,
    file: SelectedPdfFile,
    tint: androidx.compose.ui.graphics.Color,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("merge_file_row_$index"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MergeAccent
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${FileExportHelper.formatPagesArabic(file.pageCount)} · ${FileExportHelper.formatFileSizeArabic(file.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onMoveUp,
                enabled = index > 0,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("merge_move_up_$index")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.action_move_up)
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = index < totalCount - 1,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("merge_move_down_$index")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.action_move_down)
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("merge_remove_$index")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_remove),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
