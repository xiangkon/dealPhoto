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
import com.pp.photoprocessor.ui.analysiscard.AnalysisCardEditorScreen
import com.pp.photoprocessor.ui.settings.AiPromptSettingsScreen
import com.pp.photoprocessor.domain.model.PhotoSortDirection
import com.pp.photoprocessor.domain.model.PhotoSortField
import com.pp.photoprocessor.domain.model.PhotoSortOption

sealed class Screen(val route: String) {
    data object Albums : Screen("albums")
    data object AlbumPhotos : Screen("album_photos/{albumId}") {
        fun createRoute(albumId: String) = "album_photos/${Uri.encode(albumId)}"
    }
    data object PhotoViewer : Screen("photo_viewer/{albumId}/{startIndex}/{sortField}/{sortDirection}") {
        fun createRoute(albumId: String, startIndex: Int, sortOption: PhotoSortOption) =
            "photo_viewer/${Uri.encode(albumId)}/$startIndex/${sortOption.field.name}/${sortOption.direction.name}"
    }

    data object Home : Screen("home")
    data object Border : Screen("border")
    data object Histogram : Screen("histogram")
    data object ColorPicker : Screen("color_picker")
    data object ImageColorPicker : Screen("image_color_picker")
    data object AnalysisCard : Screen("analysis_card/{sourceUri}/{displayName}") {
        fun createRoute(sourceUri: String, displayName: String) =
            "analysis_card/${Uri.encode(sourceUri)}/${Uri.encode(displayName.ifBlank { "Photo" })}"
    }
    data object AiPromptSettings : Screen("ai_prompt_settings")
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
                },
                onOpenAiSettings = { navController.navigate(Screen.AiPromptSettings.route) }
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
                onOpenPhoto = { index, sortOption ->
                    navController.navigate(Screen.PhotoViewer.createRoute(albumId, index, sortOption))
                }
            )
        }
        composable(
            route = Screen.PhotoViewer.route,
            arguments = listOf(
                navArgument("albumId") { type = NavType.StringType },
                navArgument("startIndex") { type = NavType.IntType },
                navArgument("sortField") { type = NavType.StringType },
                navArgument("sortDirection") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val albumId = Uri.decode(backStackEntry.arguments?.getString("albumId").orEmpty())
            val startIndex = backStackEntry.arguments?.getInt("startIndex") ?: 0
            val sortField = runCatching {
                PhotoSortField.valueOf(backStackEntry.arguments?.getString("sortField").orEmpty())
            }.getOrDefault(PhotoSortField.Time)
            val sortDirection = runCatching {
                PhotoSortDirection.valueOf(backStackEntry.arguments?.getString("sortDirection").orEmpty())
            }.getOrDefault(PhotoSortDirection.Descending)
            PhotoViewerScreen(
                albumId = albumId,
                startIndex = startIndex,
                sortOption = PhotoSortOption(sortField, sortDirection),
                onNavigateBack = { navController.popBackStack() },
                onOpenAnalysisCard = { uri, name -> navController.navigate(Screen.AnalysisCard.createRoute(uri, name)) }
            )
        }
        composable(Screen.Home.route) {
            AlbumsScreen(
                onOpenAlbum = { albumId ->
                    navController.navigate(Screen.AlbumPhotos.createRoute(albumId))
                },
                onOpenAiSettings = { navController.navigate(Screen.AiPromptSettings.route) }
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
        composable(
            route = Screen.AnalysisCard.route,
            arguments = listOf(
                navArgument("sourceUri") { type = NavType.StringType },
                navArgument("displayName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            AnalysisCardEditorScreen(
                sourceUri = Uri.decode(backStackEntry.arguments?.getString("sourceUri").orEmpty()),
                sourceDisplayName = Uri.decode(backStackEntry.arguments?.getString("displayName").orEmpty()),
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.AiPromptSettings.route) {
            AiPromptSettingsScreen(onNavigateBack = { navController.popBackStack() })
        }
    }
}
