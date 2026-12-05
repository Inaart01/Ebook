package com.pribadi.pdfreader.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pribadi.pdfreader.ui.home.HomeScreen
import com.pribadi.pdfreader.ui.reader.ReaderScreen

@Composable
fun AppNav() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home") {
        composable("home") { HomeScreen(onOpenBook = { nav.navigate("reader/$it") }) }
        composable(
            "reader/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { ReaderScreen(onBack = { nav.popBackStack() }) }
    }
}
