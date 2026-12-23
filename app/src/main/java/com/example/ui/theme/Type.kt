package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Editorial Display — Playfair Display (400, 500, 600, 700).
 * Reserved strictly for top-level masthead greeting, clock, and major display headings.
 */
val EditorialSerif = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display_medium, FontWeight.Medium),
    Font(R.font.playfair_display_semibold, FontWeight.SemiBold),
    Font(R.font.playfair_display_bold, FontWeight.Bold),
)

/**
 * Operational UI — Inter (400, 500, 600, 700).
 * Used for all interactive controls, app lists, micro-labels, metadata, and modals.
 */
val GeometricSans = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** OpenType alternates: open numerals (cv02–cv04) + single-story 'a' (cv11). */
const val INTER_OPENTYPE_FEATURES = "cv02, cv03, cv04, cv11"

/** OpenType alternates + locked tabular numerals for clocks, counts, dates, and codes. */
const val INTER_OPENTYPE_TABULAR = "cv02, cv03, cv04, cv11, tnum"

/** Tabular numerals alone for Playfair Display clock/date tokens. */
const val TABULAR_NUMERALS = "tnum"

val FolioTypography = Typography(
    // Masthead Display — Playfair Display Bold, tight tracking & leading
    displayLarge = TextStyle(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp,
        fontFeatureSettings = TABULAR_NUMERALS,
    ),
    // Hero Identifier & Readout — Inter Bold
    displayMedium = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Modal Title (h2) — Inter Bold, 21sp
    headlineLarge = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Section Heading — Newsreader SemiBold
    headlineMedium = TextStyle(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.5).sp,
    ),
    // View Tab / Sub-landmark — Newsreader SemiBold
    titleLarge = TextStyle(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.5).sp,
    ),
    // Pinned app rows & shortcut labels — Inter Medium, 16sp
    titleMedium = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Hero Schedule / Action Row — Inter SemiBold, 14sp
    titleSmall = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.em,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Multi-line Body Notes — Inter Normal, 14sp
    bodyLarge = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.em,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Modal Values & Single-line Body — Inter Medium/SemiBold, 14sp
    bodyMedium = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.em,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Secondary Metadata — Inter Medium, 12sp
    bodySmall = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.em,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Control / Pill — Inter Medium, 12sp
    labelLarge = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.em,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Uppercase Micro-Label — Inter SemiBold, 11sp, +1.2sp tracking
    labelMedium = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.2.sp,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
    // Dense Grid Tile & Axis Micro-Meta — Inter Medium, 10sp
    labelSmall = TextStyle(
        fontFamily = GeometricSans,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 11.sp,
        letterSpacing = 0.8.sp,
        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
    ),
)
