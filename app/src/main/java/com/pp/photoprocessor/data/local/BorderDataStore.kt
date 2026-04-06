package com.pp.photoprocessor.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pp.photoprocessor.util.ImageUtils.ExifPosition
import com.pp.photoprocessor.util.ImageUtils.LogoPosition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.borderDataStore: DataStore<Preferences> by preferencesDataStore(name = "border_store")

data class BorderSettings(
    val leftRightTopRatio: Float = 0.05f,
    val bottomRatio: Float = 0.15f,
    val logoScale: Float = 0.1f,
    val logoPosition: LogoPosition = LogoPosition.CENTER,
    val showExif: Boolean = true,
    val showLogo: Boolean = true,
    val fontSize: Float = 14f,
    val exifPosition: ExifPosition = ExifPosition.RIGHT,
    val borderColor: Int = android.graphics.Color.WHITE
)

class BorderDataStore(private val context: Context) {

    private object Keys {
        val LEFT_RIGHT_TOP_RATIO = floatPreferencesKey("left_right_top_ratio")
        val BOTTOM_RATIO = floatPreferencesKey("bottom_ratio")
        val LOGO_SCALE = floatPreferencesKey("logo_scale")
        val LOGO_POSITION = stringPreferencesKey("logo_position")
        val SHOW_EXIF = booleanPreferencesKey("show_exif")
        val SHOW_LOGO = booleanPreferencesKey("show_logo")
        val FONT_SIZE = floatPreferencesKey("font_size")
        val EXIF_POSITION = stringPreferencesKey("exif_position")
        val BORDER_COLOR = stringPreferencesKey("border_color")
    }

    val settings: Flow<BorderSettings> = context.borderDataStore.data.map { preferences ->
        BorderSettings(
            leftRightTopRatio = preferences[Keys.LEFT_RIGHT_TOP_RATIO] ?: 0.05f,
            bottomRatio = preferences[Keys.BOTTOM_RATIO] ?: 0.15f,
            logoScale = preferences[Keys.LOGO_SCALE] ?: 0.1f,
            logoPosition = try {
                LogoPosition.valueOf(preferences[Keys.LOGO_POSITION] ?: LogoPosition.CENTER.name)
            } catch (e: Exception) {
                LogoPosition.CENTER
            },
            showExif = preferences[Keys.SHOW_EXIF] ?: true,
            showLogo = preferences[Keys.SHOW_LOGO] ?: true,
            fontSize = preferences[Keys.FONT_SIZE] ?: 14f,
            exifPosition = try {
                ExifPosition.valueOf(preferences[Keys.EXIF_POSITION] ?: ExifPosition.RIGHT.name)
            } catch (e: Exception) {
                ExifPosition.RIGHT
            },
            borderColor = preferences[Keys.BORDER_COLOR]?.toIntOrNull() ?: android.graphics.Color.WHITE
        )
    }

    suspend fun updateLeftRightTopRatio(ratio: Float) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.LEFT_RIGHT_TOP_RATIO] = ratio.coerceIn(0.01f, 0.3f)
        }
    }

    suspend fun updateBottomRatio(ratio: Float) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.BOTTOM_RATIO] = ratio.coerceIn(0.01f, 0.3f)
        }
    }

    suspend fun updateLogoScale(scale: Float) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.LOGO_SCALE] = scale.coerceIn(0.01f, 0.3f)
        }
    }

    suspend fun updateLogoPosition(position: LogoPosition) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.LOGO_POSITION] = position.name
        }
    }

    suspend fun updateShowExif(show: Boolean) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.SHOW_EXIF] = show
        }
    }

    suspend fun updateShowLogo(show: Boolean) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.SHOW_LOGO] = show
        }
    }

    suspend fun updateFontSize(size: Float) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.FONT_SIZE] = size.coerceIn(8f, 100f)
        }
    }

    suspend fun updateExifPosition(position: ExifPosition) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.EXIF_POSITION] = position.name
        }
    }

    suspend fun updateBorderColor(color: Int) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.BORDER_COLOR] = color.toString()
        }
    }

    suspend fun updateAll(settings: BorderSettings) {
        context.borderDataStore.edit { preferences ->
            preferences[Keys.LEFT_RIGHT_TOP_RATIO] = settings.leftRightTopRatio
            preferences[Keys.BOTTOM_RATIO] = settings.bottomRatio
            preferences[Keys.LOGO_SCALE] = settings.logoScale
            preferences[Keys.LOGO_POSITION] = settings.logoPosition.name
            preferences[Keys.SHOW_EXIF] = settings.showExif
            preferences[Keys.SHOW_LOGO] = settings.showLogo
            preferences[Keys.FONT_SIZE] = settings.fontSize
            preferences[Keys.EXIF_POSITION] = settings.exifPosition.name
            preferences[Keys.BORDER_COLOR] = settings.borderColor.toString()
        }
    }
}
