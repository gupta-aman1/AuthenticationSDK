package com.example.jmd.features.poscan.presentation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jmd.R
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoicePrefill
import com.example.jmd.features.language.LanguageIconButton

/**
 * Scan → pages → reading → review. [onContinue] receives the confirmed values;
 * saving still happens in the normal invoice form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoScanScreen(
    onContinue: (InvoicePrefill) -> Unit,
    onClose: () -> Unit,
    viewModel: PoScanViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources by rememberUpdatedState(LocalResources.current)

    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDuplicate by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(), viewModel::onFilesChosen
    )
    val upload = { picker.launch(arrayOf("image/*", "application/pdf")) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { Toast.makeText(context, it.resolve(resources), Toast.LENGTH_LONG).show() }
    }

    val goBack: () -> Unit = {
        when (state.stage) {
            ScanStage.CAMERA -> if (state.pages.isEmpty()) onClose() else viewModel.show(ScanStage.PAGES)
            ScanStage.PAGES -> confirmDiscard = true
            ScanStage.PROCESSING -> viewModel.cancelProcessing()
            ScanStage.REVIEW -> viewModel.show(ScanStage.PAGES)
        }
    }
    BackHandler(onBack = goBack)

    if (state.stage == ScanStage.CAMERA) {
        CameraPane(
            pageCount = state.pages.size,
            isImporting = state.isImporting,
            newFile = viewModel::newCaptureFile,
            onCaptured = viewModel::onCaptured,
            onCaptureFailed = viewModel::onCaptureFailed,
            onUpload = upload,
            onShowPages = { viewModel.show(ScanStage.PAGES) },
            onClose = goBack
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.stage == ScanStage.REVIEW) R.string.review_title else R.string.scan_pages_title
                        ),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = { LanguageIconButton() },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->

        val modifier = Modifier.padding(padding)
        val review = state.review

        when {
            state.stage == ScanStage.PROCESSING -> ProcessingPane(
                page = state.processingPage,
                pageCount = state.pages.size,
                isChecking = state.isChecking,
                onCancel = viewModel::cancelProcessing,
                modifier = modifier
            )

            state.stage == ScanStage.REVIEW && review != null -> ReviewPane(
                review = review,
                states = viewModel.states,
                onChange = viewModel::updateReview,
                onBuyerLinkChange = viewModel::setBuyerLink,
                onItemChange = viewModel::updateItem,
                onAddItem = viewModel::addItem,
                onRemoveItem = viewModel::removeItem,
                onUseCustomer = viewModel::useCustomer,
                onConfirm = {
                    viewModel.confirm(
                        onDuplicate = { confirmDuplicate = true },
                        onReady = { onContinue(PoReviewMapper.toPrefill(it)) }
                    )
                },
                modifier = modifier
            )

            else -> PagesPane(
                state = state,
                onAddPhoto = { viewModel.show(ScanStage.CAMERA) },
                onUpload = upload,
                onRotate = viewModel::rotatePage,
                onToggleCrop = viewModel::toggleCrop,
                onRetake = viewModel::retakePage,
                onRemove = viewModel::removePage,
                onProcess = viewModel::process,
                modifier = modifier
            )
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.scan_discard_title),
            text = stringResource(R.string.scan_discard_text),
            confirmLabel = stringResource(R.string.scan_discard),
            onConfirm = onClose,
            onDismiss = { confirmDiscard = false }
        )
    }

    if (confirmDuplicate) {
        val review = state.review
        ConfirmDialog(
            title = stringResource(R.string.review_duplicate_title),
            text = stringResource(
                R.string.review_duplicate_text,
                review?.poNumber?.value.orEmpty(), review?.existingInvoices.orEmpty().joinToString()
            ),
            confirmLabel = stringResource(R.string.review_duplicate_confirm),
            onConfirm = {
                confirmDuplicate = false
                review?.let { onContinue(PoReviewMapper.toPrefill(it)) }
            },
            onDismiss = { confirmDuplicate = false }
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
