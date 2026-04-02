package com.pp.photoprocessor.domain.model

data class ExifData(
    val focalLength: String = "",
    val shutterSpeed: String = "",
    val aperture: String = "",
    val iso: String = "",
    val make: String = "",
    val model: String = ""
)
