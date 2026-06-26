package com.example.jmd.navigation

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import com.example.authentication.presentation.LoginScreen
import com.example.authentication.presentation.LoginViewModel


fun NavGraphBuilder.authNavGraph(
    navController: NavController
) {
    navigation(
        startDestination = Screen.Login.route,
        route = RootRoute.Auth.route
    ) {


        composable(Screen.Login.route) {
            val viewModel: LoginViewModel = hiltViewModel()
            LoginScreen(
//                viewModel = viewModel,
                onLoginSuccess = {
                    navController.navigate(RootRoute.Main.route) {
                        popUpTo(RootRoute.Auth.route) {
                            inclusive = true
                        }
                    }
                }
            )
        }
    }
}


/*

Visual Diagram:

NAV HOST (Root)
│
├── auth (graph)
│     └── login (screen)
│
└── main (graph)
└── dashboard (screen)*/


/*
Navigation calls:

navigate("login")     // screen
navigate("main")      // whole flow
 */


/*❌ Common confusion (Tum yahi phase me ho)

❓ “navigate("main") likhne se screen kaise khul gayi?”

✅ Answer:

Kyunki main ek navigation graph hai,
aur uska startDestination = dashboard*/


/*🎯 One-line rule (chipka lo dimaag me)

Root route = flow
Screen route = page*/