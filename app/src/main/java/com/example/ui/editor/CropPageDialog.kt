package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.PageEntity
import com.example.data.model.CropRectNormalized
import com.example.imaging.ImageProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.min

private enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

@Composable
fun CropPageDialog(
    page: PageEntity,
    onApply: (CropRectNormalized) -> Unit,
    onDismiss: () -> Unit
) {
    var bitmap by remember(page.id, page.rotationDegrees) { mutableStateOf<Bitmap?>(null) }
    var crop by remember(page.id) { mutableStateOf(page.cropRect.coerceValid()) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableStateOf<CropHandle?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.tertiary

    LaunchedEffect(page.originalImagePath, page.rotationDegrees) {
        bitmap = withContext(Dispatchers.IO) {
            ImageProcessor.decodeDisplayBitmap(
                file = File(page.originalImagePath),
                rotationDegrees = page.rotationDegrees,
                maxSidePx = 1400
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B1214))
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("crop_cancel_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = Color.White
                    )
                }
                Text(
                    text = stringResource(R.string.crop_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { crop = CropRectNormalized() },
                    modifier = Modifier.testTag("crop_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.action_reset),
                        color = Color.White
                    )
                }
            }

            // Crop canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp)
                    .onSizeChanged { containerSize = it },
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmap
                if (bmp == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    val imageRect = remember(containerSize, bmp.width, bmp.height) {
                        computeImageDisplayRect(
                            containerW = containerSize.width.toFloat(),
                            containerH = containerSize.height.toFloat(),
                            imageW = bmp.width.toFloat(),
                            imageH = bmp.height.toFloat()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(imageRect) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        if (imageRect.width <= 0f || imageRect.height <= 0f) return@detectDragGestures
                                        val tl = Offset(
                                            imageRect.left + crop.left * imageRect.width,
                                            imageRect.top + crop.top * imageRect.height
                                        )
                                        val tr = Offset(
                                            imageRect.left + crop.right * imageRect.width,
                                            imageRect.top + crop.top * imageRect.height
                                        )
                                        val bl = Offset(
                                            imageRect.left + crop.left * imageRect.width,
                                            imageRect.top + crop.bottom * imageRect.height
                                        )
                                        val br = Offset(
                                            imageRect.left + crop.right * imageRect.width,
                                            imageRect.top + crop.bottom * imageRect.height
                                        )
                                        val candidates = listOf(
                                            CropHandle.TOP_LEFT to hypot(start.x - tl.x, start.y - tl.y),
                                            CropHandle.TOP_RIGHT to hypot(start.x - tr.x, start.y - tr.y),
                                            CropHandle.BOTTOM_LEFT to hypot(start.x - bl.x, start.y - bl.y),
                                            CropHandle.BOTTOM_RIGHT to hypot(start.x - br.x, start.y - br.y)
                                        )
                                        val closest = candidates.minByOrNull { it.second }
                                        activeHandle = if (closest != null && closest.second < 110f) {
                                            closest.first
                                        } else {
                                            null
                                        }
                                    },
                                    onDragEnd = { activeHandle = null },
                                    onDragCancel = { activeHandle = null },
                                    onDrag = { change, dragAmount ->
                                        val handle = activeHandle ?: return@detectDragGestures
                                        if (imageRect.width <= 0f || imageRect.height <= 0f) return@detectDragGestures
                                        change.consume()
                                        val dx = dragAmount.x / imageRect.width
                                        val dy = dragAmount.y / imageRect.height
                                        crop = when (handle) {
                                            CropHandle.TOP_LEFT -> crop.copy(
                                                left = crop.left + dx,
                                                top = crop.top + dy
                                            ).coerceValid()
                                            CropHandle.TOP_RIGHT -> crop.copy(
                                                right = crop.right + dx,
                                                top = crop.top + dy
                                            ).coerceValid()
                                            CropHandle.BOTTOM_LEFT -> crop.copy(
                                                left = crop.left + dx,
                                                bottom = crop.bottom + dy
                                            ).coerceValid()
                                            CropHandle.BOTTOM_RIGHT -> crop.copy(
                                                right = crop.right + dx,
                                                bottom = crop.bottom + dy
                                            ).coerceValid()
                                        }
                                    }
                                )
                            }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.crop_title),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (imageRect.width > 0f && imageRect.height > 0f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cropLeft = imageRect.left + crop.left * imageRect.width
                                val cropTop = imageRect.top + crop.top * imageRect.height
                                val cropRight = imageRect.left + crop.right * imageRect.width
                                val cropBottom = imageRect.top + crop.bottom * imageRect.height
                                val cropW = cropRight - cropLeft
                                val cropH = cropBottom - cropTop

                                // Dark scrim outside selection using even-odd fill
                                val scrimPath = Path().apply {
                                    fillType = PathFillType.EvenOdd
                                    addRect(Rect(Offset.Zero, size))
                                    addRect(Rect(cropLeft, cropTop, cropRight, cropBottom))
                                }
                                drawPath(scrimPath, color = Color.Black.copy(alpha = 0.56f))

                                // Rule of thirds grid
                                val gridColor = Color.White.copy(alpha = 0.35f)
                                drawLine(
                                    gridColor,
                                    Offset(cropLeft + cropW / 3f, cropTop),
                                    Offset(cropLeft + cropW / 3f, cropBottom),
                                    strokeWidth = 1.dp.toPx()
                                )
                                drawLine(
                                    gridColor,
                                    Offset(cropLeft + cropW * 2f / 3f, cropTop),
                                    Offset(cropLeft + cropW * 2f / 3f, cropBottom),
                                    strokeWidth = 1.dp.toPx()
                                )
                                drawLine(
                                    gridColor,
                                    Offset(cropLeft, cropTop + cropH / 3f),
                                    Offset(cropRight, cropTop + cropH / 3f),
                                    strokeWidth = 1.dp.toPx()
                                )
                                drawLine(
                                    gridColor,
                                    Offset(cropLeft, cropTop + cropH * 2f / 3f),
                                    Offset(cropRight, cropTop + cropH * 2f / 3f),
                                    strokeWidth = 1.dp.toPx()
                                )

                                // Outer border
                                drawRect(
                                    color = Color.White,
                                    topLeft = Offset(cropLeft, cropTop),
                                    size = Size(cropW, cropH),
                                    style = Stroke(width = 2.dp.toPx())
                                )

                                // Corner handles
                                val corners = listOf(
                                    Offset(cropLeft, cropTop),
                                    Offset(cropRight, cropTop),
                                    Offset(cropLeft, cropBottom),
                                    Offset(cropRight, cropBottom)
                                )
                                corners.forEach { corner ->
                                    drawCircle(
                                        color = accentColor,
                                        radius = 12.dp.toPx(),
                                        center = corner
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 12.dp.toPx(),
                                        center = corner,
                                        style = Stroke(width = 2.5.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hint + Apply bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.crop_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel), color = Color.White)
                    }
                    Button(
                        onClick = { onApply(crop) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("crop_apply_button")
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }
    }
}

private fun computeImageDisplayRect(
    containerW: Float,
    containerH: Float,
    imageW: Float,
    imageH: Float
): Rect {
    if (containerW <= 0f || containerH <= 0f || imageW <= 0f || imageH <= 0f) {
        return Rect.Zero
    }
    val scale = min(containerW / imageW, containerH / imageH)
    val drawnW = imageW * scale
    val drawnH = imageH * scale
    val left = (containerW - drawnW) / 2f
    val top = (containerH - drawnH) / 2f
    return Rect(left, top, left + drawnW, top + drawnH)
}
