package com.example.jmd.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController

@Composable
fun RootNavGraph() {

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = RootRoute.Main.route
    ) {

        authNavGraph(navController)
        mainNavGraph(navController)
        invoiceNavGraph(navController)
    }
}
