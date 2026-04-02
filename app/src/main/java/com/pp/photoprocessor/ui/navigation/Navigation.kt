package com.pp.photoprocessor.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pp.photoprocessor.ui.home.HomeScreen
import com.pp.photoprocessor.ui.border.BorderScreen
import com.pp.photoprocessor.ui.histogram.HistogramScreen
import com.pp.photoprocessor.ui.colorpicker.ColorPickerScreen
import com.pp.photoprocessor.ui.imagecolorpicker.ImageColorPickerScreen

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Border : Screen("border")
    data object Histogram : Screen("histogram")
    data object ColorPicker : Screen("color_picker")
    data object ImageColorPicker : Screen("image_color_picker")
}

@Composable
fun PPNavHost(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                onNavigateToBorder = { navController.navigate(Screen.Border.route) },
                onNavigateToHistogram = { navController.navigate(Screen.Histogram.route) },
                onNavigateToColorPicker = { navController.navigate(Screen.ColorPicker.route) },
                onNavigateToImageColorPicker = { navController.navigate(Screen.ImageColorPicker.route) }
            )
        }
        composable(Screen.Border.route) {
            BorderScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Histogram.route) {
            HistogramScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.ColorPicker.route) {
            ColorPickerScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.ImageColorPicker.route) {
            ImageColorPickerScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
