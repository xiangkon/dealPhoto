package com.pp.photoprocessor.domain.model

data class ColorSamplePoint(
    val id: String,
    val xNormalized: Float,
    val yNormalized: Float,
    val colorArgb: Int,
    val hue: Float,
    val saturation: Float,
    val brightness: Float,
    val labL: Double,
    val labA: Double,
    val labB: Double
)

data class TonalSamplePoint(
    val id: String,
    val xNormalized: Float,
    val yNormalized: Float,
    val luminance: Double,
    val zone: Int
)

enum class AnalysisSource { MANUAL, AI_ASSISTED }

data class AnalysisCardProject(
    val version: Int = 1,
    val id: String,
    val sourceImageUri: String,
    val renderedImageUri: String? = null,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val sourceDisplayName: String,
    val colorPoints: List<ColorSamplePoint> = emptyList(),
    val tonalPoints: List<TonalSamplePoint> = emptyList(),
    val visibleTonalZones: List<Int> = emptyList(),
    val tonalOverlayAlpha: Float = 0.45f,
    val analysisText: String = "",
    val analysisSource: AnalysisSource = AnalysisSource.MANUAL,
    val createdAt: Long,
    val updatedAt: Long
)
