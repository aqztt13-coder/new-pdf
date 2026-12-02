package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.pdf.FileExportHelper
import com.example.pdf.ImagePageSize
import com.example.ui.PdfToolsUiState
import com.example.ui.components.BottomPrimaryActionBar
import com.example.ui.components.EmptyFilePickerCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ProcessingOverlay
import com.example.ui.components.ToolTopBar
import com.example.ui.theme.ImagesToPdfAccent
import com.example.ui.theme.ImagesToPdfTintDark
import com.example.ui.theme.ImagesToPdfTintLight

@Composable
fun ImagesToPdfScreen(
    uiState: PdfToolsUiState,
    onAddImages: (List<android.net.Uri>) -> Unit,
    onMoveImage: (Int, Int) -> Unit,
    onRemoveImage: (String) -> Unit,
    onPageSizeChange: (ImagePageSize) -> Unit,
    onMarginChange: (Boolean) -> Unit,
    onExecuteConvert: () -> Unit,
    onClearError: () -> Unit,
    onNewOperation: () -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isSystemInDarkTheme()
    val tint = if (isDark) ImagesToPdfTintDark else ImagesToPdfTintLight

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) onAddImages(uris)
    }

    fun launchPhotoPicker() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                ToolTopBar(
                    title = stringResource(R.string.tool_images_to_pdf_title),
                    onBack = onBack
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (uiState.result == null && uiState.selectedImages.isNotEmpty()) {
                    BottomPrimaryActionBar(
                        label = "${stringResource(R.string.img2pdf_cta)} (${uiState.selectedImages.size} صور)",
                        enabled = !uiState.isProcessing && !uiState.isLoadingFile,
                        accentColor = ImagesToPdfAccent,
                        onClick = onExecuteConvert,
                        testTag = "img2pdf_execute_button",
                        secondaryLabel = stringResource(R.string.action_add_more_images),
                        onSecondaryClick = { launchPhotoPicker() }
                    )
                }
            }
        ) { innerPadding ->
            if (uiState.result != null) {
                ResultPanel(
                    result = uiState.result,
                    accentColor = ImagesToPdfAccent,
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

                    if (uiState.selectedImages.isEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        EmptyFilePickerCard(
                            icon = Icons.Rounded.Image,
                            accentColor = ImagesToPdfAccent,
                            accentTint = tint,
                            title = stringResource(R.string.tool_images_to_pdf_title),
                            subtitle = stringResource(R.string.img2pdf_empty_hint),
                            buttonLabel = stringResource(R.string.action_select_images),
                            onPickClick = { launchPhotoPicker() },
                            testTag = "img2pdf_pick_card"
                        )
                    } else {
                        // Settings bar
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = uiState.imagePageSize == ImagePageSize.A4,
                                        onClick = { onPageSizeChange(ImagePageSize.A4) },
                                        label = { Text(stringResource(R.string.img2pdf_fit_a4)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ImagesToPdfAccent,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    )
                                    FilterChip(
                                        selected = uiState.imagePageSize == ImagePageSize.ORIGINAL,
                                        onClick = { onPageSizeChange(ImagePageSize.ORIGINAL) },
                                        label = { Text(stringResource(R.string.img2pdf_fit_original)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ImagesToPdfAccent,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.img2pdf_margin_toggle),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Switch(
                                        checked = uiState.imageAddMargin,
                                        onCheckedChange = onMarginChange,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = ImagesToPdfAccent
                                        )
                                    )
                                }
                            }
                        }

                        // Thumbnail list with reordering
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(
                                items = uiState.selectedImages,
                                key = { _, item -> item.id }
                            ) { index, item ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = item.uri,
                                            contentDescription = item.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "صورة ${index + 1}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = buildString {
                                                    append(item.displayName)
                                                    if (item.sizeBytes > 0L) {
                                                        append(" · ")
                                                        append(FileExportHelper.formatFileSizeArabic(item.sizeBytes))
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveImage(index, -1) },
                                            enabled = index > 0,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                                contentDescription = stringResource(R.string.action_move_up)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveImage(index, 1) },
                                            enabled = index < uiState.selectedImages.lastIndex,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = stringResource(R.string.action_move_down)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveImage(item.id) },
                                            modifier = Modifier.size(48.dp)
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
                        }
                    }
                }
            }
        }

        ProcessingOverlay(
            visible = uiState.isProcessing || uiState.isLoadingFile,
            progress = if (uiState.isProcessing) uiState.progress else 0f
        )
    }
}
