package com.example.jmd.features.poscan.presentation

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jmd.features.invoice.presentation.create_bill.component.SectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PagesPane(
    state: PoScanState,
    onAddPhoto: () -> Unit,
    onUpload: () -> Unit,
    onRotate: (Int) -> Unit,
    onToggleCrop: (Int) -> Unit,
    onRetake: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onProcess: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(state.pages, key = { _, page -> page.id }) { index, page ->

                SectionCard(
                    title = "Page ${index + 1}",
                    badge = "${index + 1}",
                    headerTrailing = {
                        IconButton(onClick = { onRemove(page.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove page ${index + 1}")
                        }
                    }
                ) {
                    PageImage(page)

                    page.issues.forEach { issue ->
                        Text(
                            text = issue.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {

                        TextButton(onClick = { onRetake(page.id) }) { Text("Retake") }

                        TextButton(onClick = { onRotate(page.id) }, enabled = !page.isPreparing) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null)
                            Text("Rotate", Modifier.padding(start = 4.dp))
                        }

                        TextButton(onClick = { onToggleCrop(page.id) }, enabled = !page.isPreparing) {
                            Icon(
                                if (page.isCropped) Icons.Default.CropFree else Icons.Default.Crop,
                                contentDescription = null
                            )
                            Text(
                                if (page.isCropped) "Full photo" else "Crop page",
                                Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {

                OutlinedButton(
                    onClick = onAddPhoto,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null)
                    Text("Add page", Modifier.padding(start = 6.dp))
                }

                OutlinedButton(
                    onClick = onUpload,
                    enabled = !state.isImporting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Text(if (state.isImporting) "Adding…" else "Upload", Modifier.padding(start = 6.dp))
                }
            }

            Button(
                onClick = onProcess,
                enabled = state.canProcess,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Read PO", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PageImage(page: ScanPage) {

    val bitmap by produceState<ImageBitmap?>(null, page.processed, page.version) {
        value = if (page.version == 0) null else withContext(Dispatchers.IO) { thumbnail(page.processed) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        bitmap?.let {
            Image(it, contentDescription = "Scanned page", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
        if (page.isPreparing || bitmap == null) CircularProgressIndicator()
    }
}

private fun thumbnail(file: File): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize = (maxOf(bounds.outWidth, bounds.outHeight) / 1000).coerceAtLeast(1)
    }
    return BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
}

@Composable
fun ProcessingPane(
    page: Int,
    pageCount: Int,
    isChecking: Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (isChecking) "Double-checking the values" else "Reading the purchase order",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        LinearProgressIndicator(progress = { (page - 0.5f) / pageCount }, modifier = Modifier.fillMaxWidth())
        Text(
            "Page $page of $pageCount",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = onCancel, shape = RoundedCornerShape(12.dp)) { Text("Cancel") }
    }
}
