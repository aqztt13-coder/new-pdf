package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pdf.CompressionLevel
import com.example.pdf.ImageOutputFormat
import com.example.pdf.ImagePageSize
import com.example.pdf.ImageRenderQuality
import com.example.pdf.PageOrganizeItem
import com.example.pdf.PdfOperationResult
import com.example.pdf.PdfProcessingException
import com.example.pdf.PdfProcessor
import com.example.pdf.SelectedImageItem
import com.example.pdf.SelectedPdfFile
import com.example.pdf.SplitMode
import com.example.pdf.parsePageRange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PdfToolsUiState(
    val isLoadingFile: Boolean = false,
    val isProcessing: Boolean = false,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val result: PdfOperationResult? = null,

    // Merge PDF state
    val mergeFiles: List<SelectedPdfFile> = emptyList(),

    // Split PDF state
    val splitFile: SelectedPdfFile? = null,
    val splitThumbnails: List<File> = emptyList(),
    val splitMode: SplitMode = SplitMode.CUSTOM_RANGE,
    val splitRangeInput: String = "",

    // Images to PDF state
    val selectedImages: List<SelectedImageItem> = emptyList(),
    val imagePageSize: ImagePageSize = ImagePageSize.A4,
    val imageAddMargin: Boolean = true,

    // PDF to Images state
    val pdfToImagesFile: SelectedPdfFile? = null,
    val imageOutputFormat: ImageOutputFormat = ImageOutputFormat.PNG,
    val imageRenderQuality: ImageRenderQuality = ImageRenderQuality.HIGH,

    // Compress PDF state
    val compressFile: SelectedPdfFile? = null,
    val compressionLevel: CompressionLevel = CompressionLevel.MEDIUM,

    // Organize / Rotate / Delete state
    val organizeFile: SelectedPdfFile? = null,
    val organizePages: List<PageOrganizeItem> = emptyList(),
    val isLoadingThumbnails: Boolean = false
)

class PdfToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val processor = PdfProcessor(application.applicationContext)

    private val _uiState = MutableStateFlow(PdfToolsUiState())
    val uiState: StateFlow<PdfToolsUiState> = _uiState.asStateFlow()

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearResult() {
        _uiState.update { it.copy(result = null, errorMessage = null, progress = 0f) }
    }

    fun resetCurrentToolState() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                result = null,
                progress = 0f,
                isProcessing = false
            )
        }
    }

    // --- 1. Merge PDF ---

    fun addMergePdfs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFile = true, errorMessage = null) }
            val loaded = mutableListOf<SelectedPdfFile>()
            var firstError: String? = null
            for (uri in uris) {
                try {
                    loaded.add(processor.inspectPdf(uri))
                } catch (e: PdfProcessingException) {
                    if (firstError == null) firstError = e.userMessage
                } catch (_: Throwable) {
                    if (firstError == null) firstError = "تعذّر فتح أحد الملفات المختارة."
                }
            }
            _uiState.update { state ->
                state.copy(
                    isLoadingFile = false,
                    mergeFiles = state.mergeFiles + loaded,
                    errorMessage = firstError
                )
            }
        }
    }

    fun moveMergeFile(index: Int, delta: Int) {
        _uiState.update { state ->
            val target = index + delta
            if (index !in state.mergeFiles.indices || target !in state.mergeFiles.indices) {
                return@update state
            }
            val list = state.mergeFiles.toMutableList()
            val item = list.removeAt(index)
            list.add(target, item)
            state.copy(mergeFiles = list)
        }
    }

    fun removeMergeFile(id: String) {
        _uiState.update { state ->
            state.copy(mergeFiles = state.mergeFiles.filterNot { it.id == id })
        }
    }

    fun clearMergeFiles() {
        _uiState.update { it.copy(mergeFiles = emptyList(), errorMessage = null, result = null) }
    }

    fun executeMerge() {
        val files = _uiState.value.mergeFiles
        if (files.size < 2) {
            _uiState.update { it.copy(errorMessage = "يرجى اختيار ملفين PDF على الأقل لإتمام الدمج.") }
            return
        }
        runProcessing { onProgress ->
            processor.mergePdfs(files, onProgress)
        }
    }

    // --- 2. Split PDF ---

    fun selectSplitPdf(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingFile = true,
                    errorMessage = null,
                    result = null,
                    splitThumbnails = emptyList()
                )
            }
            try {
                val inspected = processor.inspectPdf(uri)
                val defaultRange = if (inspected.pageCount > 1) "1-${inspected.pageCount}" else "1"
                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        splitFile = inspected,
                        splitRangeInput = defaultRange,
                        isLoadingThumbnails = true
                    )
                }
                val thumbs = runCatching { processor.renderPageThumbnails(uri, maxWidthPx = 220) }
                    .getOrDefault(emptyList())
                _uiState.update {
                    it.copy(splitThumbnails = thumbs, isLoadingThumbnails = false)
                }
            } catch (e: PdfProcessingException) {
                _uiState.update { it.copy(isLoadingFile = false, errorMessage = e.userMessage) }
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        errorMessage = "تعذّر قراءة ملف PDF. تأكد من سلامة الملف."
                    )
                }
            }
        }
    }

    fun setSplitMode(mode: SplitMode) {
        _uiState.update { it.copy(splitMode = mode, errorMessage = null) }
    }

    fun updateSplitRangeInput(value: String) {
        _uiState.update { it.copy(splitRangeInput = value, errorMessage = null) }
    }

    fun executeSplit() {
        val file = _uiState.value.splitFile ?: return
        val mode = _uiState.value.splitMode
        when (mode) {
            SplitMode.CUSTOM_RANGE -> {
                val pages = parsePageRange(_uiState.value.splitRangeInput, file.pageCount)
                if (pages == null) {
                    _uiState.update {
                        it.copy(
                            errorMessage = "نطاق الصفحات غير صحيح. أدخل أرقاماً بين 1 و ${file.pageCount} مثل: 1-3, 5"
                        )
                    }
                    return
                }
                runProcessing { onProgress ->
                    processor.splitPdfByRange(file, pages, onProgress)
                }
            }
            SplitMode.ALL_PAGES -> {
                runProcessing { onProgress ->
                    processor.splitPdfAllPages(file, onProgress)
                }
            }
        }
    }

    // --- 3. Images to PDF ---

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFile = true, errorMessage = null) }
            val loaded = uris.mapNotNull { uri ->
                runCatching { processor.inspectImage(uri) }.getOrNull()
            }
            _uiState.update { state ->
                state.copy(
                    isLoadingFile = false,
                    selectedImages = state.selectedImages + loaded,
                    errorMessage = if (loaded.isEmpty()) "تعذّر تحميل الصور المحددة." else null
                )
            }
        }
    }

    fun moveImage(index: Int, delta: Int) {
        _uiState.update { state ->
            val target = index + delta
            if (index !in state.selectedImages.indices || target !in state.selectedImages.indices) {
                return@update state
            }
            val list = state.selectedImages.toMutableList()
            val item = list.removeAt(index)
            list.add(target, item)
            state.copy(selectedImages = list)
        }
    }

    fun removeImage(id: String) {
        _uiState.update { state ->
            state.copy(selectedImages = state.selectedImages.filterNot { it.id == id })
        }
    }

    fun setImagePageSize(size: ImagePageSize) {
        _uiState.update { it.copy(imagePageSize = size) }
    }

    fun setImageAddMargin(enabled: Boolean) {
        _uiState.update { it.copy(imageAddMargin = enabled) }
    }

    fun executeImagesToPdf() {
        val images = _uiState.value.selectedImages
        if (images.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "يرجى اختيار صورة واحدة على الأقل.") }
            return
        }
        val size = _uiState.value.imagePageSize
        val margin = _uiState.value.imageAddMargin
        runProcessing { onProgress ->
            processor.imagesToPdf(images, size, margin, onProgress)
        }
    }

    // --- 4. PDF to Images ---

    fun selectPdfToImagesFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFile = true, errorMessage = null, result = null) }
            try {
                val inspected = processor.inspectPdf(uri)
                _uiState.update { it.copy(isLoadingFile = false, pdfToImagesFile = inspected) }
            } catch (e: PdfProcessingException) {
                _uiState.update { it.copy(isLoadingFile = false, errorMessage = e.userMessage) }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingFile = false, errorMessage = "تعذّر قراءة ملف PDF المحدد.") }
            }
        }
    }

    fun setImageOutputFormat(format: ImageOutputFormat) {
        _uiState.update { it.copy(imageOutputFormat = format) }
    }

    fun setImageRenderQuality(quality: ImageRenderQuality) {
        _uiState.update { it.copy(imageRenderQuality = quality) }
    }

    fun executePdfToImages() {
        val file = _uiState.value.pdfToImagesFile ?: return
        val format = _uiState.value.imageOutputFormat
        val quality = _uiState.value.imageRenderQuality
        runProcessing { onProgress ->
            processor.pdfToImages(file, format, quality, onProgress)
        }
    }

    // --- 5. Compress PDF ---

    fun selectCompressPdf(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFile = true, errorMessage = null, result = null) }
            try {
                val inspected = processor.inspectPdf(uri)
                _uiState.update { it.copy(isLoadingFile = false, compressFile = inspected) }
            } catch (e: PdfProcessingException) {
                _uiState.update { it.copy(isLoadingFile = false, errorMessage = e.userMessage) }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingFile = false, errorMessage = "تعذّر قراءة ملف PDF المحدد.") }
            }
        }
    }

    fun setCompressionLevel(level: CompressionLevel) {
        _uiState.update { it.copy(compressionLevel = level) }
    }

    fun executeCompress() {
        val file = _uiState.value.compressFile ?: return
        val level = _uiState.value.compressionLevel
        runProcessing { onProgress ->
            processor.compressPdf(file, level, onProgress)
        }
    }

    // --- 6. Organize / Rotate / Delete Pages ---

    fun selectOrganizePdf(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingFile = true,
                    errorMessage = null,
                    result = null,
                    organizePages = emptyList()
                )
            }
            try {
                val inspected = processor.inspectPdf(uri)
                val initialPages = List(inspected.pageCount) { idx ->
                    PageOrganizeItem(pageIndex = idx, pageNumber = idx + 1)
                }
                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        organizeFile = inspected,
                        organizePages = initialPages,
                        isLoadingThumbnails = true
                    )
                }
                val thumbs = processor.renderPageThumbnails(uri, maxWidthPx = 320)
                _uiState.update { state ->
                    state.copy(
                        isLoadingThumbnails = false,
                        organizePages = state.organizePages.mapIndexed { idx, item ->
                            item.copy(thumbnailFile = thumbs.getOrNull(idx))
                        }
                    )
                }
            } catch (e: PdfProcessingException) {
                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        isLoadingThumbnails = false,
                        errorMessage = e.userMessage
                    )
                }
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        isLoadingFile = false,
                        isLoadingThumbnails = false,
                        errorMessage = "تعذّر تحميل صفحات المستند."
                    )
                }
            }
        }
    }

    fun rotateOrganizePage(pageIndex: Int) {
        _uiState.update { state ->
            state.copy(
                organizePages = state.organizePages.map { page ->
                    if (page.pageIndex == pageIndex) {
                        page.copy(rotationDegrees = (page.rotationDegrees + 90) % 360)
                    } else page
                },
                errorMessage = null
            )
        }
    }

    fun toggleDeleteOrganizePage(pageIndex: Int) {
        _uiState.update { state ->
            state.copy(
                organizePages = state.organizePages.map { page ->
                    if (page.pageIndex == pageIndex) {
                        page.copy(isDeleted = !page.isDeleted)
                    } else page
                },
                errorMessage = null
            )
        }
    }

    fun executeOrganize() {
        val file = _uiState.value.organizeFile ?: return
        val pages = _uiState.value.organizePages
        if (pages.none { !it.isDeleted }) {
            _uiState.update {
                it.copy(errorMessage = "يجب الإبقاء على صفحة واحدة على الأقل قبل حفظ المستند.")
            }
            return
        }
        runProcessing { onProgress ->
            processor.organizePdf(file, pages, onProgress)
        }
    }

    private fun runProcessing(block: suspend ((Float) -> Unit) -> PdfOperationResult) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isProcessing = true, progress = 0.05f, errorMessage = null, result = null)
            }
            try {
                val operationResult = block { pct ->
                    _uiState.update { it.copy(progress = pct.coerceIn(0.05f, 1f)) }
                }
                _uiState.update {
                    it.copy(isProcessing = false, progress = 1f, result = operationResult)
                }
            } catch (e: PdfProcessingException) {
                _uiState.update {
                    it.copy(isProcessing = false, progress = 0f, errorMessage = e.userMessage)
                }
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        progress = 0f,
                        errorMessage = "حدث خطأ غير متوقع أثناء المعالجة. يرجى المحاولة مرة أخرى."
                    )
                }
            }
        }
    }
}
