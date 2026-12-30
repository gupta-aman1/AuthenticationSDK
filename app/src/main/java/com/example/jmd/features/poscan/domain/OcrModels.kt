package com.example.jmd.features.poscan.domain

/** Pixel rectangle in the coordinates of the image that was recognised. */
data class OcrBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {

    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2

    fun union(other: OcrBox) = OcrBox(
        minOf(left, other.left), minOf(top, other.top),
        maxOf(right, other.right), maxOf(bottom, other.bottom)
    )

    fun overlapsHorizontally(other: OcrBox): Boolean =
        minOf(right, other.right) > maxOf(left, other.left)
}

data class OcrWord(val text: String, val box: OcrBox, val confidence: Float)

/** Engine-neutral OCR result: every line is a list of words, left to right. */
data class OcrPage(val number: Int, val lines: List<List<OcrWord>>) {

    val words: List<OcrWord> get() = lines.flatten()

    val meanConfidence: Float
        get() = words.let { all ->
            if (all.isEmpty()) 0f else all.map { it.confidence }.average().toFloat()
        }
}
