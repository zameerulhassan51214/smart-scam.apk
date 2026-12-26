package com.example.ui.editor

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Reorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.billing.BillingUiState
import com.example.data.local.PageEntity
import com.example.data.model.ExportFormat
import com.example.imaging.PdfService
import com.example.scanner.MlKitScannerHelper
import com.example.ui.billing.ProUpgradeSheet
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.RenameDocumentDialog
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DocumentEditorScreen(
    viewModel: DocumentEditorViewModel,
    billingState: BillingUiState,
    onPurchasePro: (Activity) -> Unit,
    onRestorePro: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val pages = uiState.pages
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentPage: PageEntity? = pages.getOrNull(currentPageIndex)

    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDocDialog by remember { mutableStateOf(false) }
    var showDeletePageDialog by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showReorderSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showPaywallSheet by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var pendingSaveMimeType by remember { mutableStateOf("application/pdf") }
    var retakeTargetPageId by remember { mutableStateOf<Long?>(null) }

    val addScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (uris.isNotEmpty()) {
                viewModel.addImages(uris, sourceLabel = "Adding scanned page(s)...")
            }
        }
    }

    val retakeScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val targetId = retakeTargetPageId
        retakeTargetPageId = null
        if (result.resultCode == Activity.RESULT_OK && targetId != null) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uri = scanResult?.pages?.firstOrNull()?.imageUri
            if (uri != null) {
                viewModel.retakePage(targetId, uri)
            }
        }
    }

    val addImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImages(uris, sourceLabel = "Adding imported images...")
        }
    }

    val addPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addPdf(uri)
        }
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(pendingSaveMimeType)
    ) { uri ->
        if (uri != null) {
            viewModel.writePendingSaveToUri(context, uri)
        }
    }

    val launchAddScan: () -> Unit = {
        if (activity != null) {
            MlKitScannerHelper.getStartScanIntentSender(
                activity = activity,
                pageLimit = 50,
                allowGalleryImport = true,
                onSuccess = { intentSender ->
                    addScanLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                },
                onFailure = { err ->
                    viewModel.reportError(
                        err.localizedMessage ?: context.getString(R.string.error_scanner_unavailable)
                    )
                }
            )
        }
    }

    val launchRetake: (Long) -> Unit = { pageId ->
        if (activity != null) {
            retakeTargetPageId = pageId
            MlKitScannerHelper.getStartScanIntentSender(
                activity = activity,
                pageLimit = 1,
                allowGalleryImport = true,
                onSuccess = { intentSender ->
                    retakeScanLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                },
                onFailure = { err ->
                    retakeTargetPageId = null
                    viewModel.reportError(
                        err.localizedMessage ?: context.getString(R.string.error_scanner_unavailable)
                    )
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.DocumentDeleted -> onNavigateBack()
                is EditorEvent.ShareFiles -> {
                    val shareIntent = when (event.format) {
                        ExportFormat.PDF -> PdfService.buildSharePdfIntent(
                            context,
                            event.files.first(),
                            event.title
                        )
                        ExportFormat.JPEG -> PdfService.buildShareJpegsIntent(
                            context,
                            event.files,
                            event.title
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, event.title))
                }
                is EditorEvent.RequestSaveFile -> {
                    pendingSaveMimeType = event.mimeType
                    saveDocumentLauncher.launch(event.suggestedName)
                }
                is EditorEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is EditorEvent.ScrollToPage -> {
                    if (event.index in pages.indices) {
                        pagerState.animateScrollToPage(event.index)
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                // Top Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("editor_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showRenameDialog = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = uiState.document?.name ?: "Document",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (pages.isNotEmpty() && currentPage != null) {
                                    "Page ${currentPageIndex + 1} of ${pages.size} · ${currentPage.scanFilter.shortLabel}"
                                } else {
                                    "Loading..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showAddMenu = true },
                                modifier = Modifier.testTag("editor_add_page_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.action_add_pages)
                                )
                            }
                            DropdownMenu(
                                expanded = showAddMenu,
                                onDismissRequest = { showAddMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Scan more pages") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        launchAddScan()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_import_images)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        addImagesLauncher.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_import_pdf)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        addPdfLauncher.launch(arrayOf("application/pdf"))
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = { showExportSheet = true },
                            enabled = pages.isNotEmpty(),
                            modifier = Modifier.testTag("editor_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.action_export),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("editor_overflow_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_rename)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showRenameDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.action_delete),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteDocDialog = true
                                    }
                                )
                            }
                        }
                    }
                }

                // Main Page Viewer
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    if (pages.isEmpty()) {
                        CircularProgressIndicator()
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            pageSpacing = 14.dp
                        ) { pageIndex ->
                            val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                            ZoomablePageCard(page = page, pageNumber = pageIndex + 1)
                        }

                        // Subtle dimension pill
                        currentPage?.let { page ->
                            if (page.width > 0 && page.height > 0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 12.dp)
                                ) {
                                    Text(
                                        text = "${currentPageIndex + 1} / ${pages.size}  ·  ${page.width}×${page.height} px",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.inverseOnSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Filmstrip Thumbnail Bar (when multi-page)
                if (pages.size > 1) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                itemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
                                    val isCurrent = idx == currentPageIndex
                                    Surface(
                                        onClick = {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            width = if (isCurrent) 2.5.dp else 1.dp,
                                            color = if (isCurrent) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .width(46.dp)
                                            .height(60.dp)
                                            .testTag("filmstrip_page_${idx + 1}")
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            AsyncImage(
                                                model = File(page.processedImagePath),
                                                contentDescription = "Thumbnail ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .background(Color.Black.copy(alpha = 0.55f))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Page Editing Dock
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorActionItem(
                                icon = Icons.Outlined.AutoFixHigh,
                                label = stringResource(R.string.action_filter),
                                enabled = currentPage != null,
                                onClick = {
                                    currentPage?.let {
                                        viewModel.loadFilterPreviews(it)
                                        showFilterSheet = true
                                    }
                                },
                                modifier = Modifier.testTag("editor_filter_button")
                            )
                            EditorActionItem(
                                icon = Icons.Outlined.Crop,
                                label = stringResource(R.string.action_crop),
                                enabled = currentPage != null,
                                onClick = { showCropDialog = true },
                                modifier = Modifier.testTag("editor_crop_button")
                            )
                            EditorActionItem(
                                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                                label = "Left",
                                enabled = currentPage != null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentPage?.let { viewModel.rotatePage(it.id, -90) }
                                },
                                modifier = Modifier.testTag("editor_rotate_left_button")
                            )
                            EditorActionItem(
                                icon = Icons.AutoMirrored.Rounded.RotateRight,
                                label = "Right",
                                enabled = currentPage != null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentPage?.let { viewModel.rotatePage(it.id, 90) }
                                },
                                modifier = Modifier.testTag("editor_rotate_right_button")
                            )
                            if (pages.size > 1) {
                                EditorActionItem(
                                    icon = Icons.Outlined.Reorder,
                                    label = stringResource(R.string.action_reorder),
                                    enabled = true,
                                    onClick = { showReorderSheet = true },
                                    modifier = Modifier.testTag("editor_reorder_button")
                                )
                            }
                            EditorActionItem(
                                icon = Icons.Rounded.CameraAlt,
                                label = stringResource(R.string.action_retake),
                                enabled = currentPage != null,
                                onClick = { currentPage?.let { launchRetake(it.id) } },
                                modifier = Modifier.testTag("editor_retake_button")
                            )
                            EditorActionItem(
                                icon = Icons.Outlined.DeleteOutline,
                                label = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                                enabled = currentPage != null,
                                onClick = { showDeletePageDialog = true },
                                modifier = Modifier.testTag("editor_delete_page_button")
                            )
                        }
                    }
                }
            }

            // Busy Overlay
            AnimatedVisibility(
                visible = uiState.isBusy,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = uiState.busyMessage ?: "Processing...",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog && uiState.document != null) {
        RenameDocumentDialog(
            initialName = uiState.document!!.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                viewModel.renameDocument(newName)
                showRenameDialog = false
            }
        )
    }

    if (showDeleteDocDialog && uiState.document != null) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.dialog_delete_doc_title),
            message = stringResource(
                R.string.dialog_delete_doc_message,
                uiState.document!!.name,
                pages.size
            ),
            onDismiss = { showDeleteDocDialog = false },
            onConfirm = {
                showDeleteDocDialog = false
                viewModel.deleteDocument()
            }
        )
    }

    if (showDeletePageDialog && currentPage != null) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.dialog_delete_page_title, currentPageIndex + 1),
            message = if (pages.size <= 1) {
                stringResource(R.string.dialog_delete_last_page_message)
            } else {
                stringResource(R.string.dialog_delete_page_message)
            },
            onDismiss = { showDeletePageDialog = false },
            onConfirm = {
                showDeletePageDialog = false
                viewModel.deletePage(currentPage.id)
            }
        )
    }

    if (showFilterSheet && currentPage != null) {
        FilterSheet(
            currentFilter = currentPage.scanFilter,
            previews = uiState.filterPreviews,
            isLoading = uiState.isLoadingPreviews,
            pageCount = pages.size,
            isProUnlocked = billingState.isProUnlocked,
            onSelectFilter = { filter -> viewModel.applyFilter(currentPage.id, filter) },
            onApplyToAll = { filter -> viewModel.applyFilterToAll(filter) },
            onRequestProUpgrade = {
                showFilterSheet = false
                viewModel.clearFilterPreviews()
                showPaywallSheet = true
            },
            onDismiss = {
                showFilterSheet = false
                viewModel.clearFilterPreviews()
            }
        )
    }

    if (showCropDialog && currentPage != null) {
        CropPageDialog(
            page = currentPage,
            onApply = { rect ->
                showCropDialog = false
                viewModel.applyCrop(currentPage.id, rect)
            },
            onDismiss = { showCropDialog = false }
        )
    }

    if (showReorderSheet && pages.size > 1) {
        ReorderSheet(
            pages = pages,
            onConfirmOrder = { orderedIds -> viewModel.reorderPages(orderedIds) },
            onDismiss = { showReorderSheet = false }
        )
    }

    if (showExportSheet && uiState.document != null) {
        ExportSheet(
            documentName = uiState.document!!.name,
            pageCount = pages.size,
            currentPageIndex = currentPageIndex,
            defaultPdfPageSize = uiState.settings.pdfPageSize,
            isProUnlocked = billingState.isProUnlocked,
            onShare = { format, pageSize, currentOnly ->
                viewModel.exportAndShare(
                    format = format,
                    pageSize = pageSize,
                    onlyPageId = if (currentOnly) currentPage?.id else null
                )
            },
            onSaveToDevice = { format, pageSize, currentOnly ->
                viewModel.prepareSaveToDevice(
                    format = format,
                    pageSize = pageSize,
                    onlyPageId = if (currentOnly) currentPage?.id else null
                )
            },
            onRequestProUpgrade = {
                showExportSheet = false
                showPaywallSheet = true
            },
            onDismiss = { showExportSheet = false }
        )
    }

    if (showPaywallSheet) {
        ProUpgradeSheet(
            billingState = billingState,
            onPurchaseClick = onPurchasePro,
            onRestoreClick = onRestorePro,
            onDismiss = { showPaywallSheet = false }
        )
    }
}

@Composable
private fun ZoomablePageCard(
    page: PageEntity,
    pageNumber: Int
) {
    var scale by remember(page.id) { mutableFloatStateOf(1f) }
    var offset by remember(page.id) { mutableStateOf(Offset.Zero) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(page.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                    }
                )
            }
            .pointerInput(page.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                    if (nextScale > 1.01f) {
                        val maxOffsetX = (size.width * (nextScale - 1f)) / 2f
                        val maxOffsetY = (size.height * (nextScale - 1f)) / 2f
                        offset = Offset(
                            x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                            y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                        )
                    } else {
                        offset = Offset.Zero
                    }
                    scale = nextScale
                }
            }
    ) {
        AsyncImage(
            model = File(page.processedImagePath),
            contentDescription = "Document page $pageNumber",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
private fun EditorActionItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentTint = if (enabled) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .width(50.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
