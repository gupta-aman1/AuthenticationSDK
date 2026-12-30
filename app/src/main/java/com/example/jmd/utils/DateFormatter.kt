package com.example.jmd.utils

import android.os.Build
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateFormatter {

    fun formatDate(input: String): String {

        // PO date jaisi optional date khaali ho sakti hai
        if (input.isBlank()) return ""

        val inputFormat = SimpleDateFormat("d/M/yyyy", Locale.ENGLISH)
        val outputFormat = SimpleDateFormat("dd-MMM-yy", Locale.ENGLISH)

        val date = inputFormat.parse(input)
        return outputFormat.format(date!!)
    }


    fun getCurrentFinancialYear(): String {
        val calendar = java.util.Calendar.getInstance()

        val currentYear = calendar.get(java.util.Calendar.YEAR)
        val currentMonth = calendar.get(java.util.Calendar.MONTH) + 1

        return if (currentMonth >= 4) {
            // April to December
            "${currentYear.toString().takeLast(2)}-${(currentYear + 1).toString().takeLast(2)}"
        } else {
            // January to March
            "${(currentYear - 1).toString().takeLast(2)}-${currentYear.toString().takeLast(2)}"
        }
    }
}