package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FolioPalette(
    val canvas: Color,
    val tray: Color,
    val surface: Color,
    val floating: Color,
    val nestedField: Color,
    val secondaryButton: Color,
    val primaryButton: Color,
    val primaryButtonText: Color,
    val cardBorder: Color,
    val dragHandle: Color,
    val dragHandleActive: Color,
    val hover: Color,
    val pressed: Color,
    val seam: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val inkBody: Color,
    val crimson: Color,
    val crimsonSoft: Color,
    val scrim: Color,
    val shadowAmbient: Color,
    val shadowContact: Color,
    val insetShadow: Color,
    val catchlightL0: Color,
    val rimL1: Color,
    val rimL2: Color,
    val rimL3: Color,
    val rimL4: Color,
    val dockIconTint: Color,
    val isDark: Boolean,
)

private val WarmBoneFolioPalette = FolioPalette(
    canvas = WarmBoneCanvas,
    tray = WarmBoneTray,
    surface = WarmBoneSurface,
    floating = WarmBoneFloating,
    nestedField = WarmBoneNestedField,
    secondaryButton = WarmBoneSecondaryButton,
    primaryButton = WarmBonePrimaryButton,
    primaryButtonText = WarmBonePrimaryButtonText,
    cardBorder = LightCardBorder,
    dragHandle = WarmBoneDragHandle,
    dragHandleActive = WarmBoneDragHandleActive,
    hover = WarmBoneHover,
    pressed = WarmBonePressed,
    seam = WarmBoneSeam,
    inkPrimary = WarmBoneInkPrimary,
    inkSecondary = WarmBoneInkSecondary,
    inkTertiary = WarmBoneInkTertiary,
    inkBody = WarmBoneInkBody,
    crimson = WarmBoneCrimson,
    crimsonSoft = WarmBoneCrimsonSoft,
    scrim = LightScrim,
    shadowAmbient = WarmBoneShadowAmbient,
    shadowContact = WarmBoneShadowContact,
    insetShadow = WarmBoneInsetShadow,
    catchlightL0 = LightRimNone,
    rimL1 = LightRimNone,
    rimL2 = LightRimNone,
    rimL3 = LightRimNone,
    rimL4 = LightRimNone,
    dockIconTint = DockIconLight.copy(alpha = 0.85f),
    isDark = false,
)

private val SepiaFolioPalette = FolioPalette(
    canvas = SepiaCanvas,
    tray = SepiaTray,
    surface = SepiaSurface,
    floating = SepiaFloating,
    nestedField = SepiaNestedField,
    secondaryButton = SepiaSecondaryButton,
    primaryButton = SepiaPrimaryButton,
    primaryButtonText = SepiaPrimaryButtonText,
    cardBorder = LightCardBorder,
    dragHandle = SepiaDragHandle,
    dragHandleActive = SepiaDragHandleActive,
    hover = SepiaHover,
    pressed = SepiaPressed,
    seam = SepiaSeam,
    inkPrimary = SepiaInkPrimary,
    inkSecondary = SepiaInkSecondary,
    inkTertiary = SepiaInkTertiary,
    inkBody = SepiaInkBody,
    crimson = SepiaCrimson,
    crimsonSoft = SepiaCrimsonSoft,
    scrim = LightScrim,
    shadowAmbient = SepiaShadowAmbient,
    shadowContact = SepiaShadowContact,
    insetShadow = SepiaInsetShadow,
    catchlightL0 = LightRimNone,
    rimL1 = LightRimNone,
    rimL2 = LightRimNone,
    rimL3 = LightRimNone,
    rimL4 = LightRimNone,
    dockIconTint = DockIconLight.copy(alpha = 0.85f),
    isDark = false,
)

private val OliveFolioPalette = FolioPalette(
    canvas = OliveCanvas,
    tray = OliveTray,
    surface = OliveSurface,
    floating = OliveFloating,
    nestedField = OliveNestedField,
    secondaryButton = OliveSecondaryButton,
    primaryButton = OlivePrimaryButton,
    primaryButtonText = OlivePrimaryButtonText,
    cardBorder = LightCardBorder,
    dragHandle = OliveDragHandle,
    dragHandleActive = OliveDragHandleActive,
    hover = OliveHover,
    pressed = OlivePressed,
    seam = OliveSeam,
    inkPrimary = OliveInkPrimary,
    inkSecondary = OliveInkSecondary,
    inkTertiary = OliveInkTertiary,
    inkBody = OliveInkBody,
    crimson = OliveCrimson,
    crimsonSoft = OliveCrimsonSoft,
    scrim = LightScrim,
    shadowAmbient = OliveShadowAmbient,
    shadowContact = OliveShadowContact,
    insetShadow = OliveInsetShadow,
    catchlightL0 = LightRimNone,
    rimL1 = LightRimNone,
    rimL2 = LightRimNone,
    rimL3 = LightRimNone,
    rimL4 = LightRimNone,
    dockIconTint = DockIconLight.copy(alpha = 0.85f),
    isDark = false,
)

private val TerracottaFolioPalette = FolioPalette(
    canvas = TerracottaCanvas,
    tray = TerracottaTray,
    surface = TerracottaSurface,
    floating = TerracottaFloating,
    nestedField = TerracottaNestedField,
    secondaryButton = TerracottaSecondaryButton,
    primaryButton = TerracottaPrimaryButton,
    primaryButtonText = TerracottaPrimaryButtonText,
    cardBorder = LightCardBorder,
    dragHandle = TerracottaDragHandle,
    dragHandleActive = TerracottaDragHandleActive,
    hover = TerracottaHover,
    pressed = TerracottaPressed,
    seam = TerracottaSeam,
    inkPrimary = TerracottaInkPrimary,
    inkSecondary = TerracottaInkSecondary,
    inkTertiary = TerracottaInkTertiary,
    inkBody = TerracottaInkBody,
    crimson = TerracottaCrimson,
    crimsonSoft = TerracottaCrimsonSoft,
    scrim = LightScrim,
    shadowAmbient = TerracottaShadowAmbient,
    shadowContact = TerracottaShadowContact,
    insetShadow = TerracottaInsetShadow,
    catchlightL0 = LightRimNone,
    rimL1 = LightRimNone,
    rimL2 = LightRimNone,
    rimL3 = LightRimNone,
    rimL4 = LightRimNone,
    dockIconTint = DockIconLight.copy(alpha = 0.85f),
    isDark = false,
)

private val CharcoalFolioPalette = FolioPalette(
    canvas = DarkCanvas,
    tray = DarkTray,
    surface = DarkSurface,
    floating = DarkFloating,
    nestedField = DarkNestedField,
    secondaryButton = DarkSecondaryButton,
    primaryButton = DarkPrimaryButton,
    primaryButtonText = DarkPrimaryButtonText,
    cardBorder = DarkCardBorder,
    dragHandle = DarkDragHandle,
    dragHandleActive = DarkDragHandleActive,
    hover = DarkHover,
    pressed = DarkPressed,
    seam = DarkSeam,
    inkPrimary = DarkInkPrimary,
    inkSecondary = DarkInkSecondary,
    inkTertiary = DarkInkTertiary,
    inkBody = DarkInkBody,
    crimson = DarkCrimson,
    crimsonSoft = DarkCrimsonSoft,
    scrim = DarkScrim,
    shadowAmbient = DarkShadowAmbient,
    shadowContact = DarkShadowContact,
    insetShadow = DarkInsetShadow,
    catchlightL0 = DarkCatchlightL0,
    rimL1 = DarkRimL1,
    rimL2 = DarkRimL2,
    rimL3 = DarkRimL3,
    rimL4 = DarkRimL4,
    dockIconTint = DockIconDark.copy(alpha = 0.85f),
    isDark = true,
)

private val JetBlackFolioPalette = FolioPalette(
    canvas = JetCanvas,
    tray = JetTray,
    surface = JetSurface,
    floating = JetFloating,
    nestedField = JetNestedField,
    secondaryButton = JetSecondaryButton,
    primaryButton = JetPrimaryButton,
    primaryButtonText = JetPrimaryButtonText,
    cardBorder = DarkCardBorder,
    dragHandle = JetDragHandle,
    dragHandleActive = JetDragHandleActive,
    hover = JetHover,
    pressed = JetPressed,
    seam = JetSeam,
    inkPrimary = JetInkPrimary,
    inkSecondary = JetInkSecondary,
    inkTertiary = JetInkTertiary,
    inkBody = JetInkBody,
    crimson = JetCrimson,
    crimsonSoft = JetCrimsonSoft,
    scrim = JetScrim,
    shadowAmbient = JetShadowAmbient,
    shadowContact = JetShadowContact,
    insetShadow = JetInsetShadow,
    catchlightL0 = JetCatchlightL0,
    rimL1 = JetRimL1,
    rimL2 = JetRimL2,
    rimL3 = JetRimL3,
    rimL4 = JetRimL4,
    dockIconTint = DockIconDark.copy(alpha = 0.85f),
    isDark = true,
)

private fun FolioPalette.toColorScheme() = if (isDark) {
    darkColorScheme(
        primary = inkPrimary,
        onPrimary = canvas,
        primaryContainer = tray,
        onPrimaryContainer = inkPrimary,
        secondary = inkSecondary,
        onSecondary = canvas,
        tertiary = crimson,
        onTertiary = canvas,
        background = canvas,
        onBackground = inkPrimary,
        surface = surface,
        onSurface = inkPrimary,
        surfaceVariant = tray,
        onSurfaceVariant = inkSecondary,
        outline = seam,
        outlineVariant = seam,
    )
} else {
    lightColorScheme(
        primary = inkPrimary,
        onPrimary = surface,
        primaryContainer = tray,
        onPrimaryContainer = inkPrimary,
        secondary = inkSecondary,
        onSecondary = surface,
        tertiary = crimson,
        onTertiary = surface,
        background = canvas,
        onBackground = inkPrimary,
        surface = surface,
        onSurface = inkPrimary,
        surfaceVariant = tray,
        onSurfaceVariant = inkSecondary,
        outline = seam,
        outlineVariant = seam,
    )
}

fun folioPaletteFor(
    darkTheme: Boolean,
    lightTone: com.example.data.LightTone = com.example.data.LightTone.WARM_BONE,
    darkTone: com.example.data.DarkTone = com.example.data.DarkTone.CHARCOAL,
): FolioPalette = if (darkTheme) {
    when (darkTone) {
        com.example.data.DarkTone.CHARCOAL -> CharcoalFolioPalette
        com.example.data.DarkTone.JET_BLACK -> JetBlackFolioPalette
    }
} else {
    when (lightTone) {
        com.example.data.LightTone.WARM_BONE -> WarmBoneFolioPalette
        com.example.data.LightTone.SEPIA -> SepiaFolioPalette
        com.example.data.LightTone.OLIVE -> OliveFolioPalette
        com.example.data.LightTone.TERRACOTTA -> TerracottaFolioPalette
    }
}

val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(FolioRadii.Tray),
    extraLarge = RoundedCornerShape(FolioRadii.HeroCard),
)

val LocalFolioPalette = staticCompositionLocalOf { WarmBoneFolioPalette }

object FolioThemeTokens {
    val palette: FolioPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalFolioPalette.current
}

@Composable
fun FolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    lightTone: com.example.data.LightTone = com.example.data.LightTone.WARM_BONE,
    darkTone: com.example.data.DarkTone = com.example.data.DarkTone.CHARCOAL,
    content: @Composable () -> Unit,
) {
    val folioPalette = folioPaletteFor(
        darkTheme = darkTheme,
        lightTone = lightTone,
        darkTone = darkTone,
    )
    val colorScheme = folioPalette.toColorScheme()

    CompositionLocalProvider(LocalFolioPalette provides folioPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content,
        )
    }
}
