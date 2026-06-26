package com.example.jmd.features.camera.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jmd.features.camera.ocr.OcrProcessor
import com.example.jmd.features.camera.ocr.POParser
import com.example.jmd.features.camera.ocr.models.ExtractedPO
import kotlinx.coroutines.launch

class ScannerViewModel : ViewModel() {
    var rawOcrText by mutableStateOf("")
        private set
    private val ocrProcessor = OcrProcessor()

    var extractedPO by mutableStateOf<ExtractedPO?>(null)
        private set

    var isProcessing by mutableStateOf(false)
        private set

    // 🔥 HISTORY MAP (per-field)
    private val historyMap = mutableMapOf<String, MutableList<String>>()
//    fun processImage(bitmap: Bitmap) {
//
//        if (isProcessing) return
//
//        isProcessing = true
//
//        ocrProcessor.process(bitmap) { text ->
//
//            val parsed = POParser.parse(text)
//
//            Log.d("Parser", "PARSED = $parsed")
//
//            extractedPO = parsed   // ✅ ALWAYS set
//
//            isProcessing = false
//        }
//    }

    fun processImage(bitmap: Bitmap, isManual: Boolean = false) {

        if (isProcessing) return
        isProcessing = true

        ocrProcessor.process(bitmap) { text ->

            val parsed = POParser.parse(text)
         //   rawOcrText = text

            val result = if (isManual) {
                parsed   // 🔥 manual = direct result
            } else {
                ExtractedPO(
                    poNumber = getStableValue("po", parsed.poNumber),
                    poDate = getStableValue("date", parsed.poDate),
                    railwayName = getStableValue("railway", parsed.railwayName),
                    buyerAddress = getStableValue("addr", parsed.buyerAddress),
                    buyerName = getStableValue("buyer", parsed.buyerName),
                    fromCity = getStableValue("city", parsed.fromCity),
                    consigneeName = getStableValue("consignee", parsed.consigneeName),
                    description = getStableValue("desc", parsed.description),
                    itemQty = getStableValue("qty", parsed.itemQty),
                    itemUnit = getStableValue("unit", parsed.itemUnit),
                    basicRate = getStableValue("rate", parsed.basicRate),
                    totalValue = getStableValue("total", parsed.totalValue),
                    gst = getStableValue("gst", parsed.gst)
                )
            }

            extractedPO = result
            isProcessing = false
        }
    }

    private fun getStableValue(key: String, new: String?): String? {
        if (new.isNullOrBlank()) return null

        val list = historyMap.getOrPut(key) { mutableListOf() }

        list.add(new)
        if (list.size > 5) list.removeAt(0)

        return list.groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
    }
}