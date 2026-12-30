package com.example.jmd.features.language

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Compares the English and Hindi files themselves, so a forgotten translation fails the build. */
class TranslationFilesTest {

    private val modules = listOf("app", "core", "authentication")

    private val devanagari = Regex("[\u0900-\u097F]")
    private val placeholder = Regex("""%(?:\d+\$)?[a-zA-Z%]""")

    /** Codes and abbreviations that are the same in Hindi. */
    private val sameInHindi = setOf(
        "field_gstin", "field_hsn_sac", "problem_hsn_sac", "item_hsn_value", "gst_amount",
        "review_other_field", "po_field_cgst", "po_field_sgst", "po_field_igst"
    )

    /** Key, or key plus position for plurals and arrays, to text. */
    private fun texts(module: String, folder: String): Map<String, String> {
        val files = File("../$module/src/main/res/$folder").listFiles { file -> file.extension == "xml" }.orEmpty()
        return files.flatMap { file ->
            val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
            root.elements().filter { it.getAttribute("translatable") != "false" }.flatMap { entry ->
                val name = entry.getAttribute("name")
                when (entry.tagName) {
                    "string" -> listOf(name to entry.textContent)
                    "plurals" -> entry.elements().map { "$name/${it.getAttribute("quantity")}" to it.textContent }
                    "string-array" -> entry.elements().mapIndexed { index, item -> "$name/$index" to item.textContent }
                    else -> emptyList()
                }
            }
        }.toMap()
    }

    private fun Element.elements() =
        (0 until childNodes.length).map(childNodes::item).filterIsInstance<Element>()

    @Test
    fun `every text exists in both languages with the same values in it`() {
        modules.forEach { module ->
            val english = texts(module, "values")
            val hindi = texts(module, "values-hi")

            assertThat(english).isNotEmpty()
            assertWithMessage(module).that(hindi.keys).containsExactlyElementsIn(english.keys)
            english.forEach { (key, text) ->
                assertWithMessage(key).that(values(hindi.getValue(key))).isEqualTo(values(text))
            }
        }
    }

    private fun values(text: String) = placeholder.findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `English has no Hindi in it and Hindi is really translated`() {
        modules.forEach { module ->
            texts(module, "values").forEach { (key, text) ->
                assertWithMessage(key).that(devanagari.containsMatchIn(text)).isFalse()
            }
            texts(module, "values-hi").filterKeys { it !in sameInHindi }.forEach { (key, text) ->
                assertWithMessage(key).that(devanagari.containsMatchIn(text)).isTrue()
            }
        }
    }

    @Test
    fun `document templates have no Hindi in them`() {
        listOf("invoice", "challan", "guarantee").forEach {
            val template = File("src/main/assets/${it}_template.html").readText()
            assertWithMessage(it).that(devanagari.containsMatchIn(template)).isFalse()
        }
    }
}
