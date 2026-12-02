package com.example.pdf

import android.net.Uri
import java.io.File
import java.util.UUID

enum class PdfTool(val route: String) {
    MERGE("tool_merge"),
    SPLIT("tool_split"),
    IMAGES_TO_PDF("tool_images_to_pdf"),
    PDF_TO_IMAGES("tool_pdf_to_images"),
    COMPRESS("tool_compress"),
    ORGANIZE("tool_organize")
}

data class SelectedPdfFile(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val pageCount: Int
)

data class SelectedImageItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long
)

data class PageOrganizeItem(
    val pageIndex: Int,
    val pageNumber: Int,
    val rotationDegrees: Int = 0,
    val isDeleted: Boolean = false,
    val thumbnailFile: File? = null
)

enum class SplitMode {
    CUSTOM_RANGE,
    ALL_PAGES
}

enum class ImageOutputFormat(val extension: String, val mimeType: String) {
    PNG("png", "image/png"),
    JPG("jpg", "image/jpeg")
}

enum class ImageRenderQuality {
    STANDARD,
    HIGH
}

enum class CompressionLevel {
    MEDIUM,
    HIGH
}

enum class ImagePageSize {
    A4,
    ORIGINAL
}

data class ProcessedFileOutput(
    val file: File,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val pageCount: Int? = null
)

sealed interface PdfOperationResult {
    data class SinglePdf(
        val output: ProcessedFileOutput,
        val originalSizeBytes: Long? = null,
        val infoNote: String? = null
    ) : PdfOperationResult

    data class MultipleFiles(
        val files: List<ProcessedFileOutput>,
        val zipBundle: ProcessedFileOutput?,
        val isImages: Boolean
    ) : PdfOperationResult
}

class PdfProcessingException(val userMessage: String, cause: Throwable? = null) :
    Exception(userMessage, cause)

/**
 * Parses a page range expression such as "1-3, 5, 8-10" (also accepts Arabic digits and Arabic comma).
 * Returns ordered 1-based page numbers without duplicates, or null if invalid.
 */
fun parsePageRange(rawInput: String, totalPages: Int): List<Int>? {
    if (totalPages <= 0) return null
    val normalized = normalizeArabicDigits(rawInput)
        .replace('،', ',')
        .replace('؛', ',')
        .replace('–', '-')
        .replace('—', '-')
        .trim()
    if (normalized.isEmpty()) return null

    val result = LinkedHashSet<Int>()
    val parts = normalized.split(',')
    for (part in parts) {
        val token = part.trim()
        if (token.isEmpty()) continue
        if (token.contains('-')) {
            val bounds = token.split('-')
            if (bounds.size != 2) return null
            val start = bounds[0].trim().toIntOrNull() ?: return null
            val end = bounds[1].trim().toIntOrNull() ?: return null
            if (start < 1 || end < 1 || start > totalPages || end > totalPages || start > end) {
                return null
            }
            for (p in start..end) {
                result.add(p)
            }
        } else {
            val page = token.toIntOrNull() ?: return null
            if (page < 1 || page > totalPages) return null
            result.add(page)
        }
    }
    return result.takeIf { it.isNotEmpty() }?.toList()
}

fun normalizeArabicDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
            in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}
