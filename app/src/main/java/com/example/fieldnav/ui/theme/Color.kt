// Package declaration: groups visual theme tokens (colors, fonts, shapes) inside `ui.theme`.
package com.example.fieldnav.ui.theme

// `@Immutable` tells Jetpack Compose that these palette objects never mutate, avoiding wasted redraws.
import androidx.compose.runtime.Immutable
// Compose `Color` stores ARGB hex colors (0xAA_RR_GG_BB) for crisp UI drawing.
import androidx.compose.ui.graphics.Color

/**
 * Semantic color palette shared across all 3 selectable cockpit themes.
 * Why: instead of scattering raw hex codes across screens, components read `FieldNavColors.current.primaryAccent`
 * so switching between Daylight, CarPlay Dark, and Titanium Sage updates the whole cab instantaneously.
 */
@Immutable
data class CockpitPalette(
    val isDark: Boolean,          // True for night cab mode so Material dark surfaces & status bar adapt
    val canvas: Color,            // Main screen background behind cards
    val cardSurface: Color,       // Standard grouped card background
    val cardElevated: Color,      // Nested pill or chip fill inside a card
    val glassSurface: Color,      // High-opacity map overlay card (lightweight without GPU blur)
    val tabBarGlass: Color,       // Floating bottom navigation pill background
    val tabActivePill: Color,     // Highlighted pill under the currently active tab
    val hairline: Color,          // Subtle 1dp border/divider separating grouped rows
    val inkPrimary: Color,        // Main titles and primary metrics
    val inkSecondary: Color,      // Supporting body text
    val inkMuted: Color,          // Captions, unit labels, and subtle icons
    val primaryAccent: Color,     // Main brand emerald/sage action color
    val secondaryAccent: Color,   // Sky blue accent for parallel guidance & secondary chips
    val amberAccent: Color,       // Warm amber for Point A / Point B and caution cues
    val dangerAccent: Color,      // Red for live recording dot, reset, and far off-line alerts
    val successAccent: Color,     // Bright green for ON LINE guidance & locked GPS
    val routeAccent: Color,       // Indigo accent for Route Lab shortest paths
    val trackAccent: Color,       // Teal accent for saved GPS drives
    val lightbarBg: Color,        // Background strip behind the 11-LED steering lightbar
    val lightbarIdleLed: Color    // Unlit LED segment color
)

val IosDaylightPalette = CockpitPalette(
    isDark = false,
    canvas = Color(0xFFF6F7F9),          // Soft Airy iOS Off-White
    cardSurface = Color(0xFFFFFFFF),     // Pure Crisp White
    cardElevated = Color(0xFFF0F2F5),    // Subtle Cool Neutral Fill
    glassSurface = Color(0xFAFFFFFF),    // High-opacity Crisp Card (no expensive GPU blur)
    tabBarGlass = Color(0xFCFFFFFF),     // Crisp Floating White Pill Bar
    tabActivePill = Color(0xFFE8F5EE),   // Soft Mint Selection Pill
    hairline = Color(0xFFE3E6EC),        // Ultra-subtle 1dp Separator
    inkPrimary = Color(0xFF111827),      // Crisp Charcoal
    inkSecondary = Color(0xFF374151),    // Slate Body Ink
    inkMuted = Color(0xFF6B7280),        // Clean Muted Gray
    primaryAccent = Color(0xFF15803D),   // Refined Agricultural Emerald
    secondaryAccent = Color(0xFF0284C7), // Calm Precision Sky Blue
    amberAccent = Color(0xFFD97706),     // Warm Amber (A-B reference)
    dangerAccent = Color(0xFFDC2626),    // Clean Alert Red
    successAccent = Color(0xFF16A34A),   // Active On-Line Green
    routeAccent = Color(0xFF4F46E5),     // Refined Indigo (Route Lab)
    trackAccent = Color(0xFF0D9488),     // Clean Teal (Saved Tracks)
    lightbarBg = Color(0xFFF0F2F5),      // Integrated Light Neutral Strip
    lightbarIdleLed = Color(0xFFD5DAE2)
)

val CarPlayDarkPalette = CockpitPalette(
    isDark = true,
    canvas = Color(0xFF0F1419),          // Refined Deep Charcoal
    cardSurface = Color(0xFF181F28),     // Calm Slate Surface
    cardElevated = Color(0xFF222B36),    // Subtle Raised Pill
    glassSurface = Color(0xFA181F28),    // High-opacity Slate Card
    tabBarGlass = Color(0xFC181F28),     // Crisp Floating Slate Bar
    tabActivePill = Color(0xFF173626),   // Soft Emerald Pill
    hairline = Color(0xFF2B3542),        // Subtle Dark Border
    inkPrimary = Color(0xFFF3F4F6),      // Soft Crisp White
    inkSecondary = Color(0xFFD1D5DB),    // Cool Gray
    inkMuted = Color(0xFF9CA3AF),        // Muted Neutral
    primaryAccent = Color(0xFF22C55E),   // Clean Mint Emerald
    secondaryAccent = Color(0xFF38BDF8), // Soft Sky Blue
    amberAccent = Color(0xFFF59E0B),     // Warm Amber
    dangerAccent = Color(0xFFEF4444),    // Clean Coral Red
    successAccent = Color(0xFF22C55E),   // Active Green
    routeAccent = Color(0xFF818CF8),     // Soft Periwinkle
    trackAccent = Color(0xFF2DD4BF),     // Soft Teal
    lightbarBg = Color(0xFF222B36),      // Integrated Dark Strip
    lightbarIdleLed = Color(0xFF334155)
)

val TitaniumSagePalette = CockpitPalette(
    isDark = false,
    canvas = Color(0xFFF5F3EE),          // Warm Stone Canvas
    cardSurface = Color(0xFFFDFCF9),     // Warm Soft Paper
    cardElevated = Color(0xFFECE9E1),    // Warm Neutral Fill
    glassSurface = Color(0xFAFDFCF9),    // High-opacity Warm Card
    tabBarGlass = Color(0xFCFDFCF9),     // Crisp Warm Bar
    tabActivePill = Color(0xFFE2ECE6),   // Soft Sage Pill
    hairline = Color(0xFFE0DDD4),        // Subtle Stone Hairline
    inkPrimary = Color(0xFF1C2420),      // Deep Olive Ink
    inkSecondary = Color(0xFF424B46),    // Slate Sage Ink
    inkMuted = Color(0xFF6F7873),        // Muted Stone
    primaryAccent = Color(0xFF2D6A4F),   // Botanical Sage Green
    secondaryAccent = Color(0xFF256D85), // Calm Slate Blue
    amberAccent = Color(0xFFC27803),     // Warm Ochre
    dangerAccent = Color(0xFFC53030),    // Muted Terracotta
    successAccent = Color(0xFF2F855A),   // Active Sage Green
    routeAccent = Color(0xFF5B5F97),     // Muted Slate Indigo
    trackAccent = Color(0xFF1D7A74),     // Deep Seafoam
    lightbarBg = Color(0xFFECE9E1),      // Integrated Warm Strip
    lightbarIdleLed = Color(0xFFD5D1C7)
)
