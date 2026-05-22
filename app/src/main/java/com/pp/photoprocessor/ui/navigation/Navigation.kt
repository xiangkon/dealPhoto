package com.pp.photoprocessor.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pp.photoprocessor.ui.albumphotos.AlbumPhotosScreen
import com.pp.photoprocessor.ui.albums.AlbumsScreen
import com.pp.photoprocessor.ui.border.BorderScreen
import com.pp.photoprocessor.ui.histogram.HistogramScreen
import com.pp.photoprocessor.ui.colorpicker.ColorPickerScreen
import com.pp.photoprocessor.ui.imagecolorpicker.ImageColorPickerScreen
import com.pp.photoprocessor.ui.viewer.PhotoViewerScreen

sealed class Screen(val route: String) {
    data object Albums : Screen("albums")
    data object AlbumPhotos : Screen("album_photos/{albumId}") {
        fun createRoute(albumId: String) = "album_photos/${Uri.encode(albumId)}"
    }
    data object PhotoViewer : Screen("photo_viewer/{albumId}/{startIndex}") {
        fun createRoute(albumId: String, startIndex: Int) =
            "photo_viewer/${Uri.encode(albumId)}/$startIndex"
    }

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
        startDestination = Screen.Albums.route
    ) {
        composable(Screen.Albums.route) {
            AlbumsScreen(
                onOpenAlbum = { albumId ->
                    navController.navigate(Screen.AlbumPhotos.createRoute(albumId))
                }
            )
        }
        composable(
            route = Screen.AlbumPhotos.route,
            arguments = listOf(navArgument("albumId") { type = NavType.StringType })
        ) { backStackEntry ->
            val albumId = Uri.decode(backStackEntry.arguments?.getString("albumId").orEmpty())
            AlbumPhotosScreen(
                albumId = albumId,
                onNavigateBack = { navController.popBackStack() },
                onOpenPhoto = { index ->
                    navController.navigate(Screen.PhotoViewer.createRoute(albumId, index))
                }
            )
        }
        composable(
            route = Screen.PhotoViewer.route,
            arguments = listOf(
                navArgument("albumId") { type = NavType.StringType },
                navArgument("startIndex") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val albumId = Uri.decode(backStackEntry.arguments?.getString("albumId").orEmpty())
            val startIndex = backStackEntry.arguments?.getInt("startIndex") ?: 0
            PhotoViewerScreen(
                albumId = albumId,
                startIndex = startIndex,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Home.route) {
            AlbumsScreen(
                onOpenAlbum = { albumId ->
                    navController.navigate(Screen.AlbumPhotos.createRoute(albumId))
                }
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
