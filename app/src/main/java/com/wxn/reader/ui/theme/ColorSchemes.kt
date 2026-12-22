package com.wxn.reader.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.wxn.reader.data.model.DynamicPaletteStyle

/**
 * App color schemes.
 *
 * Design notes (see theme refactor, 2026-06):
 * - 7 themes (Violet / Teal / Pink / Yellow / Blue / Red / Green) are generated at runtime from
 *   a single seed color via MaterialKolor, which derives a full M3 `ColorScheme` (incl.
 *   surfaceContainer*, inverseSurface, surfaceDim, surfaceBright, …) that automatically
 *   satisfies M3 tonal relationships and WCAG contrast.
 * - 3 warm themes (Sepia / Parchment / Grey) keep a hand-tuned warm neutral background to
 *   preserve the "paper feel"; their M3 roles that aren't currently consumed are filled in and
 *   the 7 surface elevation tiers are hand-picked warm neutrals so card layering stays warm.
 * - The Default (monochrome) scheme keeps pure black/white primary but fills the M3 roles that
 *   are *not* consumed by existing UI (surfaceTint, inverse*, scrim, outlineVariant). The
 *   surfaceContainer family is intentionally left at the framework default to avoid changing
 *   the look of the 30+ places that already read it with the current neutral grey.
 * - The 12 persisted theme keys are unchanged so existing users are migrated transparently;
 *   only the underlying ColorScheme values change.
 * - Seed-based schemes use `by lazy` so the (relatively expensive) HCT computation runs only
 *   for the theme that's actually active, never all of them at startup.
 */

/**
 * Single source of truth for the color schemes is now [ColorSchemeOption]; the legacy
 * `VALID_COLOR_SCHEME_KEYS` set has been removed (Phase 2). Persisted keys are the neutral ids in
 * [ColorSchemeOption.persistedKey].
 */

// region — Seed-based scheme generation (MaterialKolor)

private fun seedLight(seed: Color): ColorScheme =
    enhanceColorSchemeSaturation(
        dynamicColorScheme(seedColor = seed, isDark = false, isAmoled = false),
        isDark = false,
    )

private fun seedDark(seed: Color): ColorScheme =
    enhanceColorSchemeSaturation(
        dynamicColorScheme(seedColor = seed, isDark = true, isAmoled = false),
        isDark = true,
    )

/**
 * Generates an expressive M3 ColorScheme from a seed color using MaterialKolor [PaletteStyle],
 * with dark/AMOLED contrast clamping.
 */
fun buildExpressiveSeedScheme(
    seed: Color,
    isDark: Boolean,
    isAmoled: Boolean,
    paletteStyle: DynamicPaletteStyle,
): ColorScheme {
    val kolorStyle = when (paletteStyle) {
        DynamicPaletteStyle.AUTO,
        DynamicPaletteStyle.EXPRESSIVE -> PaletteStyle.Expressive
        DynamicPaletteStyle.TONAL_SPOT -> PaletteStyle.TonalSpot
        DynamicPaletteStyle.VIBRANT -> PaletteStyle.Vibrant
    }
    val generated = dynamicColorScheme(
        seedColor = seed,
        isDark = isDark,
        isAmoled = isDark && isAmoled,
        style = kolorStyle,
    )
    val enhanced = enhanceColorSchemeSaturation(generated, isDark = isDark)
    return if (isDark && isAmoled) applyAmoledBlack(enhanced) else enhanced
}

/**
 * Clamps dark surfaces to true `#000000` AMOLED Black while preserving crisp OLED contrast
 * on primary/tertiary accents and elevated modal containers.
 */
fun applyAmoledBlack(scheme: ColorScheme): ColorScheme {
    val onBg = ensureContrast(scheme.onBackground, Color.Black, minRatio = 7.0f, preferLighter = true)
    val onSurface = ensureContrast(scheme.onSurface, Color.Black, minRatio = 7.0f, preferLighter = true)
    val primary = ensureContrast(scheme.primary, Color.Black, minRatio = 4.5f, preferLighter = true)
    val tertiary = ensureContrast(scheme.tertiary, Color.Black, minRatio = 4.5f, preferLighter = true)
    val onPrimary = ensureContrast(scheme.onPrimary, primary, minRatio = 4.5f, preferLighter = false)
    val onTertiary = ensureContrast(scheme.onTertiary, tertiary, minRatio = 4.5f, preferLighter = false)
    return scheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        tertiary = tertiary,
        onTertiary = onTertiary,
        surfaceTint = primary,
        background = Color.Black,
        onBackground = onBg,
        surface = Color.Black,
        onSurface = onSurface,
        surfaceDim = Color.Black,
        surfaceBright = Color(0xFF1A1A1E),
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0A0A0C),
        surfaceContainer = Color(0xFF101013),
        surfaceContainerHigh = Color(0xFF17171B),
        surfaceContainerHighest = Color(0xFF1F1F24),
        outlineVariant = Color(0xFF2B2B32),
    )
}

// endregion

// region — Default (monochrome) scheme
// Pure black/white kept on purpose (user-facing identity "Monochrome"); only the M3 roles that
// are NOT consumed by existing UI are filled in so card/dialog/bottom-sheet layering works,
// while surfaceContainer* stays at the framework default (protects 30+ existing call sites).

val LightColorScheme = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBDBDBD),
    onPrimaryContainer = Color(0xFF212121),
    secondary = Color(0xFF616161),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E0E0),
    onSecondaryContainer = Color(0xFF424242),
    tertiary = Color(0xFF757575),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEEEEEE),
    onTertiaryContainer = Color(0xFF616161),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE0E0E0),
    onSurfaceVariant = Color(0xFF424242),
    surfaceTint = Color(0xFF000000),
    inverseSurface = Color(0xFF121212),
    inversePrimary = Color(0xFFFFFFFF),
    error = Color(0xFFB00020),
    onError = Color.White,
    errorContainer = Color(0xFFFCDAD7),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFFBDBDBD),
    outlineVariant = Color(0xFFE0E0E0),
    scrim = Color(0xFF000000),
)

val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF424242),
    onPrimaryContainer = Color(0xFFE0E0E0),
    secondary = Color(0xFFBDBDBD),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF616161),
    onSecondaryContainer = Color(0xFFE0E0E0),
    tertiary = Color(0xFF9E9E9E),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF424242),
    onTertiaryContainer = Color(0xFFE0E0E0),
    background = Color(0xFF121212),
    onBackground = Color.White,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF424242),
    onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceTint = Color(0xFFFFFFFF),
    inverseSurface = Color(0xFFEEEEEE),
    inversePrimary = Color(0xFF000000),
    error = Color(0xFFCF6679),
    onError = Color.Black,
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF616161),
    outlineVariant = Color(0xFF424242),
    scrim = Color(0xFF000000),
)
// endregion

// region — Violet (Purple) — seed #7B1FA2 (Purple800)
private val PurpleSeed = Color(0xFF7B1FA2)

val LightPurpleScheme by lazy { seedLight(PurpleSeed) }
val DarkPurpleScheme by lazy { seedDark(PurpleSeed) }
// endregion

// region — Teal — seed #00796B (Teal700)
private val TealSeed = Color(0xFF00796B)

val LightTealScheme by lazy { seedLight(TealSeed) }
val DarkTealScheme by lazy { seedDark(TealSeed) }
// endregion

// region — Pink — seed #D81B60 (Pink600, vivid rose-pink distinct from crimson Red)
private val PinkSeed = Color(0xFFD81B60)

val LightPinkScheme by lazy { seedLight(PinkSeed) }
val DarkPinkScheme by lazy { seedDark(PinkSeed) }
// endregion

// region — Yellow — seed #F9A825 (Yellow800; original #FFF9C4 was ~T95, essentially no chroma)
private val YellowSeed = Color(0xFFF9A825)

val LightYellowScheme by lazy { seedLight(YellowSeed) }
val DarkYellowScheme by lazy { seedDark(YellowSeed) }
// endregion

// region — Blue — seed #2962FF (Cobalt/Royal Blue for crisp chromatic vibrancy)
private val BlueSeed = Color(0xFF2962FF)

val LightBlueScheme by lazy { seedLight(BlueSeed) }
val DarkBlueScheme by lazy { seedDark(BlueSeed) }
// endregion

// region — Red — seed #C62828 (Crimson Red800)
private val RedSeed = Color(0xFFC62828)

val LightRedScheme by lazy { seedLight(RedSeed) }
val DarkRedScheme by lazy { seedDark(RedSeed) }
// endregion

// region — Green — seed #2E7D32 (Green800; original #50C878 gave only 2.2:1 on white text)
private val GreenSeed = Color(0xFF2E7D32)

val LightGreenScheme by lazy { seedLight(GreenSeed) }
val DarkGreenScheme by lazy { seedDark(GreenSeed) }
// endregion

// region — Sepia (warm, paper-like). Hand-tuned to keep the warm background.
val LightSepiaScheme = lightColorScheme(
    primary = Color(0xFF8B4513),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDEB887),
    onPrimaryContainer = Color(0xFF3E2723),
    secondary = Color(0xFFD2691E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4B5),
    onSecondaryContainer = Color(0xFF3E2723),
    tertiary = Color(0xFFCD853F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAF0E6),
    onTertiaryContainer = Color(0xFF3E2723),
    background = Color(0xFFFDF5E6),
    onBackground = Color(0xFF3E2723),
    surface = Color(0xFFFDF5E6),
    onSurface = Color(0xFF3E2723),
    surfaceVariant = Color(0xFFE6D8CC),
    onSurfaceVariant = Color(0xFF4E342E),
    surfaceTint = Color(0xFF8B4513),
    inverseSurface = Color(0xFF3E2723),
    inversePrimary = Color(0xFFDEB887),
    error = Color(0xFFB00020),
    onError = Color.White,
    errorContainer = Color(0xFFFCDAD7),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF8D6E63),
    outlineVariant = Color(0xFFE6D8CC),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFFF3EAD6),
    surfaceBright = Color(0xFFFFFBF0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF3E1),
    surfaceContainer = Color(0xFFF8F0DE),
    surfaceContainerHigh = Color(0xFFF3EBD9),
    surfaceContainerHighest = Color(0xFFEEE4D0),
)

val DarkSepiaScheme = darkColorScheme(
    primary = Color(0xFFDEB887),
    onPrimary = Color(0xFF3E2723),
    primaryContainer = Color(0xFF8B4513),
    onPrimaryContainer = Color(0xFFFFF8DC),
    secondary = Color(0xFFFFE4B5),
    onSecondary = Color(0xFF3E2723),
    secondaryContainer = Color(0xFFD2691E),
    onSecondaryContainer = Color(0xFFFFF8DC),
    tertiary = Color(0xFFFAF0E6),
    onTertiary = Color(0xFF3E2723),
    tertiaryContainer = Color(0xFFCD853F),
    onTertiaryContainer = Color(0xFFFFF8DC),
    background = Color(0xFF3E2723),
    onBackground = Color(0xFFFDF5E6),
    surface = Color(0xFF3E2723),
    onSurface = Color(0xFFFDF5E6),
    surfaceVariant = Color(0xFF4E342E),
    onSurfaceVariant = Color(0xFFE6D8CC),
    surfaceTint = Color(0xFFDEB887),
    inverseSurface = Color(0xFFFDF5E6),
    inversePrimary = Color(0xFF8B4513),
    error = Color(0xFFCF6679),
    onError = Color.Black,
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA1887F),
    outlineVariant = Color(0xFF4E342E),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFF2C1B14),
    surfaceBright = Color(0xFF52402F),
    surfaceContainerLowest = Color(0xFF23150F),
    surfaceContainerLow = Color(0xFF372318),
    surfaceContainer = Color(0xFF3E2723),
    surfaceContainerHigh = Color(0xFF4A3128),
    surfaceContainerHighest = Color(0xFF56392F),
)
// endregion

// region — Grey / "Twilight" (cool neutral, comfortable low-glare Chrome)
val LightGreyScheme = lightColorScheme(
    primary = Color(0xFF263238),
    onPrimary = Color(0xFFECEFF1),
    primaryContainer = Color(0xFF455A64),
    onPrimaryContainer = Color(0xFFECEFF1),
    secondary = Color(0xFF37474F),
    onSecondary = Color(0xFFECEFF1),
    secondaryContainer = Color(0xFF546E7A),
    onSecondaryContainer = Color(0xFFECEFF1),
    tertiary = Color(0xFF78909C),
    onTertiary = Color(0xFF102027),
    tertiaryContainer = Color(0xFFCFD8DC),
    onTertiaryContainer = Color(0xFF263238),
    background = Color(0xFFECEFF1),
    onBackground = Color(0xFF263238),
    surface = Color(0xFFECEFF1),
    onSurface = Color(0xFF263238),
    surfaceVariant = Color(0xFFB0BEC5),
    onSurfaceVariant = Color(0xFF37474F),
    surfaceTint = Color(0xFF263238),
    inverseSurface = Color(0xFF263238),
    inversePrimary = Color(0xFFB0BEC5),
    error = Color(0xFFB00020),
    onError = Color.White,
    errorContainer = Color(0xFFFCDAD7),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF78909C),
    outlineVariant = Color(0xFFB0BEC5),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFFDDE2E5),
    surfaceBright = Color(0xFFF9FBFC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F5F7),
    surfaceContainer = Color(0xFFEDF0F2),
    surfaceContainerHigh = Color(0xFFE7EAEC),
    surfaceContainerHighest = Color(0xFFE1E5E7),
)

val DarkGreyScheme = darkColorScheme(
    primary = Color(0xFF90A4AE),
    onPrimary = Color(0xFF102027),
    primaryContainer = Color(0xFF455A64),
    onPrimaryContainer = Color(0xFFCFD8DC),
    secondary = Color(0xFF90A4AE),
    onSecondary = Color(0xFF102027),
    secondaryContainer = Color(0xFF546E7A),
    onSecondaryContainer = Color(0xFFECEFF1),
    tertiary = Color(0xFFB0BEC5),
    onTertiary = Color(0xFF263238),
    tertiaryContainer = Color(0xFF37474F),
    onTertiaryContainer = Color(0xFFECEFF1),
    background = Color(0xFF102027),
    onBackground = Color(0xFFCFD8DC),
    surface = Color(0xFF102027),
    onSurface = Color(0xFFCFD8DC),
    surfaceVariant = Color(0xFF37474F),
    onSurfaceVariant = Color(0xFFB0BEC5),
    surfaceTint = Color(0xFF90A4AE),
    inverseSurface = Color(0xFFECEFF1),
    inversePrimary = Color(0xFF263238),
    error = Color(0xFFCF6679),
    onError = Color.Black,
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF78909C),
    outlineVariant = Color(0xFF37474F),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFF0B151B),
    surfaceBright = Color(0xFF2E3D46),
    surfaceContainerLowest = Color(0xFF060F13),
    surfaceContainerLow = Color(0xFF0E1C23),
    surfaceContainer = Color(0xFF102027),
    surfaceContainerHigh = Color(0xFF1B2A31),
    surfaceContainerHighest = Color(0xFF23333B),
)
// endregion

// region — Parchment (antique book feel). Hand-tuned warm background preserved.
val LightParchmentScheme = lightColorScheme(
    primary = Color(0xFF6D4C41),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7CCC8),
    onPrimaryContainer = Color(0xFF3E2723),
    secondary = Color(0xFF8D6E63),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFEBE9),
    onSecondaryContainer = Color(0xFF3E2723),
    tertiary = Color(0xFFBCAAA4),
    onTertiary = Color(0xFF3E2723),
    tertiaryContainer = Color(0xFFF5F5F5),
    onTertiaryContainer = Color(0xFF3E2723),
    background = Color(0xFFFFFBE6),
    onBackground = Color(0xFF3E2723),
    surface = Color(0xFFFFFBE6),
    onSurface = Color(0xFF3E2723),
    surfaceVariant = Color(0xFFF0E8D9),
    onSurfaceVariant = Color(0xFF4E342E),
    surfaceTint = Color(0xFF6D4C41),
    inverseSurface = Color(0xFF3E2723),
    inversePrimary = Color(0xFFD7CCC8),
    error = Color(0xFFB00020),
    onError = Color.White,
    errorContainer = Color(0xFFFCDAD7),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF8D6E63),
    outlineVariant = Color(0xFFF0E8D9),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFFF5EFCE),
    surfaceBright = Color(0xFFFFFFF6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF8E1),
    surfaceContainer = Color(0xFFFAF5D8),
    surfaceContainerHigh = Color(0xFFF4EFCB),
    surfaceContainerHighest = Color(0xFFEEE8BD),
)

val DarkParchmentScheme = darkColorScheme(
    primary = Color(0xFFD7CCC8),
    onPrimary = Color(0xFF3E2723),
    primaryContainer = Color(0xFF6D4C41),
    onPrimaryContainer = Color(0xFFFFFBE6),
    secondary = Color(0xFFEFEBE9),
    onSecondary = Color(0xFF3E2723),
    secondaryContainer = Color(0xFF8D6E63),
    onSecondaryContainer = Color(0xFFFFFBE6),
    tertiary = Color(0xFFF5F5F5),
    onTertiary = Color(0xFF3E2723),
    tertiaryContainer = Color(0xFFBCAAA4),
    onTertiaryContainer = Color(0xFFFFFBE6),
    background = Color(0xFF362F2D),
    onBackground = Color(0xFFFFFBE6),
    surface = Color(0xFF362F2D),
    onSurface = Color(0xFFFFFBE6),
    surfaceVariant = Color(0xFF4E342E),
    onSurfaceVariant = Color(0xFFF0E8D9),
    surfaceTint = Color(0xFFD7CCC8),
    inverseSurface = Color(0xFFFFFBE6),
    inversePrimary = Color(0xFF6D4C41),
    error = Color(0xFFCF6679),
    onError = Color.Black,
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA1887F),
    outlineVariant = Color(0xFF4E342E),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFF262120),
    surfaceBright = Color(0xFF47403B),
    surfaceContainerLowest = Color(0xFF1F1A18),
    surfaceContainerLow = Color(0xFF322B29),
    surfaceContainer = Color(0xFF362F2D),
    surfaceContainerHigh = Color(0xFF423A35),
    surfaceContainerHighest = Color(0xFF4D453E),
)
// endregion

/**
 * Linearly interpolate between two [ColorScheme]s by [fraction] (0 → [start], 1 → [stop]).
 *
 * Only the roles actually consumed by the app are interpolated (K11 — avoids the cost of
 * recomputing all 48 roles per animation frame). Roles not listed here keep [start]'s value,
 * which is fine because no UI reads them during a transition.
 *
 * Driven by an `Animatable<Float>` in `ReadTheme` to animate theme switches (P2.3).
 */
fun lerpColorScheme(start: ColorScheme, stop: ColorScheme, fraction: Float): ColorScheme {
    val t = fraction.coerceIn(0f, 1f)
    return start.copy(
        primary = lerp(start.primary, stop.primary, t),
        onPrimary = lerp(start.onPrimary, stop.onPrimary, t),
        primaryContainer = lerp(start.primaryContainer, stop.primaryContainer, t),
        onPrimaryContainer = lerp(start.onPrimaryContainer, stop.onPrimaryContainer, t),
        secondary = lerp(start.secondary, stop.secondary, t),
        onSecondary = lerp(start.onSecondary, stop.onSecondary, t),
        secondaryContainer = lerp(start.secondaryContainer, stop.secondaryContainer, t),
        onSecondaryContainer = lerp(start.onSecondaryContainer, stop.onSecondaryContainer, t),
        tertiary = lerp(start.tertiary, stop.tertiary, t),
        onTertiary = lerp(start.onTertiary, stop.onTertiary, t),
        background = lerp(start.background, stop.background, t),
        onBackground = lerp(start.onBackground, stop.onBackground, t),
        surface = lerp(start.surface, stop.surface, t),
        onSurface = lerp(start.onSurface, stop.onSurface, t),
        surfaceVariant = lerp(start.surfaceVariant, stop.surfaceVariant, t),
        onSurfaceVariant = lerp(start.onSurfaceVariant, stop.onSurfaceVariant, t),
        surfaceTint = lerp(start.surfaceTint, stop.surfaceTint, t),
        surfaceContainerLowest = lerp(start.surfaceContainerLowest, stop.surfaceContainerLowest, t),
        surfaceContainerLow = lerp(start.surfaceContainerLow, stop.surfaceContainerLow, t),
        surfaceContainer = lerp(start.surfaceContainer, stop.surfaceContainer, t),
        surfaceContainerHigh = lerp(start.surfaceContainerHigh, stop.surfaceContainerHigh, t),
        surfaceContainerHighest = lerp(start.surfaceContainerHighest, stop.surfaceContainerHighest, t),
        error = lerp(start.error, stop.error, t),
        onError = lerp(start.onError, stop.onError, t),
        errorContainer = lerp(start.errorContainer, stop.errorContainer, t),
        onErrorContainer = lerp(start.onErrorContainer, stop.onErrorContainer, t),
        outline = lerp(start.outline, stop.outline, t),
        outlineVariant = lerp(start.outlineVariant, stop.outlineVariant, t),
    )
}

/**
 * Refines a Material 3 [ColorScheme] (from dynamic wallpaper extraction or seed generation)
 * so tonal accents are richer and more saturated instead of washed-out pastel tones, while
 * guaranteeing sharp WCAG AA contrast across text/container pairs in Light and Dark mode.
 */
fun enhanceColorSchemeSaturation(scheme: ColorScheme, isDark: Boolean): ColorScheme {
    return if (!isDark) {
        val rawPrimary = boostAccent(
            color = scheme.primary,
            minSat = 0.72f,
            satBoost = 0.58f,
            lightRange = 0.28f..0.42f,
        )
        val primary = ensureLightPrimaryForWhiteInk(rawPrimary, scheme.onPrimary)
        val onPrimary = ensureContrast(scheme.onPrimary, primary, minRatio = 4.5f)

        val primaryContainer = boostAccent(
            color = scheme.primaryContainer,
            minSat = 0.62f,
            satBoost = 0.52f,
            lightRange = 0.84f..0.90f,
        )
        val onPrimaryContainer = ensureContrast(
            fg = boostAccent(scheme.onPrimaryContainer, minSat = 0.65f, satBoost = 0.40f, lightRange = 0.10f..0.22f),
            bg = primaryContainer,
            minRatio = 4.5f,
            preferLighter = false,
        )

        val secondary = boostAccent(
            color = scheme.secondary,
            minSat = 0.54f,
            satBoost = 0.50f,
            lightRange = 0.30f..0.42f,
        )
        val onSecondary = ensureContrast(scheme.onSecondary, secondary, minRatio = 4.5f)
        val secondaryContainer = boostAccent(
            color = scheme.secondaryContainer,
            minSat = 0.48f,
            satBoost = 0.48f,
            lightRange = 0.85f..0.91f,
        )
        val onSecondaryContainer = ensureContrast(
            fg = boostAccent(scheme.onSecondaryContainer, minSat = 0.55f, satBoost = 0.40f, lightRange = 0.10f..0.22f),
            bg = secondaryContainer,
            minRatio = 4.5f,
            preferLighter = false,
        )

        val tertiary = boostAccent(
            color = scheme.tertiary,
            minSat = 0.62f,
            satBoost = 0.52f,
            lightRange = 0.30f..0.43f,
        )
        val onTertiary = ensureContrast(scheme.onTertiary, tertiary, minRatio = 4.5f)
        val tertiaryContainer = boostAccent(
            color = scheme.tertiaryContainer,
            minSat = 0.54f,
            satBoost = 0.48f,
            lightRange = 0.85f..0.91f,
        )
        val onTertiaryContainer = ensureContrast(
            fg = boostAccent(scheme.onTertiaryContainer, minSat = 0.55f, satBoost = 0.40f, lightRange = 0.10f..0.22f),
            bg = tertiaryContainer,
            minRatio = 4.5f,
            preferLighter = false,
        )

        val onSurface = ensureContrast(scheme.onSurface, scheme.surface, minRatio = 7.0f, preferLighter = false)
        val onBackground = ensureContrast(scheme.onBackground, scheme.background, minRatio = 7.0f, preferLighter = false)
        val onSurfaceVariant = ensureContrast(
            scheme.onSurfaceVariant,
            scheme.surfaceContainerHigh,
            minRatio = 4.5f,
            preferLighter = false,
        )

        scheme.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            onSurface = onSurface,
            onBackground = onBackground,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
        )
    } else {
        val primary = boostAccent(
            color = scheme.primary,
            minSat = 0.78f,
            satBoost = 0.62f,
            lightRange = 0.64f..0.75f,
        )
        val onPrimary = ensureContrast(
            fg = boostAccent(scheme.onPrimary, minSat = 0.55f, satBoost = 0.35f, lightRange = 0.06f..0.15f),
            bg = primary,
            minRatio = 4.5f,
            preferLighter = false,
        )

        val primaryContainer = boostAccent(
            color = scheme.primaryContainer,
            minSat = 0.68f,
            satBoost = 0.55f,
            lightRange = 0.24f..0.34f,
        )
        val onPrimaryContainer = ensureContrast(
            fg = boostAccent(scheme.onPrimaryContainer, minSat = 0.55f, satBoost = 0.30f, lightRange = 0.90f..0.96f),
            bg = primaryContainer,
            minRatio = 4.5f,
            preferLighter = true,
        )

        val secondary = boostAccent(
            color = scheme.secondary,
            minSat = 0.56f,
            satBoost = 0.50f,
            lightRange = 0.64f..0.75f,
        )
        val onSecondary = ensureContrast(scheme.onSecondary, secondary, minRatio = 4.5f, preferLighter = false)
        val secondaryContainer = boostAccent(
            color = scheme.secondaryContainer,
            minSat = 0.52f,
            satBoost = 0.48f,
            lightRange = 0.22f..0.32f,
        )
        val onSecondaryContainer = ensureContrast(
            fg = boostAccent(scheme.onSecondaryContainer, minSat = 0.45f, satBoost = 0.30f, lightRange = 0.88f..0.95f),
            bg = secondaryContainer,
            minRatio = 4.5f,
            preferLighter = true,
        )

        val tertiary = boostAccent(
            color = scheme.tertiary,
            minSat = 0.66f,
            satBoost = 0.54f,
            lightRange = 0.64f..0.75f,
        )
        val onTertiary = ensureContrast(scheme.onTertiary, tertiary, minRatio = 4.5f, preferLighter = false)
        val tertiaryContainer = boostAccent(
            color = scheme.tertiaryContainer,
            minSat = 0.56f,
            satBoost = 0.48f,
            lightRange = 0.22f..0.32f,
        )
        val onTertiaryContainer = ensureContrast(
            fg = boostAccent(scheme.onTertiaryContainer, minSat = 0.45f, satBoost = 0.30f, lightRange = 0.88f..0.95f),
            bg = tertiaryContainer,
            minRatio = 4.5f,
            preferLighter = true,
        )

        val onSurface = ensureContrast(scheme.onSurface, scheme.surface, minRatio = 7.0f, preferLighter = true)
        val onBackground = ensureContrast(scheme.onBackground, scheme.background, minRatio = 7.0f, preferLighter = true)
        val onSurfaceVariant = ensureContrast(
            scheme.onSurfaceVariant,
            scheme.surfaceContainerHigh,
            minRatio = 4.5f,
            preferLighter = true,
        )

        scheme.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            onSurface = onSurface,
            onBackground = onBackground,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
        )
    }
}

private fun boostAccent(
    color: Color,
    minSat: Float,
    satBoost: Float,
    lightRange: ClosedFloatingPointRange<Float>,
): Color {
    val hsl = rgbToHsl(color)
    // Preserve near-achromatic colors (e.g., Monochrome or grayscale wallpapers)
    if (hsl[1] < 0.08f) return color
    val boostedSat = (hsl[1] + satBoost * (1f - hsl[1])).coerceIn(minSat, 0.95f)
    val clampedLight = hsl[2].coerceIn(lightRange.start, lightRange.endInclusive)
    return hslToColor(hsl[0], boostedSat, clampedLight, color.alpha)
}

private fun ensureLightPrimaryForWhiteInk(primary: Color, onPrimary: Color): Color {
    if (luminance(onPrimary) < 0.5f) return primary
    if (contrastRatio(primary, Color.White) >= 4.6f) return primary
    val hsl = rgbToHsl(primary)
    var low = 0.14f
    var high = hsl[2]
    var best = primary
    repeat(14) {
        val mid = (low + high) / 2f
        val candidate = hslToColor(hsl[0], hsl[1], mid, primary.alpha)
        if (contrastRatio(candidate, Color.White) >= 4.6f) {
            best = candidate
            low = mid
        } else {
            high = mid
        }
    }
    return best
}

private fun ensureContrast(
    fg: Color,
    bg: Color,
    minRatio: Float,
    preferLighter: Boolean? = null,
): Color {
    if (contrastRatio(fg, bg) >= minRatio) return fg
    val hsl = rgbToHsl(fg)
    val bgLum = luminance(bg)
    val goLighter = preferLighter ?: (bgLum < 0.18f)

    var low = if (goLighter) hsl[2] else 0f
    var high = if (goLighter) 1f else hsl[2]
    var best: Color? = null

    repeat(16) {
        val mid = (low + high) / 2f
        val candidate = hslToColor(hsl[0], hsl[1], mid, fg.alpha)
        if (contrastRatio(candidate, bg) >= minRatio) {
            best = candidate
            if (goLighter) high = mid else low = mid
        } else {
            if (goLighter) low = mid else high = mid
        }
    }
    if (best != null) return best!!

    val extreme = hslToColor(hsl[0], hsl[1], if (goLighter) 1f else 0f, fg.alpha)
    if (contrastRatio(extreme, bg) >= minRatio) return extreme
    return if (contrastRatio(Color.White, bg) >= contrastRatio(Color.Black, bg)) Color.White else Color.Black
}

private fun contrastRatio(fg: Color, bg: Color): Float {
    val l1 = luminance(fg)
    val l2 = luminance(bg)
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun rgbToHsl(color: Color): FloatArray {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val l = (max + min) / 2f
    if (d == 0f) return floatArrayOf(0f, 0f, l)

    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    var h = when (max) {
        r -> (g - b) / d + (if (g < b) 6f else 0f)
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    }
    h *= 60f
    return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(h: Float, s: Float, l: Float, alpha: Float = 1f): Color {
    if (s <= 0f) {
        val v = l.coerceIn(0f, 1f)
        return Color(v, v, v, alpha)
    }
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    val hk = (h % 360f + 360f) % 360f / 360f
    val r = hueToRgb(p, q, hk + 1f / 3f)
    val g = hueToRgb(p, q, hk)
    val b = hueToRgb(p, q, hk - 1f / 3f)
    return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), alpha)
}

private fun hueToRgb(p: Float, q: Float, tRaw: Float): Float {
    var t = tRaw
    if (t < 0f) t += 1f
    if (t > 1f) t -= 1f
    return when {
        t < 1f / 6f -> p + (q - p) * 6f * t
        t < 1f / 2f -> q
        t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
        else -> p
    }
}

/** WCAG-style relative luminance of a color, in 0..1. Used to pick system-bar icon appearance. */
fun luminance(color: Color): Float {
    val r = channelLinear(color.red)
    val g = channelLinear(color.green)
    val b = channelLinear(color.blue)
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
}

private fun channelLinear(c: Float): Float {
    val d = c.toDouble()
    val linear = if (d <= 0.03928) d / 12.92 else Math.pow((d + 0.055) / 1.055, 2.4)
    return linear.toFloat()
}
