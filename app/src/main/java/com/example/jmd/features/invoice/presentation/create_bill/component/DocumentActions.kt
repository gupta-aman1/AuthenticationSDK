package com.example.jmd.features.invoice.presentation.create_bill.component

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jmd.R
import com.example.jmd.features.invoice.export.DocumentExportViewModel
import com.example.jmd.features.invoice.export.ExportAction
import com.example.jmd.features.invoice.export.ExportDocument
import com.example.jmd.features.invoice.export.ExportEvent
import com.example.jmd.features.invoice.export.PDF_MIME_TYPE
import com.example.jmd.features.invoice.printInvoice
import java.io.File

/** Print, Download PDF and Share PDF for the document in the preview. */
@Composable
fun DocumentActions(
    document: ExportDocument,
    modifier: Modifier = Modifier,
    viewModel: DocumentExportViewModel = viewModel()
) {
    val context = LocalContext.current
    val running by viewModel.running.collectAsStateWithLifecycle()

    ExportEvents(viewModel)
    val download = rememberDownloadPermission(viewModel) { viewModel.download(document) }

    Column(modifier) {

        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = running == null,
            onClick = { viewModel.print { onReady -> printInvoice(context, document, onReady) } }
        ) {
            ActionLabel(Icons.Default.Print, R.string.document_print, running == ExportAction.PRINT)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = running == null,
                contentPadding = PaddingValues(8.dp),
                onClick = download
            ) {
                ActionLabel(Icons.Default.Download, R.string.document_download_pdf, running == ExportAction.DOWNLOAD)
            }

            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = running == null,
                contentPadding = PaddingValues(8.dp),
                onClick = { viewModel.share(document) }
            ) {
                ActionLabel(Icons.Default.Share, R.string.document_share_pdf, running == ExportAction.SHARE)
            }
        }
    }
}

/** Shows the messages of [viewModel] and opens the share sheet for it. */
@Composable
fun ExportEvents(viewModel: DocumentExportViewModel) {

    val context = LocalContext.current
    val resources by rememberUpdatedState(LocalResources.current)
    val lifecycleOwner = LocalLifecycleOwner.current

    // Android does not let an app in the background open the share sheet, so it waits
    LaunchedEffect(viewModel, lifecycleOwner, context) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is ExportEvent.Message ->
                        Toast.makeText(context, event.text.resolve(resources), Toast.LENGTH_LONG).show()

                    is ExportEvent.Share ->
                        if (runCatching { context.sharePdf(event.pdf) }.isFailure) {
                            viewModel.showMessage(R.string.error_pdf_share)
                        }
                }
            }
        }
    }
}

/** Returns what a download button has to call; [download] follows once saving is allowed. */
@Composable
fun rememberDownloadPermission(viewModel: DocumentExportViewModel, download: () -> Unit): () -> Unit {

    val context = LocalContext.current

    val askForStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) download() else viewModel.showMessage(R.string.error_storage_permission)
    }

    return {
        if (context.canSaveToDownloads()) {
            download()
        } else {
            askForStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}

@Composable
private fun ActionLabel(icon: ImageVector, @StringRes text: Int, isRunning: Boolean) {
    if (isRunning) {
        CircularProgressIndicator(Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
    } else {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    }
    Spacer(Modifier.width(8.dp))
    Text(stringResource(text), textAlign = TextAlign.Center)
}

/** From Android 10 on, saving to Downloads needs no permission. */
private fun Context.canSaveToDownloads() =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

private fun Context.sharePdf(pdf: File) {
    val uri = FileProvider.getUriForFile(this, "$packageName.files", pdf)

    val send = Intent(Intent.ACTION_SEND).apply {
        type = PDF_MIME_TYPE
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, pdf.nameWithoutExtension)
        clipData = ClipData.newRawUri(pdf.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(send, null))
}
