package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.pdf.PdfTool
import com.example.ui.PdfToolsViewModel
import com.example.ui.screens.CompressPdfScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImagesToPdfScreen
import com.example.ui.screens.MergePdfScreen
import com.example.ui.screens.OrganizePdfScreen
import com.example.ui.screens.PdfToImagesScreen
import com.example.ui.screens.SplitPdfScreen
import com.example.ui.theme.ArabicPdfToolsTheme

private const val ROUTE_HOME = "home"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ArabicPdfToolsTheme {
                ArabicPdfToolsApp()
            }
        }
    }
}

@Composable
fun ArabicPdfToolsApp(
    viewModel: PdfToolsViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    fun navigateBackHome() {
        viewModel.resetCurrentToolState()
        navController.popBackStack()
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(260)
            )
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(260)
            )
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(260)
            )
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(260)
            )
        }
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                onSelectTool = { tool ->
                    viewModel.resetCurrentToolState()
                    navController.navigate(tool.route)
                }
            )
        }

        composable(PdfTool.MERGE.route) {
            MergePdfScreen(
                uiState = uiState,
                onAddFiles = viewModel::addMergePdfs,
                onMoveFile = viewModel::moveMergeFile,
                onRemoveFile = viewModel::removeMergeFile,
                onClearAll = viewModel::clearMergeFiles,
                onExecuteMerge = viewModel::executeMerge,
                onClearError = viewModel::clearError,
                onNewOperation = viewModel::clearResult,
                onBack = ::navigateBackHome
            )
        }

        composable(PdfTool.SPLIT.route) {
            SplitPdfScreen(
                uiState = uiState,
                onSelectFile = viewModel::selectSplitPdf,
                onSplitModeChange = viewModel::setSplitMode,
                onRangeInputChange = viewModel::updateSplitRangeInput,
                onExecuteSplit = viewModel::executeSplit,
                onClearError = viewModel::clearError,
                onNewOperation = viewModel::clearResult,
                onBack = ::navigateBackHome
            )
        }

        composable(PdfTool.IMAGES_TO_PDF.route) {
            ImagesToPdfScreen(
                uiState = uiState,
                onAddImages = viewModel::addImages,
                onMoveImage = viewModel::moveImage,
                onRemoveImage = viewModel::removeImage,
                onPageSizeChange = viewModel::setImagePageSize,
                onMarginChange = viewModel::setImageAddMargin,
                onExecuteConvert = viewModel::executeImagesToPdf,
                onClearError = viewModel::clearError,
                onNewOperation = viewModel::clearResult,
                onBack = ::navigateBackHome
            )
        }

        composable(PdfTool.PDF_TO_IMAGES.route) {
            PdfToImagesScreen(
                uiState = uiState,
                onSelectFile = viewModel::selectPdfToImagesFile,
                onFormatChange = viewModel::setImageOutputFormat,
                onQualityChange = viewModel::setImageRenderQuality,
                onExecuteConvert = viewModel::executePdfToImages,
                onClearError = viewModel::clearError,
                onNewOperation = viewModel::clearResult,
                onBack = ::navigateBackHome
            )
        }

        composable(PdfTool.COMPRESS.route) {
            CompressPdfScreen(
                uiState = uiState,
                onSelectFile = viewModel::selectCompressPdf,
                onLevelChange = viewModel::setCompressionLevel,
                onExecuteCompress = viewModel::executeCompress,
                onClearError = viewModel::clearError,
                onNewOperation = viewModel::clearResult,
                onBack = ::navigateBackHome
            )
        }

        composable(PdfTool.ORGANIZE.route) {
            OrganizePdfScreen(
                uiState = uiState,
                onSelectFile = viewModel::selectOrganizePdf,
                onRotatePage = viewModel::rotateOrganizePage,
                onToggleDeletePage = viewModel::toggleDeleteOrganizePage,
                onExecuteSave = viewModel::executeOrganize,
                onClearError = viewModel::clearError,
                onNewOperation = viewModel::clearResult,
                onBack = ::navigateBackHome
            )
        }
    }
}
