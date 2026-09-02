package com.example.jmd.navigation

sealed class RootRoute(val route: String) {
    object Auth : RootRoute("auth")
    object Main : RootRoute("main")
    object Invoice : RootRoute("invoice")
}

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Dashboard : Screen("dashboard")

    object InvoiceCreate : Screen("invoice_create")
    object InvoiceScanner : Screen("invoice_scan")

    object InvoiceEdit : Screen("invoice_edit/{invoiceId}") {

        fun createRoute(invoiceId: Int) = "invoice_edit/$invoiceId"
    }

    object InvoiceList : Screen("invoice_list")

    object Profile : Screen("profile")

    // ✅ NEW
    /*object InvoicePreview : Screen("invoice_preview/{invoiceId}") {
        fun createRoute(invoiceId: String) = "invoice_preview/$invoiceId"
    }*/

    object InvoicePreview : Screen("invoice_preview/{invoiceId}/{type}") {

        fun createRoute(
            invoiceNumber: String,
            type: String
        ) = "invoice_preview/$invoiceNumber/$type"
    }
}
