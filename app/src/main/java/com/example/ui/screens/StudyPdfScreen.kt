package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.StudyPdfContent
import com.example.data.UploadedDocument
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.MintSuccess
import com.example.util.PdfAndFileUtils
import java.io.File

@Composable
fun StudyPdfScreen(
    initialTab: Int = 0,
    classLevel: String,
    generatedContent: StudyPdfContent?,
    generatedFile: File?,
    isGenerating: Boolean,
    pdfError: String?,
    offlineFiles: List<File>,
    documents: List<UploadedDocument>,
    docAnswer: String?,
    isDocBusy: Boolean,
    docError: String?,
    onRefreshOffline: () -> Unit,
    onGeneratePdf: (subject: String, classLevel: String, chapter: String, difficulty: String, style: String) -> Unit,
    onImportDocument: (uri: Uri, name: String, subject: String) -> Unit,
    onAskDocument: (UploadedDocument, String) -> Unit,
    onDeleteDocument: (UploadedDocument) -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(initialTab) }
    var subject by remember { mutableStateOf("Science") }
    var chapter by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("Standard") }
    var style by remember { mutableStateOf("Detailed Notes") }
    var selectedDoc by remember { mutableStateOf<UploadedDocument?>(null) }
    var docQuestion by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { onRefreshOffline() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            } ?: "study_doc.pdf"
            onImportDocument(uri, name, subject)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("PDF Generator") })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Library (${documents.size})") })
        }

        if (tab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("AI Study PDF Generator", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Generates real multi-page PDFs cached on device for offline revision.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Mathematics", "Science", "Physics", "Chemistry", "Biology", "English", "History").forEach { s ->
                                    FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                                }
                            }
                            OutlinedTextField(
                                value = chapter,
                                onValueChange = { chapter = it },
                                label = { Text("Chapter or Topic") },
                                placeholder = { Text("e.g., Light — Reflection and Refraction") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("pdf_chapter_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Easy", "Standard", "Board Pro").forEach { d ->
                                    FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Detailed Notes", "Revision Sheet", "Formula Pack").forEach { st ->
                                    FilterChip(selected = style == st, onClick = { style = st }, label = { Text(st) })
                                }
                            }
                            Button(
                                onClick = { onGeneratePdf(subject, classLevel, chapter.trim(), difficulty, style) },
                                enabled = chapter.isNotBlank() && !isGenerating,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_pdf_button")
                            ) {
                                if (isGenerating) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Building real PDF...")
                                } else {
                                    Text("Generate & Cache PDF")
                                }
                            }
                            if (!pdfError.isNullOrBlank()) {
                                Text(pdfError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (generatedContent != null && generatedFile != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = MintSuccess)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Ready Offline: ${generatedContent.title}", style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    generatedContent.introduction,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 4
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { PdfAndFileUtils.openPdfExternally(context, generatedFile) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Open PDF")
                                    }
                                    OutlinedButton(
                                        onClick = { PdfAndFileUtils.shareFile(context, generatedFile, "application/pdf", "Share Study PDF") },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Text("Downloaded Offline PDFs (${offlineFiles.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (offlineFiles.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.PictureAsPdf,
                            title = "No offline PDFs yet",
                            description = "Generate a study pack above to read anytime without internet."
                        )
                    }
                } else {
                    items(offlineFiles, key = { it.absolutePath }) { file ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth().clickable {
                                PdfAndFileUtils.openPdfExternally(context, file)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text("${file.length() / 1024} KB • Available offline", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { PdfAndFileUtils.shareFile(context, file, "application/pdf", "Share PDF") }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share PDF")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("PDF & NCERT Library", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Personal study only. Files are cached privately on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    Button(
                        onClick = { picker.launch(arrayOf("application/pdf", "text/plain")) },
                        enabled = !isDocBusy,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("upload_pdf_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isDocBusy) "Processing..." else "Upload PDF or Text Note")
                    }
                }
                if (!docError.isNullOrBlank()) {
                    item { Text(docError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
                if (selectedDoc != null) {
                    val doc = selectedDoc!!
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Ask AI about: ${doc.fileName}", style = MaterialTheme.typography.titleSmall)
                                OutlinedTextField(
                                    value = docQuestion,
                                    onValueChange = { docQuestion = it },
                                    label = { Text("Your question") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { onAskDocument(doc, docQuestion.trim()) },
                                    enabled = docQuestion.isNotBlank() && !isDocBusy,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) { Text("Ask from Document") }
                                if (!docAnswer.isNullOrBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                                        Text(docAnswer, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                if (documents.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.MenuBook,
                            title = "Library is empty",
                            description = "Upload a PDF or study text file to ask grounded AI questions."
                        )
                    }
                } else {
                    items(documents, key = { it.id }) { doc ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth().clickable { selectedDoc = doc }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(
                                        "${doc.subject} • ${if (doc.extractedText.length < 40) "Limited text" else "Ready for Q&A"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteDocument(doc) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete document")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
