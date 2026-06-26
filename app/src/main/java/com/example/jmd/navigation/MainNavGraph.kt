package com.example.jmd.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import com.example.jmd.features.dash.DashboardScreen

fun NavGraphBuilder.mainNavGraph(
    navController: NavController
) {

    navigation(
        startDestination = Screen.Dashboard.route,
        route = RootRoute.Main.route
    ) {

        composable(Screen.Dashboard.route) {

            DashboardScreen(
                onCreateInvoice = {
                    navController.navigate(RootRoute.Invoice.route)
                },
                onViewInvoice = {
                    navController.navigate(Screen.InvoiceList.route)
                }
            )
        }



    }
}