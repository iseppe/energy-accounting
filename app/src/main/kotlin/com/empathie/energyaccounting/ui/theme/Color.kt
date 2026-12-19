package com.empathie.energyaccounting.ui.theme

import androidx.compose.ui.graphics.Color

// Dark mode: low-glare slate surfaces with calm accents.
val BackgroundDark = Color(0xFF131720)
val SurfaceDark = Color(0xFF181D28)
val SurfaceRaisedDark = Color(0xFF1D2331)
val SurfaceSunkenDark = Color(0xFF151A24)
val BorderDark = Color(0xFF293246)
val OnBackgroundDark = Color(0xFFE6E8EE)
val OnSurfaceMutedDark = Color(0xFF95A0B8)

// Warm light mode: paper-toned off-white, never blue-white glare.
val BackgroundWarmLight = Color(0xFFF7F5F0)
val SurfaceWarmLight = Color(0xFFFDFCF9)
val SurfaceRaisedWarmLight = Color(0xFFEFECE6)
val SurfaceSunkenWarmLight = Color(0xFFE9E5DC)
val BorderWarmLight = Color(0xFFD9D3C7)
val OnBackgroundWarmLight = Color(0xFF23262E)
val OnSurfaceMutedWarmLight = Color(0xFF626875)

// Direction accents. Spend is amber/terracotta, never alarm red.
val GainSageDark = Color(0xFF5EC2A6)
val SpendAmberDark = Color(0xFFE29B61)
val NetPeriwinkleDark = Color(0xFF94B8FF)

val GainSageLight = Color(0xFF2B7A65)
val SpendAmberLight = Color(0xFFB8652A)
val NetPeriwinkleLight = Color(0xFF3A5A99)

// Subtle dimension palette, distinguishable without being loud.
val DimensionColorsDark = listOf(
    Color(0xFF8FB8E8),
    Color(0xFFB3A6E8),
    Color(0xFF7CC8C0),
    Color(0xFFE0A6A0),
    Color(0xFFD9C27A),
    Color(0xFF9FC58A),
)

val DimensionColorsLight = listOf(
    Color(0xFF3E6390),
    Color(0xFF5F4E96),
    Color(0xFF2F7A72),
    Color(0xFF9A4F49),
    Color(0xFF8A7124),
    Color(0xFF4F7A3A),
)

// Feeling state palette: 12 muted hues, calm in Warm Light and never alarm red.
val FeelingStateColorsLight: Map<String, Color> = mapOf(
    "regulated" to Color(0xFF5D917B),
    "activated" to Color(0xFFC49A3A),
    "overloaded" to Color(0xFFCC7E47),
    "dysregulated" to Color(0xFFB85A4A),
    "shutdown" to Color(0xFF5B82A6),
    "disconnected" to Color(0xFF6B8FA3),
    "alert" to Color(0xFFA3727A),
    "scattered" to Color(0xFFA88B5A),
    "masking" to Color(0xFF7E77A6),
    "frozen" to Color(0xFF54858A),
    "fawning" to Color(0xFF9B8370),
    "shame" to Color(0xFF8F5E72),
)

val FeelingStateColorsDark: Map<String, Color> = mapOf(
    "regulated" to Color(0xFF5EC2A6),
    "activated" to Color(0xFFE0BA60),
    "overloaded" to Color(0xFFE29B61),
    "dysregulated" to Color(0xFFD97C6C),
    "shutdown" to Color(0xFF7DA6CC),
    "disconnected" to Color(0xFF8FB3C7),
    "alert" to Color(0xFFC4929A),
    "scattered" to Color(0xFFC9AC7A),
    "masking" to Color(0xFFA29BCC),
    "frozen" to Color(0xFF76A8AD),
    "fawning" to Color(0xFFBDA490),
    "shame" to Color(0xFFB58296),
)
