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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.pdf.FileExportHelper
import com.example.pdf.SplitMode
import com.example.pdf.parsePageRange
import com.example.ui.PdfToolsUiState
import com.example.ui.components.BottomPrimaryActionBar
import com.example.ui.components.EmptyFilePickerCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ProcessingOverlay
import com.example.ui.components.SelectableOptionCard
import com.example.ui.components.SelectedPdfBanner
import com.example.ui.components.ToolTopBar
import com.example.ui.theme.SplitAccent
import com.example.ui.theme.SplitTintDark
import com.example.ui.theme.SplitTintLight

@Composable
fun SplitPdfScreen(
    uiState: PdfToolsUiState,
    onSelectFile: (android.net.Uri) -> Unit,
    onSplitModeChange: (SplitMode) -> Unit,
    onRangeInputChange: (String) -> Unit,
    onExecuteSplit: () -> Unit,
    onClearError: () -> Unit,
    onNewOperation: () -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isSystemInDarkTheme()
    val tint = if (isDark) SplitTintDark else SplitTintLight

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSelectFile(uri)
    }

    val selectedFile = uiState.splitFile
    val parsedPages = remember(uiState.splitRangeInput, selectedFile?.pageCount) {
        if (selectedFile != null) parsePageRange(uiState.splitRangeInput, selectedFile.pageCount)
        else null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                ToolTopBar(
                    title = stringResource(R.string.tool_split_title),
                    onBack = onBack
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (uiState.result == null && selectedFile != null) {
                    val canRun = when (uiState.splitMode) {
                        SplitMode.CUSTOM_RANGE -> !parsedPages.isNullOrEmpty()
                        SplitMode.ALL_PAGES -> true
                    }
                    BottomPrimaryActionBar(
                        label = stringResource(R.string.split_cta),
                        enabled = canRun && !uiState.isProcessing && !uiState.isLoadingFile,
                        accentColor = SplitAccent,
                        onClick = onExecuteSplit,
                        testTag = "split_execute_button"
                    )
                }
            }
        ) { innerPadding ->
            if (uiState.result != null) {
                ResultPanel(
                    result = uiState.result,
                    accentColor = SplitAccent,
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
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ErrorBanner(
                        message = uiState.errorMessage,
                        onDismiss = onClearError
                    )

                    if (selectedFile == null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        EmptyFilePickerCard(
                            icon = Icons.Rounded.ContentCut,
                            accentColor = SplitAccent,
                            accentTint = tint,
                            title = stringResource(R.string.tool_split_title),
                            subtitle = stringResource(R.string.tool_split_desc),
                            buttonLabel = stringResource(R.string.action_select_pdf),
                            onPickClick = { pickerLauncher.launch(arrayOf("application/pdf")) },
                            testTag = "split_pick_file_card"
                        )
                    } else {
                        SelectedPdfBanner(
                            file = selectedFile,
                            accentColor = SplitAccent,
                            accentTint = tint,
                            onChangeFile = { pickerLauncher.launch(arrayOf("application/pdf")) }
                        )

                        // Page preview strip
                        if (uiState.splitThumbnails.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "معاينة الصفحات (${FileExportHelper.formatPagesArabic(selectedFile.pageCount)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp)
                                ) {
                                    itemsIndexed(uiState.splitThumbnails) { idx, thumb ->
                                        val isIncluded = uiState.splitMode == SplitMode.ALL_PAGES ||
                                            (parsedPages?.contains(idx + 1) == true)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                width = if (isIncluded) 2.dp else 1.dp,
                                                color = if (isIncluded) SplitAccent else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .width(86.dp)
                                                    .padding(6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                AsyncImage(
                                                    model = thumb,
                                                    contentDescription = "صفحة ${idx + 1}",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(0.72f)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isIncluded) SplitAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Mode selection
                        Text(
                            text = "طريقة التقسيم",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SelectableOptionCard(
                            title = stringResource(R.string.split_mode_range),
                            subtitle = "استخرج صفحات محددة في ملف PDF واحد",
                            selected = uiState.splitMode == SplitMode.CUSTOM_RANGE,
                            accentColor = SplitAccent,
                            onClick = { onSplitModeChange(SplitMode.CUSTOM_RANGE) },
                            testTag = "split_mode_range_option"
                        )

                        if (uiState.splitMode == SplitMode.CUSTOM_RANGE) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = uiState.splitRangeInput,
                                        onValueChange = onRangeInputChange,
                                        label = { Text(stringResource(R.string.split_range_label)) },
                                        placeholder = { Text(stringResource(R.string.split_range_placeholder)) },
                                        singleLine = true,
                                        isError = uiState.splitRangeInput.isNotBlank() && parsedPages == null,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SplitAccent,
                                            focusedLabelColor = SplitAccent,
                                            cursorColor = SplitAccent
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("split_range_input")
                                    )
                                    val helperText = when {
                                        uiState.splitRangeInput.isBlank() -> stringResource(R.string.split_range_helper)
                                        parsedPages == null -> "أدخل أرقاماً صالحة بين 1 و ${selectedFile.pageCount} (مثال: 1-3, 5)"
                                        else -> "سيتم استخراج ${FileExportHelper.formatPagesArabic(parsedPages.size)}: ${parsedPages.joinToString("، ")}"
                                    }
                                    Text(
                                        text = helperText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (uiState.splitRangeInput.isNotBlank() && parsedPages == null) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }

                        SelectableOptionCard(
                            title = stringResource(R.string.split_mode_all),
                            subtitle = stringResource(R.string.split_all_hint),
                            selected = uiState.splitMode == SplitMode.ALL_PAGES,
                            accentColor = SplitAccent,
                            onClick = { onSplitModeChange(SplitMode.ALL_PAGES) },
                            testTag = "split_mode_all_option"
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }

        ProcessingOverlay(
            visible = uiState.isProcessing || uiState.isLoadingFile,
            progress = if (uiState.isProcessing) uiState.progress else 0f,
            title = if (uiState.isLoadingFile) "جارٍ فحص المستند…" else stringResource(R.string.processing_title)
        )
    }
}
