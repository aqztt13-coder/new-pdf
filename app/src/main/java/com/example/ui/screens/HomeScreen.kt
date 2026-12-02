package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pdf.PdfTool
import com.example.ui.theme.CompressAccent
import com.example.ui.theme.CompressTintDark
import com.example.ui.theme.CompressTintLight
import com.example.ui.theme.ImagesToPdfAccent
import com.example.ui.theme.ImagesToPdfTintDark
import com.example.ui.theme.ImagesToPdfTintLight
import com.example.ui.theme.MergeAccent
import com.example.ui.theme.MergeTintDark
import com.example.ui.theme.MergeTintLight
import com.example.ui.theme.OrganizeAccent
import com.example.ui.theme.OrganizeTintDark
import com.example.ui.theme.OrganizeTintLight
import com.example.ui.theme.PdfToImagesAccent
import com.example.ui.theme.PdfToImagesTintDark
import com.example.ui.theme.PdfToImagesTintLight
import com.example.ui.theme.SplitAccent
import com.example.ui.theme.SplitTintDark
import com.example.ui.theme.SplitTintLight

private data class PdfToolCardSpec(
    val tool: PdfTool,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val accent: Color,
    val tintLight: Color,
    val tintDark: Color,
    val testTag: String
)

private val allTools = listOf(
    PdfToolCardSpec(
        tool = PdfTool.MERGE,
        titleRes = R.string.tool_merge_title,
        descRes = R.string.tool_merge_desc,
        icon = Icons.Rounded.MergeType,
        accent = MergeAccent,
        tintLight = MergeTintLight,
        tintDark = MergeTintDark,
        testTag = "tool_card_merge"
    ),
    PdfToolCardSpec(
        tool = PdfTool.SPLIT,
        titleRes = R.string.tool_split_title,
        descRes = R.string.tool_split_desc,
        icon = Icons.Rounded.ContentCut,
        accent = SplitAccent,
        tintLight = SplitTintLight,
        tintDark = SplitTintDark,
        testTag = "tool_card_split"
    ),
    PdfToolCardSpec(
        tool = PdfTool.IMAGES_TO_PDF,
        titleRes = R.string.tool_images_to_pdf_title,
        descRes = R.string.tool_images_to_pdf_desc,
        icon = Icons.Rounded.Image,
        accent = ImagesToPdfAccent,
        tintLight = ImagesToPdfTintLight,
        tintDark = ImagesToPdfTintDark,
        testTag = "tool_card_images_to_pdf"
    ),
    PdfToolCardSpec(
        tool = PdfTool.PDF_TO_IMAGES,
        titleRes = R.string.tool_pdf_to_images_title,
        descRes = R.string.tool_pdf_to_images_desc,
        icon = Icons.Rounded.PhotoLibrary,
        accent = PdfToImagesAccent,
        tintLight = PdfToImagesTintLight,
        tintDark = PdfToImagesTintDark,
        testTag = "tool_card_pdf_to_images"
    ),
    PdfToolCardSpec(
        tool = PdfTool.COMPRESS,
        titleRes = R.string.tool_compress_title,
        descRes = R.string.tool_compress_desc,
        icon = Icons.Rounded.Compress,
        accent = CompressAccent,
        tintLight = CompressTintLight,
        tintDark = CompressTintDark,
        testTag = "tool_card_compress"
    ),
    PdfToolCardSpec(
        tool = PdfTool.ORGANIZE,
        titleRes = R.string.tool_organize_title,
        descRes = R.string.tool_organize_desc,
        icon = Icons.Rounded.AutoFixHigh,
        accent = OrganizeAccent,
        tintLight = OrganizeTintLight,
        tintDark = OrganizeTintDark,
        testTag = "tool_card_organize"
    )
)

@Composable
fun HomeScreen(
    onSelectTool: (PdfTool) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val headerGlow = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.14f else 0.06f),
            Color.Transparent
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(headerGlow)
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            val columns = if (maxWidth >= 600.dp) 3 else 2

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(columns) }) {
                    HomeHeaderSection()
                }

                items(allTools, key = { it.tool.route }) { spec ->
                    ToolCard(
                        spec = spec,
                        isDark = isDark,
                        onClick = { onSelectTool(spec.tool) }
                    )
                }

                item(span = { GridItemSpan(columns) }) {
                    PrivacyFooterNote()
                }
            }
        }
    }
}

@Composable
private fun HomeHeaderSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ToolCard(
    spec: PdfToolCardSpec,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val badgeBg = if (isDark) spec.tintDark else spec.tintLight

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 164.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(spec.testTag),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = spec.accent,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column {
                Text(
                    text = stringResource(spec.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(spec.descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PrivacyFooterNote() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.privacy_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
