package com.example.jmd.features.poscan.domain

import java.util.Locale

/** The firm printed on the invoice templates (assets/invoice_template.html). */
object SellerIdentity {

    const val NAME = "J.M.D. ENTERPRISES"
    private const val GSTIN = "09AZWPG3298F1ZQ"

    fun matches(name: String, gstin: String?): Boolean =
        gstin == GSTIN || name.uppercase(Locale.ENGLISH).filter(Char::isLetter).startsWith("JMD")
}
