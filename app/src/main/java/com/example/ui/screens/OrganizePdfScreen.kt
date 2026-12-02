package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.pdf.PageOrganizeItem
import com.example.ui.PdfToolsUiState
import com.example.ui.components.BottomPrimaryActionBar
import com.example.ui.components.EmptyFilePickerCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ProcessingOverlay
import com.example.ui.components.SelectedPdfBanner
import com.example.ui.components.ToolTopBar
import com.example.ui.theme.OrganizeAccent
import com.example.ui.theme.OrganizeTintDark
import com.example.ui.theme.OrganizeTintLight

@Composable
fun OrganizePdfScreen(
    uiState: PdfToolsUiState,
    onSelectFile: (android.net.Uri) -> Unit,
    onRotatePage: (Int) -> Unit,
    onToggleDeletePage: (Int) -> Unit,
    onExecuteSave: () -> Unit,
    onClearError: () -> Unit,
    onNewOperation: () -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isSystemInDarkTheme()
    val tint = if (isDark) OrganizeTintDark else OrganizeTintLight

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSelectFile(uri)
    }

    val selectedFile = uiState.organizeFile
    val keptCount = uiState.organizePages.count { !it.isDeleted }
    val deletedCount = uiState.organizePages.count { it.isDeleted }
    val rotatedCount = uiState.organizePages.count { !it.isDeleted && it.rotationDegrees != 0 }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                ToolTopBar(
                    title = stringResource(R.string.tool_organize_title),
                    onBack = onBack
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (uiState.result == null && selectedFile != null) {
                    BottomPrimaryActionBar(
                        label = "${stringResource(R.string.organize_cta)} ($keptCount صفحات)",
                        enabled = keptCount > 0 && !uiState.isProcessing && !uiState.isLoadingFile,
                        accentColor = OrganizeAccent,
                        onClick = onExecuteSave,
                        testTag = "organize_execute_button"
                    )
                }
            }
        ) { innerPadding ->
            if (uiState.result != null) {
                ResultPanel(
                    result = uiState.result,
                    accentColor = OrganizeAccent,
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
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    if (selectedFile == null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        EmptyFilePickerCard(
                            icon = Icons.Rounded.AutoFixHigh,
                            accentColor = OrganizeAccent,
                            accentTint = tint,
                            title = stringResource(R.string.tool_organize_title),
                            subtitle = stringResource(R.string.organize_hint),
                            buttonLabel = stringResource(R.string.action_select_pdf),
                            onPickClick = { pickerLauncher.launch(arrayOf("application/pdf")) },
                            testTag = "organize_pick_card"
                        )
                    } else {
                        SelectedPdfBanner(
                            file = selectedFile,
                            accentColor = OrganizeAccent,
                            accentTint = tint,
                            onChangeFile = { pickerLauncher.launch(arrayOf("application/pdf")) }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Summary strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "الصفحات المتبقية: $keptCount",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val stats = buildList {
                                if (rotatedCount > 0) add("مُدارة: $rotatedCount")
                                if (deletedCount > 0) add("محذوفة: $deletedCount")
                            }
                            if (stats.isNotEmpty()) {
                                Text(
                                    text = stats.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OrganizeAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(bottom = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(
                                items = uiState.organizePages,
                                key = { it.pageIndex }
                            ) { pageItem ->
                                OrganizePageCard(
                                    item = pageItem,
                                    isLoadingThumb = uiState.isLoadingThumbnails && pageItem.thumbnailFile == null,
                                    onRotate = { onRotatePage(pageItem.pageIndex) },
                                    onToggleDelete = { onToggleDeletePage(pageItem.pageIndex) }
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
            title = if (uiState.isLoadingFile) "جارٍ تحميل صفحات المستند…" else "جارٍ حفظ التعديلات…"
        )
    }
}

@Composable
private fun OrganizePageCard(
    item: PageOrganizeItem,
    isLoadingThumb: Boolean,
    onRotate: () -> Unit,
    onToggleDelete: () -> Unit
) {
    val animatedRotation by animateFloatAsState(
        targetValue = item.rotationDegrees.toFloat(),
        label = "page_rotation_${item.pageIndex}"
    )

    val borderColor = when {
        item.isDeleted -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        item.rotationDegrees != 0 -> OrganizeAccent
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.testTag("organize_page_card_${item.pageIndex}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (item.rotationDegrees != 0 || item.isDeleted) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.76f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (item.thumbnailFile != null) {
                    AsyncImage(
                        model = item.thumbnailFile,
                        contentDescription = "صفحة ${item.pageNumber}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .alpha(if (item.isDeleted) 0.25f else 1f)
                            .graphicsLayer {
                                rotationZ = animatedRotation
                            }
                    )
                } else if (isLoadingThumb) {
                    CircularProgressIndicator(
                        color = OrganizeAccent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Text(
                        text = "${item.pageNumber}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Page number pill
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = if (item.isDeleted) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
                    }
                ) {
                    Text(
                        text = if (item.isDeleted) "محذوفة" else "صفحة ${item.pageNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Rotation badge
                if (!item.isDeleted && item.rotationDegrees != 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = OrganizeAccent
                    ) {
                        Text(
                            text = "${item.rotationDegrees}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRotate,
                    enabled = !item.isDeleted,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("organize_rotate_${item.pageIndex}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RotateRight,
                        contentDescription = stringResource(R.string.action_rotate),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "90°",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                IconButton(
                    onClick = onToggleDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("organize_delete_${item.pageIndex}")
                ) {
                    Icon(
                        imageVector = if (item.isDeleted) Icons.Rounded.RestoreFromTrash else Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(
                            if (item.isDeleted) R.string.action_restore_page else R.string.action_delete_page
                        ),
                        tint = if (item.isDeleted) OrganizeAccent else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
