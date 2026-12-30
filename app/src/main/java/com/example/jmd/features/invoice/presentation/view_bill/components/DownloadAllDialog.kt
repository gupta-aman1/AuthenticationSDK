package com.example.jmd.features.invoice.presentation.view_bill.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jmd.R
import com.example.jmd.features.invoice.export.DocumentExportViewModel
import com.example.jmd.features.invoice.export.DownloadAllState

/** Progress of Download All, and what to do if a document failed. */
@Composable
fun DownloadAllDialog(viewModel: DocumentExportViewModel) {

    val state by viewModel.downloadAll.collectAsStateWithLifecycle()

    when (val current = state) {
        null -> Unit
        DownloadAllState.Preparing -> ProgressDialog(stringResource(R.string.download_all_preparing))

        is DownloadAllState.Generating -> ProgressDialog(
            stringResource(R.string.download_all_generating, stringResource(current.type.label))
        )

        is DownloadAllState.Failed -> AlertDialog(
            onDismissRequest = viewModel::closeDownloadAll,
            title = { Text(stringResource(R.string.download_all_failed_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val failed = current.failed.map { stringResource(it.label) }.joinToString()
                    Text(stringResource(R.string.download_all_failed, failed))
                    if (current.savedNames.isNotEmpty()) {
                        Text(stringResource(R.string.pdf_downloaded, current.savedNames.joinToString()))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::retryDownloadAll) { Text(stringResource(R.string.action_retry)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::closeDownloadAll) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

/** Cannot be dismissed: it closes by itself when the documents are done. */
@Composable
private fun ProgressDialog(message: String) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {},
        text = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                Text(message)
            }
        }
    )
}
