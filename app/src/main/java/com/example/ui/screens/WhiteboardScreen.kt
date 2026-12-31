package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.util.PdfAndFileUtils
import org.json.JSONArray
import org.json.JSONObject

private data class DrawStroke(
    val points: List<Offset>,
    val color: Color,
    val widthPx: Float,
    val alpha: Float
)

private val BOARD_COLORS = listOf(
    Color(0xFF0F172A),
    Color(0xFF2563EB),
    Color(0xFF7C3AED),
    Color(0xFFDC2626),
    Color(0xFF059669),
    Color(0xFFD97706)
)

@Composable
fun WhiteboardScreen(
    explanation: String?,
    isBusy: Boolean,
    onAiExplain: (concept: String, subject: String, bitmap: Bitmap?) -> Unit,
    onSaveBoard: (title: String, subject: String, strokesJson: String, explanation: String) -> Unit
) {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    val redoStack = remember { mutableStateListOf<DrawStroke>() }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeTool by remember { mutableIntStateOf(0) } // 0=Pen, 1=Highlighter, 2=Eraser
    var activeColor by remember { mutableStateOf(BOARD_COLORS[1]) }
    var boardTitle by remember { mutableStateOf("Concept Sketch") }
    var subject by remember { mutableStateOf("Physics") }
    var conceptPrompt by remember { mutableStateOf("") }
    var canvasSize by remember { mutableStateOf(IntSize(900, 600)) }

    fun renderBitmap(): Bitmap {
        val w = canvasSize.width.coerceAtLeast(300)
        val h = canvasSize.height.coerceAtLeast(300)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)
        val paint = AndroidPaint().apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
            isAntiAlias = true
        }
        strokes.forEach { s ->
            if (s.points.size >= 2) {
                paint.color = s.color.toArgb()
                paint.alpha = (s.alpha * 255).toInt()
                paint.strokeWidth = s.widthPx
                val p = AndroidPath().apply {
                    moveTo(s.points.first().x, s.points.first().y)
                    s.points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                c.drawPath(p, paint)
            }
        }
        return bmp
    }

    fun encodeStrokes(): String {
        val arr = JSONArray()
        strokes.takeLast(80).forEach { s ->
            val pts = JSONArray()
            s.points.take(60).forEach { pt ->
                pts.put(JSONObject().apply {
                    put("x", pt.x.toInt())
                    put("y", pt.y.toInt())
                })
            }
            arr.put(JSONObject().apply {
                put("c", s.color.toArgb())
                put("w", s.widthPx.toDouble())
                put("pts", pts)
            })
        }
        return arr.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("AI Whiteboard", style = MaterialTheme.typography.headlineMedium)
            Row {
                IconButton(
                    onClick = {
                        if (strokes.isNotEmpty()) {
                            redoStack.add(strokes.removeAt(strokes.lastIndex))
                        }
                    },
                    enabled = strokes.isNotEmpty()
                ) { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo") }
                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            strokes.add(redoStack.removeAt(redoStack.lastIndex))
                        }
                    },
                    enabled = redoStack.isNotEmpty()
                ) { Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo") }
                IconButton(onClick = { strokes.clear(); redoStack.clear() }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear board")
                }
            }
        }

        // Tool row
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(selected = activeTool == 0, onClick = { activeTool = 0 }, label = { Text("Pen") })
            FilterChip(selected = activeTool == 1, onClick = { activeTool = 1 }, label = { Text("Highlighter") })
            FilterChip(
                selected = activeTool == 2,
                onClick = { activeTool = 2 },
                label = { Text("Eraser") },
                leadingIcon = { Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp)) }
            )
            BOARD_COLORS.forEach { c ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(
                            width = if (activeColor == c && activeTool != 2) 3.dp else 1.dp,
                            color = if (activeColor == c && activeTool != 2) MaterialTheme.colorScheme.primary else Color.LightGray,
                            shape = CircleShape
                        )
                        .clickable {
                            activeColor = c
                            if (activeTool == 2) activeTool = 0
                        }
                )
            }
        }

        // Drawing Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(activeTool, activeColor) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            currentPoints = listOf(offset)
                            redoStack.clear()
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            currentPoints = currentPoints + change.position
                        },
                        onDragEnd = {
                            if (currentPoints.size >= 2) {
                                val (c, w, a) = when (activeTool) {
                                    1 -> Triple(activeColor, 20f, 0.35f)
                                    2 -> Triple(Color.White, 34f, 1f)
                                    else -> Triple(activeColor, 6f, 1f)
                                }
                                strokes.add(DrawStroke(currentPoints, c, w, a))
                            }
                            currentPoints = emptyList()
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val drawStroke: (DrawStroke) -> Unit = { s ->
                    if (s.points.size >= 2) {
                        val path = Path().apply {
                            moveTo(s.points.first().x, s.points.first().y)
                            s.points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(
                            path = path,
                            color = s.color.copy(alpha = s.alpha),
                            style = Stroke(width = s.widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
                strokes.forEach(drawStroke)
                if (currentPoints.size >= 2) {
                    val (c, w, a) = when (activeTool) {
                        1 -> Triple(activeColor, 20f, 0.35f)
                        2 -> Triple(Color.White, 34f, 1f)
                        else -> Triple(activeColor, 6f, 1f)
                    }
                    drawStroke(DrawStroke(currentPoints, c, w, a))
                }
            }
        }

        // Save & Export Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = boardTitle,
                onValueChange = { boardTitle = it },
                label = { Text("Board Title") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onSaveBoard(boardTitle, subject, encodeStrokes(), explanation.orEmpty()) },
                modifier = Modifier.size(48.dp)
            ) { Icon(Icons.Rounded.Save, contentDescription = "Save whiteboard") }
            IconButton(
                onClick = {
                    val bmp = renderBitmap()
                    val file = PdfAndFileUtils.saveWhiteboardPng(context, bmp, boardTitle)
                    PdfAndFileUtils.shareFile(context, file, "image/png", "Share Whiteboard Image")
                },
                modifier = Modifier.size(48.dp)
            ) { Icon(Icons.Rounded.Share, contentDescription = "Export image") }
            IconButton(
                onClick = {
                    val bmp = renderBitmap()
                    val file = PdfAndFileUtils.saveWhiteboardPdf(context, bmp, boardTitle)
                    PdfAndFileUtils.openPdfExternally(context, file)
                },
                modifier = Modifier.size(48.dp)
            ) { Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF") }
        }

        // AI Explain panel
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI Explain Sketch or Concept", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = conceptPrompt,
                    onValueChange = { conceptPrompt = it },
                    label = { Text("Optional description (e.g., series circuit diagram)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val bmp = if (strokes.isNotEmpty()) renderBitmap() else null
                        onAiExplain(conceptPrompt, subject, bmp)
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("whiteboard_ai_explain_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Explaining...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI Explain")
                    }
                }
                if (!explanation.isNullOrBlank()) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                        Text(explanation, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
