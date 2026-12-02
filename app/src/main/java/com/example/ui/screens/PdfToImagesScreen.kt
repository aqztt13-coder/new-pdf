package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pdf.ImageOutputFormat
import com.example.pdf.ImageRenderQuality
import com.example.ui.PdfToolsUiState
import com.example.ui.components.BottomPrimaryActionBar
import com.example.ui.components.EmptyFilePickerCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ProcessingOverlay
import com.example.ui.components.SelectableOptionCard
import com.example.ui.components.SelectedPdfBanner
import com.example.ui.components.ToolTopBar
import com.example.ui.theme.PdfToImagesAccent
import com.example.ui.theme.PdfToImagesTintDark
import com.example.ui.theme.PdfToImagesTintLight

@Composable
fun PdfToImagesScreen(
    uiState: PdfToolsUiState,
    onSelectFile: (android.net.Uri) -> Unit,
    onFormatChange: (ImageOutputFormat) -> Unit,
    onQualityChange: (ImageRenderQuality) -> Unit,
    onExecuteConvert: () -> Unit,
    onClearError: () -> Unit,
    onNewOperation: () -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isSystemInDarkTheme()
    val tint = if (isDark) PdfToImagesTintDark else PdfToImagesTintLight

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSelectFile(uri)
    }

    val selectedFile = uiState.pdfToImagesFile

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                ToolTopBar(
                    title = stringResource(R.string.tool_pdf_to_images_title),
                    onBack = onBack
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (uiState.result == null && selectedFile != null) {
                    BottomPrimaryActionBar(
                        label = stringResource(R.string.pdf2img_cta),
                        enabled = !uiState.isProcessing && !uiState.isLoadingFile,
                        accentColor = PdfToImagesAccent,
                        onClick = onExecuteConvert,
                        testTag = "pdf2img_execute_button"
                    )
                }
            }
        ) { innerPadding ->
            if (uiState.result != null) {
                ResultPanel(
                    result = uiState.result,
                    accentColor = PdfToImagesAccent,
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
                            icon = Icons.Rounded.PhotoLibrary,
                            accentColor = PdfToImagesAccent,
                            accentTint = tint,
                            title = stringResource(R.string.tool_pdf_to_images_title),
                            subtitle = stringResource(R.string.tool_pdf_to_images_desc),
                            buttonLabel = stringResource(R.string.action_select_pdf),
                            onPickClick = { pickerLauncher.launch(arrayOf("application/pdf")) },
                            testTag = "pdf2img_pick_card"
                        )
                    } else {
                        SelectedPdfBanner(
                            file = selectedFile,
                            accentColor = PdfToImagesAccent,
                            accentTint = tint,
                            onChangeFile = { pickerLauncher.launch(arrayOf("application/pdf")) }
                        )

                        Text(
                            text = stringResource(R.string.pdf2img_format_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SelectableOptionCard(
                            title = stringResource(R.string.pdf2img_format_png),
                            subtitle = "وضوح فائق للنصوص والرسوم البيانية دون فقدان جودة",
                            selected = uiState.imageOutputFormat == ImageOutputFormat.PNG,
                            accentColor = PdfToImagesAccent,
                            onClick = { onFormatChange(ImageOutputFormat.PNG) },
                            testTag = "pdf2img_format_png"
                        )

                        SelectableOptionCard(
                            title = stringResource(R.string.pdf2img_format_jpg),
                            subtitle = "حجم ملف أصغر ومناسب للمشاركة السريعة عبر التطبيقات",
                            selected = uiState.imageOutputFormat == ImageOutputFormat.JPG,
                            accentColor = PdfToImagesAccent,
                            onClick = { onFormatChange(ImageOutputFormat.JPG) },
                            testTag = "pdf2img_format_jpg"
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = stringResource(R.string.pdf2img_quality_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SelectableOptionCard(
                            title = stringResource(R.string.pdf2img_quality_high),
                            subtitle = "دقة عالية مناسبة للقراءة والتكبير والطباعة",
                            selected = uiState.imageRenderQuality == ImageRenderQuality.HIGH,
                            accentColor = PdfToImagesAccent,
                            onClick = { onQualityChange(ImageRenderQuality.HIGH) },
                            testTag = "pdf2img_quality_high"
                        )

                        SelectableOptionCard(
                            title = stringResource(R.string.pdf2img_quality_standard),
                            subtitle = "تحويل أسرع ومساحة تخزين أقل للمستندات الطويلة",
                            selected = uiState.imageRenderQuality == ImageRenderQuality.STANDARD,
                            accentColor = PdfToImagesAccent,
                            onClick = { onQualityChange(ImageRenderQuality.STANDARD) },
                            testTag = "pdf2img_quality_standard"
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }

        ProcessingOverlay(
            visible = uiState.isProcessing || uiState.isLoadingFile,
            progress = if (uiState.isProcessing) uiState.progress else 0f,
            title = if (uiState.isLoadingFile) "جارٍ فحص المستند…" else "جارٍ تحويل الصفحات إلى صور…"
        )
    }
}
