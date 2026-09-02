package com.example.jmd.utils

import java.math.BigDecimal
import java.util.Locale

object NumberFormatter {
    fun formatQuantity(value: Double): String {
        return if (value % 1 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", value)
        }
    }

    fun formatRate(value: Double): String {
        val s = BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
        val dotIndex = s.indexOf('.')
        return if (dotIndex == -1) {
            "$s.00"
        } else {
            val decimalPart = s.substring(dotIndex + 1)
            if (decimalPart.length < 2) {
                String.format(Locale.US, "%.2f", value)
            } else {
                s
            }
        }
    }
}