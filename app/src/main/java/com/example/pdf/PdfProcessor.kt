package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

class PdfProcessor(private val context: Context) {

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensurePdfBoxInitialized() {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    private fun outputsDir(): File {
        val dir = File(context.cacheDir, "pdf_outputs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun tempDir(): File {
        val dir = File(context.cacheDir, "pdf_temp")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun sanitizeFileName(raw: String, fallback: String): String {
        val cleaned = raw
            .substringBeforeLast('.')
            .replace(Regex("[^\\p{L}\\p{N}_\\- ]"), "_")
            .trim()
            .take(40)
        return cleaned.ifEmpty { fallback }
    }

    private fun queryMeta(uri: Uri, fallbackName: String): Pair<String, Long> {
        var name = fallbackName
        var size = -1L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    name = cursor.getString(nameIndex)
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        }
        return name to size
    }

    private fun copyUriToTempFile(uri: Uri, prefix: String = "src_", suffix: String = ".pdf"): File {
        val tempFile = File.createTempFile(prefix, suffix, tempDir())
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw PdfProcessingException("تعذّر قراءة الملف المحدد. يرجى اختياره مرة أخرى.")
        return tempFile
    }

    private fun mapPdfError(e: Throwable): PdfProcessingException {
        if (e is PdfProcessingException) return e
        if (e is InvalidPasswordException || e is SecurityException) {
            return PdfProcessingException(
                "هذا الملف محمي بكلمة مرور ولا يمكن فتحه أو معالجته.",
                e
            )
        }
        val msg = e.message?.lowercase(Locale.ROOT).orEmpty()
        if (msg.contains("password") || msg.contains("encrypted")) {
            return PdfProcessingException(
                "هذا الملف محمي بكلمة مرور ولا يمكن فتحه أو معالجته.",
                e
            )
        }
        if (e is OutOfMemoryError) {
            return PdfProcessingException(
                "حجم الملف كبير جداً على ذاكرة الجهاز الحالية. جرّب ملفاً أصغر أو صفحات أقل.",
                e
            )
        }
        return PdfProcessingException(
            "الملف تالف أو ليس بصيغة PDF صالحة. يرجى التحقق من الملف والمحاولة مرة أخرى.",
            e
        )
    }

    suspend fun inspectPdf(uri: Uri): SelectedPdfFile = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        val (displayName, queriedSize) = queryMeta(uri, "document.pdf")
        val tempFile = copyUriToTempFile(uri)
        try {
            val actualSize = if (queriedSize > 0) queriedSize else tempFile.length()
            if (actualSize <= 0L) {
                throw PdfProcessingException("الملف المختار فارغ ولا يحتوي على بيانات.")
            }
            val pageCount = PDDocument.load(tempFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                if (doc.isEncrypted) {
                    throw PdfProcessingException("هذا الملف محمي بكلمة مرور ولا يمكن فتحه أو معالجته.")
                }
                val count = doc.numberOfPages
                if (count <= 0) {
                    throw PdfProcessingException("لا يحتوي هذا الملف على أي صفحات صالحة.")
                }
                count
            }
            SelectedPdfFile(
                uri = uri,
                displayName = displayName,
                sizeBytes = actualSize,
                pageCount = pageCount
            )
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            tempFile.delete()
        }
    }

    suspend fun inspectImage(uri: Uri): SelectedImageItem = withContext(Dispatchers.IO) {
        val (displayName, queriedSize) = queryMeta(uri, "image.jpg")
        val resolvedSize = if (queriedSize > 0) {
            queriedSize
        } else {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }
        SelectedImageItem(
            uri = uri,
            displayName = displayName,
            sizeBytes = resolvedSize.coerceAtLeast(0L)
        )
    }

    suspend fun renderPageThumbnails(
        uri: Uri,
        maxWidthPx: Int = 340
    ): List<File> = withContext(Dispatchers.IO) {
        val tempPdf = copyUriToTempFile(uri, prefix = "thumb_src_")
        val thumbDir = File(context.cacheDir, "pdf_thumbs/${System.currentTimeMillis()}").apply { mkdirs() }
        val result = mutableListOf<File>()
        try {
            ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = min(maxWidthPx.toFloat() / page.width.coerceAtLeast(1), 1.5f)
                            val width = (page.width * scale).roundToInt().coerceAtLeast(60)
                            val height = (page.height * scale).roundToInt().coerceAtLeast(60)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val outFile = File(thumbDir, "page_${i + 1}.jpg")
                                FileOutputStream(outFile).use { fos ->
                                    bitmap.compress(Bitmap.CompressFormat.JPEG, 78, fos)
                                }
                                result.add(outFile)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }
            result
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            tempPdf.delete()
        }
    }

    // 1. دمج PDF (Merge PDF)
    suspend fun mergePdfs(
        files: List<SelectedPdfFile>,
        onProgress: (Float) -> Unit
    ): PdfOperationResult.SinglePdf = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        if (files.size < 2) {
            throw PdfProcessingException("يرجى اختيار ملفين PDF على الأقل لإتمام عملية الدمج.")
        }
        val tempFiles = mutableListOf<File>()
        try {
            val outName = "merged_${timestamp()}.pdf"
            val outFile = File(outputsDir(), outName)
            val merger = PDFMergerUtility()
            merger.destinationFileName = outFile.absolutePath

            files.forEachIndexed { index, pdf ->
                val temp = copyUriToTempFile(pdf.uri, prefix = "merge_${index}_")
                tempFiles.add(temp)
                // Validate not password protected before merging
                PDDocument.load(temp, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    if (doc.isEncrypted) {
                        throw PdfProcessingException("الملف «${pdf.displayName}» محمي بكلمة مرور ولا يمكن دمجه.")
                    }
                }
                merger.addSource(temp)
                onProgress((index + 1).toFloat() / (files.size + 1).toFloat())
            }

            merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
            val totalPages = PDDocument.load(outFile, MemoryUsageSetting.setupTempFileOnly()).use { it.numberOfPages }
            onProgress(1f)

            PdfOperationResult.SinglePdf(
                output = ProcessedFileOutput(
                    file = outFile,
                    displayName = outName,
                    mimeType = "application/pdf",
                    sizeBytes = outFile.length(),
                    pageCount = totalPages
                )
            )
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            tempFiles.forEach { it.delete() }
        }
    }

    // 2A. تقسيم PDF بنطاق محدد (Split PDF - Custom Range)
    suspend fun splitPdfByRange(
        file: SelectedPdfFile,
        pageNumbers1Based: List<Int>,
        onProgress: (Float) -> Unit
    ): PdfOperationResult.SinglePdf = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        val tempSrc = copyUriToTempFile(file.uri, prefix = "split_src_")
        var sourceDoc: PDDocument? = null
        var targetDoc: PDDocument? = null
        try {
            sourceDoc = PDDocument.load(tempSrc, MemoryUsageSetting.setupTempFileOnly())
            if (sourceDoc.isEncrypted) {
                throw PdfProcessingException("هذا الملف محمي بكلمة مرور ولا يمكن تقسيمه.")
            }
            targetDoc = PDDocument()
            pageNumbers1Based.forEachIndexed { idx, pageNum ->
                val zeroBased = pageNum - 1
                if (zeroBased !in 0 until sourceDoc.numberOfPages) {
                    throw PdfProcessingException("رقم الصفحة $pageNum خارج نطاق صفحات المستند.")
                }
                val page = sourceDoc.getPage(zeroBased)
                targetDoc.importPage(page)
                onProgress((idx + 1).toFloat() / (pageNumbers1Based.size + 1).toFloat())
            }

            val base = sanitizeFileName(file.displayName, "document")
            val outName = "${base}_split_${timestamp()}.pdf"
            val outFile = File(outputsDir(), outName)
            targetDoc.save(outFile)
            onProgress(1f)

            PdfOperationResult.SinglePdf(
                output = ProcessedFileOutput(
                    file = outFile,
                    displayName = outName,
                    mimeType = "application/pdf",
                    sizeBytes = outFile.length(),
                    pageCount = pageNumbers1Based.size
                )
            )
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            runCatching { targetDoc?.close() }
            runCatching { sourceDoc?.close() }
            tempSrc.delete()
        }
    }

    // 2B. تقسيم PDF واستخراج جميع الصفحات (Split PDF - All Pages)
    suspend fun splitPdfAllPages(
        file: SelectedPdfFile,
        onProgress: (Float) -> Unit
    ): PdfOperationResult.MultipleFiles = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        val tempSrc = copyUriToTempFile(file.uri, prefix = "split_all_")
        val base = sanitizeFileName(file.displayName, "document")
        val batchDir = File(outputsDir(), "split_${timestamp()}").apply { mkdirs() }
        var sourceDoc: PDDocument? = null
        try {
            sourceDoc = PDDocument.load(tempSrc, MemoryUsageSetting.setupTempFileOnly())
            if (sourceDoc.isEncrypted) {
                throw PdfProcessingException("هذا الملف محمي بكلمة مرور ولا يمكن تقسيمه.")
            }
            val total = sourceDoc.numberOfPages
            val outputs = mutableListOf<ProcessedFileOutput>()

            for (i in 0 until total) {
                val singleDoc = PDDocument()
                try {
                    singleDoc.importPage(sourceDoc.getPage(i))
                    val outName = "${base}_page_${i + 1}.pdf"
                    val outFile = File(batchDir, outName)
                    singleDoc.save(outFile)
                    outputs.add(
                        ProcessedFileOutput(
                            file = outFile,
                            displayName = outName,
                            mimeType = "application/pdf",
                            sizeBytes = outFile.length(),
                            pageCount = 1
                        )
                    )
                } finally {
                    singleDoc.close()
                }
                onProgress((i + 1).toFloat() / (total + 1).toFloat())
            }

            val zipName = "${base}_pages_${timestamp()}.zip"
            val zipFile = createZipArchive(outputs, File(outputsDir(), zipName))
            onProgress(1f)

            PdfOperationResult.MultipleFiles(
                files = outputs,
                zipBundle = ProcessedFileOutput(
                    file = zipFile,
                    displayName = zipName,
                    mimeType = "application/zip",
                    sizeBytes = zipFile.length(),
                    pageCount = outputs.size
                ),
                isImages = false
            )
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            runCatching { sourceDoc?.close() }
            tempSrc.delete()
        }
    }

    // 3. صور إلى PDF (Images to PDF)
    suspend fun imagesToPdf(
        images: List<SelectedImageItem>,
        pageSize: ImagePageSize,
        addMargin: Boolean,
        onProgress: (Float) -> Unit
    ): PdfOperationResult.SinglePdf = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        if (images.isEmpty()) {
            throw PdfProcessingException("يرجى اختيار صورة واحدة على الأقل.")
        }
        val doc = PDDocument()
        try {
            images.forEachIndexed { index, item ->
                val bitmap = decodeOrientedBitmap(item.uri, maxEdgePx = 2200)
                    ?: throw PdfProcessingException("تعذّر قراءة الصورة «${item.displayName}».")
                try {
                    val jpegBytes = ByteArrayOutputStream().use { baos ->
                        // Flatten alpha onto pure white for clean PDF output
                        val rgbBitmap = if (bitmap.hasAlpha()) {
                            Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also { bg ->
                                Canvas(bg).apply {
                                    drawColor(Color.WHITE)
                                    drawBitmap(bitmap, 0f, 0f, null)
                                }
                            }
                        } else {
                            bitmap
                        }
                        try {
                            rgbBitmap.compress(Bitmap.CompressFormat.JPEG, 88, baos)
                        } finally {
                            if (rgbBitmap !== bitmap) rgbBitmap.recycle()
                        }
                        baos.toByteArray()
                    }
                    val pdImage = JPEGFactory.createFromByteArray(doc, jpegBytes)

                    val (pageRect, drawX, drawY, drawW, drawH) = computeImagePlacement(
                        imgWidth = bitmap.width.toFloat(),
                        imgHeight = bitmap.height.toFloat(),
                        pageSize = pageSize,
                        addMargin = addMargin
                    )

                    val page = PDPage(pageRect)
                    doc.addPage(page)
                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(pdImage, drawX, drawY, drawW, drawH)
                    }
                } finally {
                    bitmap.recycle()
                }
                onProgress((index + 1).toFloat() / (images.size + 1).toFloat())
            }

            val outName = "images_pdf_${timestamp()}.pdf"
            val outFile = File(outputsDir(), outName)
            doc.save(outFile)
            onProgress(1f)

            PdfOperationResult.SinglePdf(
                output = ProcessedFileOutput(
                    file = outFile,
                    displayName = outName,
                    mimeType = "application/pdf",
                    sizeBytes = outFile.length(),
                    pageCount = images.size
                )
            )
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            runCatching { doc.close() }
        }
    }

    // 4. PDF إلى صور (PDF to Images)
    suspend fun pdfToImages(
        file: SelectedPdfFile,
        format: ImageOutputFormat,
        quality: ImageRenderQuality,
        onProgress: (Float) -> Unit
    ): PdfOperationResult.MultipleFiles = withContext(Dispatchers.IO) {
        val tempPdf = copyUriToTempFile(file.uri, prefix = "pdf2img_")
        val base = sanitizeFileName(file.displayName, "pdf")
        val batchDir = File(outputsDir(), "images_${timestamp()}").apply { mkdirs() }
        val outputs = mutableListOf<ProcessedFileOutput>()

        val targetDpiScale = when (quality) {
            ImageRenderQuality.STANDARD -> 2.0f // ~144 DPI
            ImageRenderQuality.HIGH -> 3.0f     // ~216 DPI
        }
        val maxEdgePx = when (quality) {
            ImageRenderQuality.STANDARD -> 1800
            ImageRenderQuality.HIGH -> 2600
        }

        try {
            ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    if (total <= 0) {
                        throw PdfProcessingException("لا يحتوي المستند على صفحات قابلة للتحويل.")
                    }
                    for (i in 0 until total) {
                        renderer.openPage(i).use { page ->
                            val rawW = page.width * targetDpiScale
                            val rawH = page.height * targetDpiScale
                            val capRatio = min(1f, maxEdgePx.toFloat() / maxOf(rawW, rawH).coerceAtLeast(1f))
                            val width = (rawW * capRatio).roundToInt().coerceAtLeast(100)
                            val height = (rawH * capRatio).roundToInt().coerceAtLeast(100)

                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                val outName = "${base}_page_${i + 1}.${format.extension}"
                                val outFile = File(batchDir, outName)
                                FileOutputStream(outFile).use { fos ->
                                    if (format == ImageOutputFormat.PNG) {
                                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                                    } else {
                                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                                    }
                                }
                                outputs.add(
                                    ProcessedFileOutput(
                                        file = outFile,
                                        displayName = outName,
                                        mimeType = format.mimeType,
                                        sizeBytes = outFile.length(),
                                        pageCount = i + 1
                                    )
                                )
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        onProgress((i + 1).toFloat() / (total + 1).toFloat())
                    }
                }
            }

            val zipName = "${base}_images_${timestamp()}.zip"
            val zipFile = createZipArchive(outputs, File(outputsDir(), zipName))
            onProgress(1f)

            PdfOperationResult.MultipleFiles(
                files = outputs,
                zipBundle = ProcessedFileOutput(
                    file = zipFile,
                    displayName = zipName,
                    mimeType = "application/zip",
                    sizeBytes = zipFile.length(),
                    pageCount = outputs.size
                ),
                isImages = true
            )
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            tempPdf.delete()
        }
    }

    // 5. ضغط وتقليل الحجم (Compress PDF)
    suspend fun compressPdf(
        file: SelectedPdfFile,
        level: CompressionLevel,
        onProgress: (Float) -> Unit
    ): PdfOperationResult.SinglePdf = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        val tempSrc = copyUriToTempFile(file.uri, prefix = "compress_src_")
        val originalSize = file.sizeBytes.takeIf { it > 0L } ?: tempSrc.length()
        val base = sanitizeFileName(file.displayName, "document")
        val outName = "${base}_compressed_${timestamp()}.pdf"
        val reencodedFile = File(outputsDir(), "reenc_$outName")
        val losslessFile = File(outputsDir(), "lossless_$outName")
        val finalFile = File(outputsDir(), outName)

        // Calibrated DPI scale and JPEG quality for genuine size reduction
        val renderScale = when (level) {
            CompressionLevel.MEDIUM -> 1.35f // ~97 DPI
            CompressionLevel.HIGH -> 1.85f   // ~133 DPI
        }
        val maxEdgePx = when (level) {
            CompressionLevel.MEDIUM -> 1150
            CompressionLevel.HIGH -> 1650
        }
        val jpegQuality = when (level) {
            CompressionLevel.MEDIUM -> 52
            CompressionLevel.HIGH -> 74
        }

        try {
            // Pass 1: Re-encode rendered pages as compressed DCTDecode JPEG streams
            var pageCount = 0
            PDDocument().use { outDoc ->
                ParcelFileDescriptor.open(tempSrc, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount
                        for (i in 0 until pageCount) {
                            renderer.openPage(i).use { page ->
                                val ptsW = page.width.toFloat().coerceAtLeast(72f)
                                val ptsH = page.height.toFloat().coerceAtLeast(72f)
                                val rawW = ptsW * renderScale
                                val rawH = ptsH * renderScale
                                val cap = min(1f, maxEdgePx.toFloat() / maxOf(rawW, rawH).coerceAtLeast(1f))
                                val bmpW = (rawW * cap).roundToInt().coerceAtLeast(120)
                                val bmpH = (rawH * cap).roundToInt().coerceAtLeast(120)

                                val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                try {
                                    bitmap.eraseColor(Color.WHITE)
                                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val jpgBytes = ByteArrayOutputStream().use { baos ->
                                        bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
                                        baos.toByteArray()
                                    }
                                    val pdImage = JPEGFactory.createFromByteArray(outDoc, jpgBytes)
                                    val pdPage = PDPage(PDRectangle(ptsW, ptsH))
                                    outDoc.addPage(pdPage)
                                    PDPageContentStream(outDoc, pdPage).use { cs ->
                                        cs.drawImage(pdImage, 0f, 0f, ptsW, ptsH)
                                    }
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                            onProgress((i + 1).toFloat() / (pageCount + 2).toFloat())
                        }
                    }
                }
                outDoc.save(reencodedFile)
            }

            // Pass 2: Lossless structural re-save (strips incremental updates & unused objects)
            PDDocument.load(tempSrc, MemoryUsageSetting.setupTempFileOnly()).use { srcDoc ->
                if (srcDoc.isEncrypted) {
                    throw PdfProcessingException("هذا الملف محمي بكلمة مرور ولا يمكن ضغطه.")
                }
                srcDoc.setAllSecurityToBeRemoved(true)
                srcDoc.save(losslessFile)
            }
            onProgress(0.95f)

            // Pick the genuinely smallest valid PDF
            val reencodedSize = reencodedFile.length()
            val losslessSize = losslessFile.length()

            val chosenSource: File
            var infoNote: String? = null
            when {
                reencodedSize < originalSize && reencodedSize <= losslessSize -> {
                    chosenSource = reencodedFile
                }
                losslessSize < originalSize -> {
                    chosenSource = losslessFile
                }
                reencodedSize <= losslessSize -> {
                    chosenSource = reencodedFile
                    infoNote = "الملف محسّن مسبقاً إلى أدنى حجم ممكن تقريباً."
                }
                else -> {
                    chosenSource = losslessFile
                    infoNote = "الملف محسّن مسبقاً إلى أدنى حجم ممكن تقريباً."
                }
            }

            chosenSource.copyTo(finalFile, overwrite = true)
            reencodedFile.delete()
            losslessFile.delete()
            onProgress(1f)

            PdfOperationResult.SinglePdf(
                output = ProcessedFileOutput(
                    file = finalFile,
                    displayName = outName,
                    mimeType = "application/pdf",
                    sizeBytes = finalFile.length(),
                    pageCount = pageCount
                ),
                originalSizeBytes = originalSize,
                infoNote = infoNote
            )
        } catch (t: Throwable) {
            reencodedFile.delete()
            losslessFile.delete()
            throw mapPdfError(t)
        } finally {
            tempSrc.delete()
        }
    }

    // 6. تدوير وحذف الصفحات (Organize / Rotate & Delete Pages)
    suspend fun organizePdf(
        file: SelectedPdfFile,
        items: List<PageOrganizeItem>,
        onProgress: (Float) -> Unit
    ): PdfOperationResult.SinglePdf = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        val keptPages = items.filter { !it.isDeleted }
        if (keptPages.isEmpty()) {
            throw PdfProcessingException("يجب الإبقاء على صفحة واحدة على الأقل قبل حفظ المستند.")
        }
        val tempSrc = copyUriToTempFile(file.uri, prefix = "organize_src_")
        var sourceDoc: PDDocument? = null
        var targetDoc: PDDocument? = null
        try {
            sourceDoc = PDDocument.load(tempSrc, MemoryUsageSetting.setupTempFileOnly())
            if (sourceDoc.isEncrypted) {
                throw PdfProcessingException("هذا الملف محمي بكلمة مرور ولا يمكن تعديل صفحاته.")
            }
            targetDoc = PDDocument()
            keptPages.forEachIndexed { idx, pageItem ->
                val srcPage = sourceDoc.getPage(pageItem.pageIndex)
                val imported = targetDoc.importPage(srcPage)
                val currentRot = imported.rotation
                imported.rotation = (currentRot + pageItem.rotationDegrees) % 360
                onProgress((idx + 1).toFloat() / (keptPages.size + 1).toFloat())
            }

            val base = sanitizeFileName(file.displayName, "document")
            val outName = "${base}_organized_${timestamp()}.pdf"
            val outFile = File(outputsDir(), outName)
            targetDoc.save(outFile)
            onProgress(1f)

            PdfOperationResult.SinglePdf(
                output = ProcessedFileOutput(
                    file = outFile,
                    displayName = outName,
                    mimeType = "application/pdf",
                    sizeBytes = outFile.length(),
                    pageCount = keptPages.size
                )
            )
        } catch (t: Throwable) {
            throw mapPdfError(t)
        } finally {
            runCatching { targetDoc?.close() }
            runCatching { sourceDoc?.close() }
            tempSrc.delete()
        }
    }

    private fun createZipArchive(files: List<ProcessedFileOutput>, targetZip: File): File {
        ZipOutputStream(FileOutputStream(targetZip)).use { zos ->
            val buffer = ByteArray(8192)
            for (item in files) {
                zos.putNextEntry(ZipEntry(item.displayName))
                item.file.inputStream().use { input ->
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        zos.write(buffer, 0, read)
                    }
                }
                zos.closeEntry()
            }
        }
        return targetZip
    }

    private fun decodeOrientedBitmap(uri: Uri, maxEdgePx: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        var longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        while (longest / sampleSize > maxEdgePx) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return decoded
        }

        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    private data class ImagePlacement(
        val pageRect: PDRectangle,
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float
    )

    private fun computeImagePlacement(
        imgWidth: Float,
        imgHeight: Float,
        pageSize: ImagePageSize,
        addMargin: Boolean
    ): ImagePlacement {
        val margin = if (addMargin) 28f else 0f
        return when (pageSize) {
            ImagePageSize.A4 -> {
                val isLandscape = imgWidth > imgHeight * 1.15f
                val pageRect = if (isLandscape) {
                    PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                } else {
                    PDRectangle.A4
                }
                val availW = (pageRect.width - margin * 2f).coerceAtLeast(10f)
                val availH = (pageRect.height - margin * 2f).coerceAtLeast(10f)
                val scale = min(availW / imgWidth, availH / imgHeight)
                val drawW = imgWidth * scale
                val drawH = imgHeight * scale
                val drawX = (pageRect.width - drawW) / 2f
                val drawY = (pageRect.height - drawH) / 2f
                ImagePlacement(pageRect, drawX, drawY, drawW, drawH)
            }
            ImagePageSize.ORIGINAL -> {
                // Convert pixels to points cleanly (capped around reasonable PDF page dimensions)
                val maxPt = 842f
                val scale = min(1f, maxPt / maxOf(imgWidth, imgHeight).coerceAtLeast(1f))
                val drawW = imgWidth * scale
                val drawH = imgHeight * scale
                val pageRect = PDRectangle(drawW + margin * 2f, drawH + margin * 2f)
                ImagePlacement(pageRect, margin, margin, drawW, drawH)
            }
        }
    }
}
