package com.example.jmd.navigation

import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.example.jmd.features.invoice.presentation.create_bill.screen.InvoiceScreen
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.features.invoice.presentation.create_bill.InvoiceHtmlPreviewScreen
import com.example.jmd.features.invoice.presentation.view_bill.ViewBillListScreen
import com.example.jmd.features.invoice.presentation.view_bill.ViewBillListViewModel
import com.example.jmd.features.poscan.presentation.PoScanScreen


fun NavGraphBuilder.invoiceNavGraph(
    navController: NavController
) {


    navigation(
        startDestination = Screen.InvoiceCreate.route,
        //startDestination = Screen.InvoiceScanner.route,
        route = RootRoute.Invoice.route
    ) {


        composable(Screen.InvoiceCreate.route) { backStackEntry ->


            // ✅ Shared ViewModel from graph scope
            val parentEntry = remember(backStackEntry) {
                navController.getBackStackEntry(RootRoute.Invoice.route)
            }

            val viewModel: InvoiceViewModel = hiltViewModel(parentEntry)

            // Manual aur PO scan dono flow isi screen par aate hain
            LaunchedEffect(Unit) {
                viewModel.startNewInvoice()
            }

            InvoiceScreen(
                viewModel = viewModel,
                onNavigate = { invoiceId,type ->
//                    navController.navigate(
//                        Screen.InvoicePreview.createRoute(invoiceId,type)
//                    )

                    navController.navigate(Screen.InvoiceList.route) {
                        popUpTo(RootRoute.Invoice.route) {
                            inclusive = false
                        }
                    }
                }
            )
        }


        composable(Screen.InvoiceScanner.route) { backStackEntry ->


            // ✅ Shared ViewModel from graph scope
            val parentEntry = remember(backStackEntry) {
                navController.getBackStackEntry(RootRoute.Invoice.route)
            }

            val viewModel: InvoiceViewModel = hiltViewModel(parentEntry)


            PoScanScreen(
                onContinue = { prefill ->
                    viewModel.prefillFromPo(prefill)
                    navController.navigate(Screen.InvoiceCreate.route)
                },
                onClose = { navController.popBackStack() }
            )
        }

        // ✅ PREVIEW SCREEN ADD
       /* composable(Screen.InvoicePreview.route) { backStackEntry ->

            //val context = LocalContext.current

            val invoiceId = backStackEntry.arguments
                ?.getString("invoiceId")
                ?.toLong()

            // ✅ SAME ViewModel (IMPORTANT)
            val parentEntry = remember(backStackEntry) {
                navController.getBackStackEntry(RootRoute.Invoice.route)
            }

            val viewModel: InvoiceViewModel = hiltViewModel(parentEntry)

            InvoiceHtmlPreviewScreen(
                viewModel = viewModel,
                invoiceId = invoiceId,
                state = viewModel.formState,
//                onLoadInvoiceFromDB = {
//                    invoiceId?.let { viewModel.loadLatestInvoice() }
//                },
//                onGenerateHtml = {
//                    val request = viewModel.generateHtml() ?: return@InvoiceHtmlPreviewScreen null
//                    InvoiceHtmlGenerator().generate(context, request)
//                }
            )
        }*/

        composable(Screen.InvoiceList.route) {

            ViewBillListScreen(
                onOpenPdf = { invoiceId,type ->

                    navController.navigate(
                        Screen.InvoicePreview.createRoute(invoiceNumber = invoiceId, type = type)
                    )
                },
                onEditInvoice = { invoiceId ->

                    navController.navigate(
                        Screen.InvoiceEdit.createRoute(invoiceId)
                    )
                },
                showToast = {

                }

            )
        }

        composable(
            route = Screen.InvoiceEdit.route,
            arguments = listOf(
                navArgument("invoiceId") { type = NavType.IntType }
            )
        ) { backStackEntry ->

            // Create flow ka ViewModel graph-scoped hai. Edit yahan apna alag
            // (destination-scoped) ViewModel leta hai taaki adhoora bharaa hua
            // naya bill edit ke data se overwrite na ho jaye.
            val viewModel: InvoiceViewModel = hiltViewModel()

            val invoiceId = backStackEntry.arguments?.getInt("invoiceId") ?: 0

            LaunchedEffect(invoiceId) {
                viewModel.loadInvoiceForEdit(invoiceId)
            }

            InvoiceScreen(
                viewModel = viewModel,
                onNavigate = { _, _ ->
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Screen.InvoicePreview.route
        ) { backStackEntry ->


            val viewModel: ViewBillListViewModel = hiltViewModel()


            val invoiceId = backStackEntry.arguments?.getString("invoiceId")

            val type = backStackEntry.arguments?.getString("type")

            InvoiceHtmlPreviewScreen(
                viewModel = viewModel,
                invoiceId = invoiceId,
                type = type
            )
        }
    }


}