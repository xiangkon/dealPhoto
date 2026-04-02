package com.pp.photoprocessor.util

import androidx.exifinterface.media.ExifInterface
import com.pp.photoprocessor.domain.model.ExifData
import java.io.InputStream

object ExifUtils {
    fun readExif(inputStream: InputStream): ExifData {
        val exif = ExifInterface(inputStream)
        return ExifData(
            focalLength = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { parseFocalLength(it) } ?: "",
            shutterSpeed = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { parseShutterSpeed(it) } ?: "",
            aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { parseAperture(it) } ?: "",
            iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY) ?: "",
            make = exif.getAttribute(ExifInterface.TAG_MAKE) ?: "",
            model = exif.getAttribute(ExifInterface.TAG_MODEL) ?: ""
        )
    }

    // Parse focal length - return just the number string (unit added later on border)
    private fun parseFocalLength(value: String): String {
        return try {
            if (value.contains("/")) {
                val parts = value.split("/")
                val result = parts[0].toDouble() / parts[1].toDouble()
                String.format("%.0f", result)
            } else {
                value.toDoubleOrNull()?.let { String.format("%.0f", it) } ?: value
            }
        } catch (e: Exception) {
            value
        }
    }

    // Parse shutter speed - return denominator string like "1/125" (unit added later on border)
    private fun parseShutterSpeed(value: String): String {
        return try {
            val exposure = value.toDouble()
            if (exposure >= 1) {
                String.format("%.0f", exposure)
            } else {
                val denominator = (1 / exposure).toInt()
                "1/$denominator"
            }
        } catch (e: Exception) {
            value
        }
    }

    // Parse aperture - return just the number string (f prefix added later on border)
    private fun parseAperture(value: String): String {
        return try {
            if (value.contains("/")) {
                val parts = value.split("/")
                val result = parts[0].toDouble() / parts[1].toDouble()
                String.format("%.1f", result)
            } else {
                val num = value.toDoubleOrNull()
                if (num != null) String.format("%.1f", num) else value
            }
        } catch (e: Exception) {
            value
        }
    }
}
