package com.greatpdf.app.presentation.editor.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.RectF as AndroidRectF
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class AnnotationMode {
    HIGHLIGHT,
    PEN,
    RECTANGLE,
    CIRCLE,
    ARROW,
    COMMENT
}

sealed class AnnotationAction {
    data class Freehand(
        val points: List<Offset>,
        val color: Color,
        val strokeWidth: Float,
        val isHighlight: Boolean
    ) : AnnotationAction()

    data class Shape(
        val type: AnnotationMode,
        val start: Offset,
        val end: Offset,
        val color: Color,
        val strokeWidth: Float
    ) : AnnotationAction()

    data class Comment(
        val position: Offset,
        val text: String,
        val color: Color
    ) : AnnotationAction()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationStudioDialog(
    pageUri: Uri,
    onDismiss: () -> Unit,
    onSaveAnnotation: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    var selectedMode by remember { mutableStateOf(AnnotationMode.HIGHLIGHT) }
    var selectedColor by remember { mutableStateOf(Color(0x88FFFF00)) } // Semi-transparent yellow
    var strokeWidth by remember { mutableFloatStateOf(24f) }

    val actions = remember { mutableStateListOf<AnnotationAction>() }

    // Transient drawing state during drag
    var currentPoints by remember { mutableStateOf<List<Offset>?>(null) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }

    // Comment dialog state
    var showCommentDialog by remember { mutableStateOf(false) }
    var pendingCommentPos by remember { mutableStateOf(Offset.Zero) }
    var commentInputText by remember { mutableStateOf("") }

    // Load original image bitmap
    LaunchedEffect(pageUri) {
        withContext(Dispatchers.IO) {
            try {
                val path = pageUri.path
                val bmp = if (path != null && File(path).exists()) {
                    BitmapFactory.decodeFile(path)
                } else {
                    context.contentResolver.openInputStream(pageUri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
                withContext(Dispatchers.Main) {
                    originalBitmap = bmp
                    isLoading = false
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isLoading = false
                }
            }
        }
    }

    // Default colors per mode
    val highlightColors = listOf(
        Color(0x77FFFF00) to "Yellow",
        Color(0x7700FF66) to "Green",
        Color(0x77FF9900) to "Orange",
        Color(0x77FF3399) to "Pink",
        Color(0x7733CCFF) to "Cyan"
    )

    val penColors = listOf(
        Color(0xFFE53935) to "Red",
        Color(0xFF1E88E5) to "Blue",
        Color(0xFF1B1B1B) to "Black",
        Color(0xFF43A047) to "Green"
    )

    if (showCommentDialog) {
        AlertDialog(
            onDismissRequest = { showCommentDialog = false },
            title = { Text("Add Comment / Note") },
            text = {
                OutlinedTextField(
                    value = commentInputText,
                    onValueChange = { commentInputText = it },
                    label = { Text("Enter comment text") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (commentInputText.isNotBlank()) {
                            actions.add(
                                AnnotationAction.Comment(
                                    position = pendingCommentPos,
                                    text = commentInputText.trim(),
                                    color = Color(0xFF1E88E5)
                                )
                            )
                        }
                        commentInputText = ""
                        showCommentDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showCommentDialog = false }) { Text("Cancel") }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Annotate & Highlight") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { if (actions.isNotEmpty()) actions.removeAt(actions.size - 1) },
                            enabled = actions.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Default.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = { actions.clear() },
                            enabled = actions.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear All")
                        }
                        IconButton(
                            onClick = {
                                val baseBmp = originalBitmap ?: return@IconButton
                                val outBmp = baseBmp.copy(Bitmap.Config.ARGB_8888, true)
                                val canvas = Canvas(outBmp)
                                val bmpW = outBmp.width.toFloat()
                                val bmpH = outBmp.height.toFloat()

                                // Render all actions scaled to bitmap resolution
                                for (act in actions) {
                                    renderActionOnAndroidCanvas(canvas, act, bmpW, bmpH)
                                }
                                onSaveAnnotation(outBmp)
                            },
                            enabled = !isLoading && originalBitmap != null
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Done",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        // Tool Selector Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedMode == AnnotationMode.HIGHLIGHT,
                                onClick = {
                                    selectedMode = AnnotationMode.HIGHLIGHT
                                    selectedColor = Color(0x77FFFF00)
                                    strokeWidth = 24f
                                },
                                label = { Text("Highlight") },
                                leadingIcon = { Icon(Icons.Default.Highlight, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            FilterChip(
                                selected = selectedMode == AnnotationMode.PEN,
                                onClick = {
                                    selectedMode = AnnotationMode.PEN
                                    selectedColor = Color(0xFFE53935)
                                    strokeWidth = 6f
                                },
                                label = { Text("Pen") },
                                leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            FilterChip(
                                selected = selectedMode == AnnotationMode.RECTANGLE,
                                onClick = {
                                    selectedMode = AnnotationMode.RECTANGLE
                                    selectedColor = Color(0xFFE53935)
                                    strokeWidth = 5f
                                },
                                label = { Text("Rectangle") },
                                leadingIcon = { Icon(Icons.Default.CropSquare, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            FilterChip(
                                selected = selectedMode == AnnotationMode.CIRCLE,
                                onClick = {
                                    selectedMode = AnnotationMode.CIRCLE
                                    selectedColor = Color(0xFF1E88E5)
                                    strokeWidth = 5f
                                },
                                label = { Text("Circle") },
                                leadingIcon = { Icon(Icons.Default.Circle, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            FilterChip(
                                selected = selectedMode == AnnotationMode.ARROW,
                                onClick = {
                                    selectedMode = AnnotationMode.ARROW
                                    selectedColor = Color(0xFFE53935)
                                    strokeWidth = 6f
                                },
                                label = { Text("Arrow") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            FilterChip(
                                selected = selectedMode == AnnotationMode.COMMENT,
                                onClick = { selectedMode = AnnotationMode.COMMENT },
                                label = { Text("Comment") },
                                leadingIcon = { Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Color Options Palette
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activePalette = if (selectedMode == AnnotationMode.HIGHLIGHT) highlightColors else penColors
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                activePalette.forEach { (color, _) ->
                                    val isSelected = selectedColor == color
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColor = color }
                                    )
                                }
                            }

                            // Stroke slider for Highlighter / Pen
                            if (selectedMode == AnnotationMode.HIGHLIGHT || selectedMode == AnnotationMode.PEN) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.width(140.dp)
                                ) {
                                    val range = if (selectedMode == AnnotationMode.HIGHLIGHT) 12f..48f else 2f..16f
                                    Slider(
                                        value = strokeWidth,
                                        onValueChange = { strokeWidth = it },
                                        valueRange = range,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            containerColor = Color(0xFF1E1E1E)
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading || originalBitmap == null) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                } else {
                    val bmp = originalBitmap!!

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val containerWidth = maxWidth
                        val containerHeight = maxHeight

                        val pageAspect = bmp.width.toFloat() / bmp.height.toFloat()
                        val containerAspect = containerWidth.value / containerHeight.value

                        val (dispW, dispH) = if (pageAspect > containerAspect) {
                            containerWidth to (containerWidth / pageAspect)
                        } else {
                            (containerHeight * pageAspect) to containerHeight
                        }

                        var boxPixelSize by remember { mutableStateOf(Size.Zero) }

                        Box(
                            modifier = Modifier
                                .size(dispW, dispH)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White)
                                .pointerInput(selectedMode, selectedColor, strokeWidth) {
                                    if (selectedMode == AnnotationMode.COMMENT) {
                                        detectTapGestures { tapOffset ->
                                            val normPos = Offset(
                                                tapOffset.x / boxPixelSize.width.coerceAtLeast(1f),
                                                tapOffset.y / boxPixelSize.height.coerceAtLeast(1f)
                                            )
                                            pendingCommentPos = normPos
                                            showCommentDialog = true
                                        }
                                    } else {
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val normStart = Offset(
                                                    startOffset.x / boxPixelSize.width.coerceAtLeast(1f),
                                                    startOffset.y / boxPixelSize.height.coerceAtLeast(1f)
                                                )
                                                if (selectedMode == AnnotationMode.HIGHLIGHT || selectedMode == AnnotationMode.PEN) {
                                                    currentPoints = listOf(normStart)
                                                } else {
                                                    dragStart = normStart
                                                    dragCurrent = normStart
                                                }
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val normPos = Offset(
                                                    change.position.x / boxPixelSize.width.coerceAtLeast(1f),
                                                    change.position.y / boxPixelSize.height.coerceAtLeast(1f)
                                                )
                                                if (selectedMode == AnnotationMode.HIGHLIGHT || selectedMode == AnnotationMode.PEN) {
                                                    currentPoints = (currentPoints ?: emptyList()) + normPos
                                                } else {
                                                    dragCurrent = normPos
                                                }
                                            },
                                            onDragEnd = {
                                                if (selectedMode == AnnotationMode.HIGHLIGHT || selectedMode == AnnotationMode.PEN) {
                                                    currentPoints?.let { pts ->
                                                        if (pts.size >= 2) {
                                                            actions.add(
                                                                AnnotationAction.Freehand(
                                                                    points = pts,
                                                                    color = selectedColor,
                                                                    strokeWidth = strokeWidth,
                                                                    isHighlight = selectedMode == AnnotationMode.HIGHLIGHT
                                                                )
                                                            )
                                                        }
                                                    }
                                                    currentPoints = null
                                                } else if (dragStart != null && dragCurrent != null) {
                                                    actions.add(
                                                        AnnotationAction.Shape(
                                                            type = selectedMode,
                                                            start = dragStart!!,
                                                            end = dragCurrent!!,
                                                            color = selectedColor,
                                                            strokeWidth = strokeWidth
                                                        )
                                                    )
                                                    dragStart = null
                                                    dragCurrent = null
                                                }
                                            },
                                            onDragCancel = {
                                                currentPoints = null
                                                dragStart = null
                                                dragCurrent = null
                                            }
                                        )
                                    }
                                }
                        ) {
                            // Render page image
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Page Image",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Annotation Draw Layer
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                boxPixelSize = size

                                // Draw committed actions
                                for (action in actions) {
                                    drawAnnotationAction(action, size)
                                }

                                // Draw active freehand stroke
                                currentPoints?.let { pts ->
                                    if (pts.size >= 2) {
                                        val path = Path()
                                        val first = Offset(pts[0].x * size.width, pts[0].y * size.height)
                                        path.moveTo(first.x, first.y)
                                        for (i in 1 until pts.size) {
                                            val pt = Offset(pts[i].x * size.width, pts[i].y * size.height)
                                            path.lineTo(pt.x, pt.y)
                                        }
                                        drawPath(
                                            path = path,
                                            color = selectedColor,
                                            style = Stroke(
                                                width = strokeWidth,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round
                                            )
                                        )
                                    }
                                }

                                // Draw active transient shape
                                if (dragStart != null && dragCurrent != null) {
                                    val s = Offset(dragStart!!.x * size.width, dragStart!!.y * size.height)
                                    val e = Offset(dragCurrent!!.x * size.width, dragCurrent!!.y * size.height)
                                    drawShape(selectedMode, s, e, selectedColor, strokeWidth)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawAnnotationAction(action: AnnotationAction, canvasSize: Size) {
    when (action) {
        is AnnotationAction.Freehand -> {
            if (action.points.size >= 2) {
                val path = Path()
                val first = Offset(action.points[0].x * canvasSize.width, action.points[0].y * canvasSize.height)
                path.moveTo(first.x, first.y)
                for (i in 1 until action.points.size) {
                    val pt = Offset(action.points[i].x * canvasSize.width, action.points[i].y * canvasSize.height)
                    path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = action.color,
                    style = Stroke(
                        width = action.strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        is AnnotationAction.Shape -> {
            val s = Offset(action.start.x * canvasSize.width, action.start.y * canvasSize.height)
            val e = Offset(action.end.x * canvasSize.width, action.end.y * canvasSize.height)
            drawShape(action.type, s, e, action.color, action.strokeWidth)
        }

        is AnnotationAction.Comment -> {
            val pos = Offset(action.position.x * canvasSize.width, action.position.y * canvasSize.height)
            drawCircle(
                color = action.color,
                radius = 14f,
                center = pos
            )
            drawCircle(
                color = Color.White,
                radius = 12f,
                center = pos
            )
            drawCircle(
                color = action.color,
                radius = 8f,
                center = pos
            )
        }
    }
}

private fun DrawScope.drawShape(
    type: AnnotationMode,
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float
) {
    when (type) {
        AnnotationMode.RECTANGLE -> {
            val left = minOf(start.x, end.x)
            val top = minOf(start.y, end.y)
            val width = kotlin.math.abs(end.x - start.x)
            val height = kotlin.math.abs(end.y - start.y)
            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(width, height),
                style = Stroke(width = strokeWidth)
            )
        }

        AnnotationMode.CIRCLE -> {
            val left = minOf(start.x, end.x)
            val top = minOf(start.y, end.y)
            val width = kotlin.math.abs(end.x - start.x)
            val height = kotlin.math.abs(end.y - start.y)
            drawOval(
                color = color,
                topLeft = Offset(left, top),
                size = Size(width, height),
                style = Stroke(width = strokeWidth)
            )
        }

        AnnotationMode.ARROW -> {
            // Draw shaft
            drawLine(
                color = color,
                start = start,
                end = end,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            // Draw arrowhead
            val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
            val arrowLength = (strokeWidth * 3.5f).coerceAtLeast(24f)
            val arrowAngle = Math.PI / 6.0

            val x1 = end.x - (arrowLength * cos(angle - arrowAngle)).toFloat()
            val y1 = end.y - (arrowLength * sin(angle - arrowAngle)).toFloat()
            val x2 = end.x - (arrowLength * cos(angle + arrowAngle)).toFloat()
            val y2 = end.y - (arrowLength * sin(angle + arrowAngle)).toFloat()

            drawLine(color = color, start = end, end = Offset(x1, y1), strokeWidth = strokeWidth, cap = StrokeCap.Round)
            drawLine(color = color, start = end, end = Offset(x2, y2), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        }

        else -> {}
    }
}

/**
 * Permanently renders the given annotation onto the Android Bitmap Canvas.
 */
private fun renderActionOnAndroidCanvas(
    canvas: Canvas,
    action: AnnotationAction,
    bmpW: Float,
    bmpH: Float
) {
    when (action) {
        is AnnotationAction.Freehand -> {
            if (action.points.size >= 2) {
                val scaleFactor = bmpW / 800f
                val paint = AndroidPaint().apply {
                    this.color = action.color.toArgb()
                    this.strokeWidth = action.strokeWidth * scaleFactor
                    this.style = AndroidPaint.Style.STROKE
                    this.strokeCap = AndroidPaint.Cap.ROUND
                    this.strokeJoin = AndroidPaint.Join.ROUND
                    this.isAntiAlias = true
                }
                val path = AndroidPath()
                val first = action.points[0]
                path.moveTo(first.x * bmpW, first.y * bmpH)
                for (i in 1 until action.points.size) {
                    val pt = action.points[i]
                    path.lineTo(pt.x * bmpW, pt.y * bmpH)
                }
                canvas.drawPath(path, paint)
            }
        }

        is AnnotationAction.Shape -> {
            val scaleFactor = bmpW / 800f
            val paint = AndroidPaint().apply {
                this.color = action.color.toArgb()
                this.strokeWidth = action.strokeWidth * scaleFactor
                this.style = AndroidPaint.Style.STROKE
                this.strokeCap = AndroidPaint.Cap.ROUND
                this.strokeJoin = AndroidPaint.Join.ROUND
                this.isAntiAlias = true
            }

            val sx = action.start.x * bmpW
            val sy = action.start.y * bmpH
            val ex = action.end.x * bmpW
            val ey = action.end.y * bmpH

            when (action.type) {
                AnnotationMode.RECTANGLE -> {
                    val rect = AndroidRectF(minOf(sx, ex), minOf(sy, ey), maxOf(sx, ex), maxOf(sy, ey))
                    canvas.drawRect(rect, paint)
                }

                AnnotationMode.CIRCLE -> {
                    val rect = AndroidRectF(minOf(sx, ex), minOf(sy, ey), maxOf(sx, ex), maxOf(sy, ey))
                    canvas.drawOval(rect, paint)
                }

                AnnotationMode.ARROW -> {
                    canvas.drawLine(sx, sy, ex, ey, paint)
                    val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                    val arrowLength = (paint.strokeWidth * 3.5f).coerceAtLeast(30f)
                    val arrowAngle = Math.PI / 6.0

                    val x1 = ex - (arrowLength * cos(angle - arrowAngle)).toFloat()
                    val y1 = ey - (arrowLength * sin(angle - arrowAngle)).toFloat()
                    val x2 = ex - (arrowLength * cos(angle + arrowAngle)).toFloat()
                    val y2 = ey - (arrowLength * sin(angle + arrowAngle)).toFloat()

                    canvas.drawLine(ex, ey, x1, y1, paint)
                    canvas.drawLine(ex, ey, x2, y2, paint)
                }

                else -> {}
            }
        }

        is AnnotationAction.Comment -> {
            val px = action.position.x * bmpW
            val py = action.position.y * bmpH
            val scaleFactor = bmpW / 800f

            val bgPaint = AndroidPaint().apply {
                this.color = 0xFFFFF9C4.toInt() // Pale yellow note badge
                this.style = AndroidPaint.Style.FILL
                this.isAntiAlias = true
            }
            val borderPaint = AndroidPaint().apply {
                this.color = 0xFFFBC02D.toInt()
                this.style = AndroidPaint.Style.STROKE
                this.strokeWidth = 2f * scaleFactor
                this.isAntiAlias = true
            }
            val textPaint = AndroidPaint().apply {
                this.color = 0xFF212121.toInt()
                this.textSize = 24f * scaleFactor
                this.isAntiAlias = true
            }

            val textWidth = textPaint.measureText(action.text)
            val textHeight = textPaint.fontMetrics.bottom - textPaint.fontMetrics.top
            val pad = 12f * scaleFactor
            val rect = AndroidRectF(px, py, px + textWidth + pad * 2, py + textHeight + pad * 2)

            canvas.drawRoundRect(rect, 8f * scaleFactor, 8f * scaleFactor, bgPaint)
            canvas.drawRoundRect(rect, 8f * scaleFactor, 8f * scaleFactor, borderPaint)
            canvas.drawText(action.text, px + pad, py + pad - textPaint.fontMetrics.top, textPaint)
        }
    }
}
