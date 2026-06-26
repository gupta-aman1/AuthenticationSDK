package com.example.jmd.features.camera.ocr

import com.example.jmd.features.camera.ocr.models.ExtractedPO

object POParser {

    fun parse(raw: String): ExtractedPO {

        val text = raw.replace("\r", "")
        val lines = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        val full = lines.joinToString(" ")

        // 🔥 PO NUMBER (robust + fallback)
        val poNumber = Regex(
            """p\.?o\.?\s*no\.?\s*[:\-]?\s*(\d{4,})""",
            RegexOption.IGNORE_CASE
        ).find(full)?.groupValues?.get(1)
            ?: Regex("""\b\d{4,}\b""").find(full)?.value   // fallback

        // 🔥 DATE
        val poDate = Regex(
            """dated\s*([0-9]{1,2}[-/][a-zA-Z]{3}[-/][0-9]{2,4})""",
            RegexOption.IGNORE_CASE
        ).find(full)?.groupValues?.get(1)

        // 🔥 RAILWAY NAME
        val railway = lines.firstOrNull {
            it.contains("railway", true)
        }

        // 🔥 BUYER ADDRESS
        val toIndex = lines.indexOfFirst { it.equals("To,", true) }
        val buyerAddress = if (toIndex != -1) {
            lines.drop(toIndex + 1).take(4).joinToString(" ")
        } else null

        // 🔥 FROM CITY
        val pinIndex = lines.indexOfFirst { it.contains(Regex("\\b\\d{6}\\b")) }

        val fromCity = if (pinIndex != -1) {

            val pinLine = lines[pinIndex]

            // ✅ Case 1: City + PIN same line (Saharanpur 201010)
            var sameLineCity = Regex("([A-Za-z ]+)\\s*\\d{6}")
                .find(pinLine)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()

                sameLineCity =""

            if (!sameLineCity.isNullOrEmpty()) {
                sameLineCity
            } else {
                // ✅ Case 2: City above PIN (your current image)
                val candidates = listOfNotNull(
                    lines.getOrNull(pinIndex - 1),
                    lines.getOrNull(pinIndex - 2)
                )

                candidates.firstOrNull { line ->
                    val clean = line.trim()

                    // ❌ reject unwanted lines
                    clean.length > 3 &&
                            clean.any { it.isLetter() } &&
                            !clean.contains("ph", true) &&
                            !clean.contains("www", true) &&
                            !clean.contains("office", true)
                }?.trim()
            }

        } else null

        // 🔥 BUYER NAME (Digitally Signed)
      /*  val buyerName = lines.find {
            it.contains("digitally signed by", true)
        }?.substringAfter("by")?.trim()*/

        val buyerName = run {

            val bottomLines = lines.takeLast((lines.size * 0.3).toInt())

            val startIndex = bottomLines.indexOfFirst {
                it.contains("digitally signed by", ignoreCase = true)
            }

            if (startIndex == -1) return@run ""

            val result = StringBuilder()

            val firstLine = bottomLines[startIndex]

            val afterComma = firstLine.substringAfter(",", "").trim()

            if (afterComma.isNotEmpty()) {
                result.append(afterComma).append(" ")
            }

            for (i in startIndex + 1 until bottomLines.size) {

                val line = bottomLines[i].trim()

                if (line.contains("@")) break

                // 🔥 extra safety
                if (line.contains("for ", true)) break

                result.append(line).append(" ")
            }

            result.toString().trim()
        }

        // 🔥 CONSIGNEE
        val consignee = run {

            val idx = lines.indexOfFirst {
                it.contains("consignee", ignoreCase = true)
            }

            if (idx == -1) return@run null

            val currentLine = lines[idx]

            // ✅ CASE 1: Same line (Consignee: XYZ)
            val sameLine = Regex("consignee[:\\-]?\\s*(.+)", RegexOption.IGNORE_CASE)
                .find(currentLine)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()

            if (!sameLine.isNullOrEmpty() && sameLine.length > 3) {
                return@run sameLine
            }

            // ✅ CASE 2: Table / next lines
            val searchArea = lines.drop(idx + 1).take(6)

            val nextLineValue = searchArea.firstOrNull { line ->
                val clean = line.trim()

                clean.isNotEmpty() &&
                        clean.length > 5 &&
                        clean.any { it.isLetter() } &&
                        !clean.contains("po", true) &&
                        !clean.contains("gst", true) &&
                        !clean.contains("qty", true) &&
                        !clean.matches(Regex("\\d+"))
            }?.trim()

            nextLineValue
        }

        // 🔥 DESCRIPTION

        val description = run {

            val startIdx = lines.indexOfFirst {
                it.contains(Regex("descr[i1]ption", RegexOption.IGNORE_CASE))
            }

            if (startIdx == -1) return@run null

            val builder = StringBuilder()

            for (i in startIdx until lines.size) {

                val rawLine = lines[i]
                val line = cleanLine(rawLine)

                val isPlHeader = Regex("p\\.?l\\s*no", RegexOption.IGNORE_CASE)
                    .containsMatchIn(line)

                val isPlValue = line.matches(Regex("\\d{4,}"))

                val isHeader = isSectionHeader(line)

                if (i != startIdx && (isHeader || isPlHeader || isPlValue)) {
                    break
                }

                val cleanText = if (i == startIdx) {
                    line.substringAfter(":")
                } else line

                builder.append(" ").append(cleanText)
            }

            builder.toString()
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        /*val description = lines.find {
            it.startsWith("Description", true)
        }?.substringAfter(":")
            ?.substringBefore("(Warranty")
            ?.trim()*/

        // 🔥 QTY + UNIT
      /*  val qtyMatch = Regex(
            """item\s*qty\s*[:\-]?\s*(\d+)\s*(\w+)""",
            RegexOption.IGNORE_CASE
        ).find(full)

        val itemQty = qtyMatch?.groupValues?.get(1)
        val itemUnit = qtyMatch?.groupValues?.get(2)*/

        val (itemQty, itemUnit) = run {

            val line = lines.firstOrNull {
                it.contains("item qty", ignoreCase = true)
            }

            if (line == null) return@run Pair(null, null)

            // digits + unit (Nos/Set/etc)
            val match = Regex("(\\d+(?:\\.\\d+)?)\\s*(Nos|No|Set|Sets|Kg|PCS|Pc)", RegexOption.IGNORE_CASE)
                .find(line)

            val qty = match?.groupValues?.getOrNull(1)
            val unit = match?.groupValues?.getOrNull(2)

            Pair(qty, unit)
        }

        // 🔥 BASIC RATE
       /* val basicRate = Regex(
            """basic\s*rate\s*[:\-]?\s*rs\.?\s*([\d,]+\.\d{2})""",
            RegexOption.IGNORE_CASE
        ).find(full)?.groupValues?.get(1)*/

        val basicRate = run {

            val line = lines.firstOrNull {
                it.contains("basic rate", ignoreCase = true)
            } ?: return@run null

            Regex("([\\d,]+\\.\\d{2})")
                .find(line)
                ?.value
                ?.replace(",", "")
        }

        // 🔥 TOTAL VALUE
        /*val totalValue = Regex(
            """total\s*order\s*value\s*[:\-]?\s*rs\.?\s*([\d,]+\.\d{2})""",
            RegexOption.IGNORE_CASE
        ).find(full)?.groupValues?.get(1)*/

        val totalAmount = run {

            val line = lines.firstOrNull {
                it.contains("total order value", ignoreCase = true)
            } ?: return@run null

            Regex("([\\d,]+\\.\\d{2})")
                .find(line)
                ?.value
                ?.replace(",", "")
        }

        // 🔥 GST
        /*val gst = Regex(
            """gst\s*@\s*(\d+)\s*%""",
            RegexOption.IGNORE_CASE
        ).find(full)?.groupValues?.get(1)*/

        val gst = run {

            val gstLine = lines.firstOrNull {
                it.contains("gst", true)
            }

            val percent = gstLine?.let {
                Regex("(\\d{1,2})\\s*%").find(it)?.groupValues?.getOrNull(1)
            }

            percent
        }

        return ExtractedPO(
            poNumber = poNumber,
            poDate = poDate,
            railwayName = railway,
            buyerAddress = buyerAddress,
            buyerName = buyerName,
            fromCity = fromCity,
            consigneeName = consignee,
            description = description,
            itemQty = itemQty,
            itemUnit = itemUnit,
            basicRate = basicRate,
            totalValue = totalAmount,
            gst = gst
        )
    }

    fun isSectionHeader(line: String): Boolean {

        val clean = line.lowercase()

        return (
                // 🔥 strong headers (OCR tolerant)
                Regex("(warr[a-z]*\\s*per[i1]o[a-z]*)").containsMatchIn(clean) ||
                        Regex("(quant[a-z]*\\s*toler[a-z]*)").containsMatchIn(clean) ||
                        Regex("(basic\\s*r[a-z]*te)").containsMatchIn(clean) ||
                        Regex("(delivery)").containsMatchIn(clean) ||
                        Regex("(item\\s*q[a-z]*y)").containsMatchIn(clean) ||
                        Regex("(inspection)").containsMatchIn(clean) ||
                        Regex("(p\\.?l\\s*no)").containsMatchIn(clean) ||
                        Regex("(hsn)").containsMatchIn(clean) ||
                        Regex("(gst)").containsMatchIn(clean)
                )
    }

    fun cleanLine(raw: String): String {
        return raw
            .replace("|", " ")          // 🔥 remove table pipes
            .replace(":", " : ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }


}