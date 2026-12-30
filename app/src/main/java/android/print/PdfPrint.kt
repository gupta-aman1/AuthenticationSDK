// The result callbacks of PrintDocumentAdapter can only be created from this package.
package android.print

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Writes every page to [destination], the same way the system print dialog does
 * for "Save as PDF". Call it on the main thread; it suspends while pages are made.
 */
internal suspend fun PrintDocumentAdapter.writePdf(
    attributes: PrintAttributes,
    destination: ParcelFileDescriptor
) {
    onStart()
    try {
        layout(attributes)
        write(destination)
    } finally {
        onFinish()
    }
}

private suspend fun PrintDocumentAdapter.layout(attributes: PrintAttributes) =
    suspendCancellableCoroutine<Unit> { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }

        onLayout(null, attributes, signal, object : PrintDocumentAdapter.LayoutResultCallback() {
            override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) =
                continuation.resume(Unit)

            override fun onLayoutFailed(error: CharSequence?) =
                continuation.resumeWithException(IOException("PDF layout failed: $error"))

            override fun onLayoutCancelled() {
                continuation.cancel()
            }
        }, Bundle.EMPTY)
    }

private suspend fun PrintDocumentAdapter.write(destination: ParcelFileDescriptor) =
    suspendCancellableCoroutine<Unit> { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }

        onWrite(arrayOf(PageRange.ALL_PAGES), destination, signal, object : PrintDocumentAdapter.WriteResultCallback() {
            override fun onWriteFinished(pages: Array<out PageRange>?) =
                if (pages.isNullOrEmpty()) {
                    continuation.resumeWithException(IOException("PDF has no pages"))
                } else {
                    continuation.resume(Unit)
                }

            override fun onWriteFailed(error: CharSequence?) =
                continuation.resumeWithException(IOException("PDF write failed: $error"))

            override fun onWriteCancelled() {
                continuation.cancel()
            }
        })
    }
