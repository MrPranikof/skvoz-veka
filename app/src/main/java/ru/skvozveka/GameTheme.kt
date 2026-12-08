package ru.skvozveka

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

val GameBodyFont = FontFamily(Font(R.font.rubik))
val GameTitleFont = FontFamily(Font(R.font.rubik_dirt))
val Bone = Color(0xFFEFE3CB)
val MutedBone = Color(0xFFB9AA8E)

data class EraPalette(val sky: Color, val ground: Color, val surface: Color, val accent: Color)
private fun c(value: Long) = Color(value or 0xFF000000)
val eraPalettes = listOf(
    EraPalette(c(0xC9B79C),c(0x3B332C),c(0x4A423B),c(0xD9A441)),
    EraPalette(c(0xD9A57B),c(0x42302A),c(0x4E3A30),c(0xC87533)),
    EraPalette(c(0xE3C27A),c(0x3F3320),c(0x4D4029),c(0xCD9B3C)),
    EraPalette(c(0x9AA3A8),c(0x2C3135),c(0x3A4045),c(0xB7462F)),
    EraPalette(c(0xA8D0E6),c(0x6F6450),c(0xEDE6D8),c(0x2F6BA8)),
    EraPalette(c(0x6F87A6),c(0x3A3026),c(0xE4D3AE),c(0x8E2B2B)),
    EraPalette(c(0xE6B27A),c(0x2E261F),c(0x3D2E22),c(0xC9A24B)),
    EraPalette(c(0x8F8A80),c(0x24221F),c(0x2F2D2A),c(0xE07B1F)),
    EraPalette(c(0xCFE3F2),c(0x2E3740),c(0xF4F6F8),c(0x1E6FE8)),
    EraPalette(c(0x0A0E24),c(0x120F2A),c(0x161B3A),c(0x3DF2FF)),
)
fun stagePalette(stage: Int, endless: Boolean = false): EraPalette {
    val era = ((stage - 1) / 10).coerceIn(0,9)
    val a = eraPalettes[era]
    val b = if (era < 9) eraPalettes[era + 1] else
        EraPalette(c(0x03040D),a.ground,a.surface,c(0xB6FF3D))
    val t = if (endless) 1f else ((stage - 1) % 10) / 10f
    return EraPalette(lerp(a.sky,b.sky,t),lerp(a.ground,b.ground,t),lerp(a.surface,b.surface,t),lerp(a.accent,b.accent,t))
}
@Composable
fun GameTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFD9A441), onPrimary = Color(0xFF241709),
        secondary = MutedBone, background = Color(0xFF100B0B), surface = Color(0xFF302620),
        onSurface = Bone, onBackground = Bone, error = Color(0xFFF08A70)),
        typography = Typography(
            displayLarge=base.displayLarge.copy(fontFamily=GameTitleFont),
            headlineLarge=base.headlineLarge.copy(fontFamily=GameTitleFont),
            headlineMedium=base.headlineMedium.copy(fontFamily=GameTitleFont),
            headlineSmall=base.headlineSmall.copy(fontFamily=GameTitleFont),
            displayMedium=base.displayMedium.copy(fontFamily=GameTitleFont),
            displaySmall=base.displaySmall.copy(fontFamily=GameTitleFont),
            titleLarge=base.titleLarge.copy(fontFamily=GameBodyFont),
            titleMedium=base.titleMedium.copy(fontFamily=GameBodyFont),
            titleSmall=base.titleSmall.copy(fontFamily=GameBodyFont),
            bodyLarge=base.bodyLarge.copy(fontFamily=GameBodyFont),
            bodyMedium=base.bodyMedium.copy(fontFamily=GameBodyFont),
            bodySmall=base.bodySmall.copy(fontFamily=GameBodyFont),
            labelLarge=base.labelLarge.copy(fontFamily=GameBodyFont),
            labelMedium=base.labelMedium.copy(fontFamily=GameBodyFont),
            labelSmall=base.labelSmall.copy(fontFamily=GameBodyFont)), content=content)
}
