package com.khaledhassan.joseph.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.khaledhassan.joseph.language.Language

/**
 * The app's colours, in one place.
 *
 * WHAT THE USER ASKED FOR (2026-12-01). In the mode that follows the phone,
 * Material You's colours taken from the phone's wallpaper, light or dark, as
 * a professional app takes them. Any dark the app draws - his own Dark, or
 * the phone's while following it - on true black, AMOLED black, not the dark
 * blue-grey this file used to hold. A chosen Light on white, with a light
 * emerald for the components, buttons and controls. A chosen Dark on that
 * same black, with the same emerald. The wallpaper's colours are the phone's,
 * so they belong to the mode that follows the phone and to no other: a chosen
 * Light or Dark is the app's own colours, the same on every phone.
 *
 * ONE SCHEME, THREE LOOKS. The looks keep what makes them looks - their type,
 * their shapes and their own pieces: Deck's face and its LCD, Multitrack's
 * lanes and its LEDs, Memo's record button (LookColors.kt). The scheme under
 * all three is this one, so a button, a switch or a chip is the app's colour
 * whichever look is on.
 *
 * EMERALD IS THE ICON'S OWN GREEN. #22B96D is the disc in values/colors.xml
 * and #3FDC8A the microphone in values-night, so the app's one accent is the
 * colour its launcher icon already wears. The light green carries a dark ink
 * rather than white: white on #22B96D is 2.5:1 and would have failed every
 * button label in the app, where #00291A on it is 6.2:1. #3FDC8A carries
 * #052E16 at 8.4:1.
 *
 * WHAT WAS WRONG BEFORE. Both activities called MaterialTheme with
 * lightColorScheme() or darkColorScheme() and nothing else, which is not "no
 * theme" - it is Material 3's REFERENCE theme, the violet one every
 * screenshot in the spec uses. It was defined twice, too: two activities, two
 * copies, and a change to one silently not applying to the other. The blue
 * scheme that replaced it, and a scheme per look after that, are gone with
 * this one scheme, from the rules above.
 *
 * The error role stays the icon's coral, in both modes and every look: red is
 * the one colour that must not be the theme's, or a delete stops reading as a
 * delete. Same hue throughout, only the tone shifting for contrast.
 */

// LIGHT: WHITE UNDER IT, EMERALD ON WHAT IS TOUCHED.
private val LightPrimary = Color(0xFF22B96D)
private val LightOnPrimary = Color(0xFF00291A)
private val LightPrimaryContainer = Color(0xFFA9F0C6)
private val LightOnPrimaryContainer = Color(0xFF00210F)
private val LightSecondary = Color(0xFF43655A)
private val LightOnSecondary = Color(0xFFFFFFFF)
private val LightSecondaryContainer = Color(0xFFC8E8D8)
private val LightOnSecondaryContainer = Color(0xFF082018)
private val LightTertiary = Color(0xFF00696B)
private val LightOnTertiary = Color(0xFFFFFFFF)
private val LightTertiaryContainer = Color(0xFF6FF6F8)
private val LightOnTertiaryContainer = Color(0xFF002020)
private val LightError = Color(0xFFBE3A2D)
private val LightOnError = Color(0xFFFFFFFF)
private val LightErrorContainer = Color(0xFFFBDAD4)
private val LightOnErrorContainer = Color(0xFF43110A)
private val LightBackground = Color(0xFFFFFFFF)
private val LightOnBackground = Color(0xFF141414)
private val LightSurface = Color(0xFFFFFFFF)
private val LightOnSurface = Color(0xFF141414)
private val LightSurfaceVariant = Color(0xFFE2E7E2)
private val LightOnSurfaceVariant = Color(0xFF414942)
private val LightOutline = Color(0xFF6F776F)
private val LightOutlineVariant = Color(0xFFC1C9C2)

// DARK: TRUE BLACK UNDER IT, THE SAME EMERALD, LIT.
//
// Every surface role is black or a step off it. On an OLED panel a #000000
// surface is the pixel switched off, which is what "AMOLED black" means: the
// app is not a very dark grey pretending, and no blue-grey tint is left in a
// shadow or a divider. The steps between the container roles are kept small
// and equal so a card still reads as a card, without lighting the panel up.
private val DarkPrimary = Color(0xFF3FDC8A)
private val DarkOnPrimary = Color(0xFF052E16)
private val DarkPrimaryContainer = Color(0xFF00522F)
private val DarkOnPrimaryContainer = Color(0xFFA9F0C6)
private val DarkSecondary = Color(0xFFB2CCBD)
private val DarkOnSecondary = Color(0xFF1E3527)
private val DarkSecondaryContainer = Color(0xFF334C3D)
private val DarkOnSecondaryContainer = Color(0xFFCEE9D9)
private val DarkTertiary = Color(0xFF4CD9DB)
private val DarkOnTertiary = Color(0xFF003737)
private val DarkTertiaryContainer = Color(0xFF004F51)
private val DarkOnTertiaryContainer = Color(0xFF6FF6F8)
private val DarkError = Color(0xFFFF7A6B)
private val DarkOnError = Color(0xFF5F160C)
private val DarkErrorContainer = Color(0xFF7C2E22)
private val DarkOnErrorContainer = Color(0xFFFFDBD3)
private val DarkBackground = Color(0xFF000000)
private val DarkOnBackground = Color(0xFFE6E6E6)
private val DarkSurface = Color(0xFF000000)
private val DarkOnSurface = Color(0xFFE6E6E6)
private val DarkSurfaceVariant = Color(0xFF1A1D1B)
private val DarkOnSurfaceVariant = Color(0xFFC3C9C4)
private val DarkOutline = Color(0xFF8B948C)
private val DarkOutlineVariant = Color(0xFF2A2F2B)

private val BrandLightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    inversePrimary = DarkPrimary,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceTint = LightPrimary,
    inverseSurface = Color(0xFF2E312F),
    inverseOnSurface = Color(0xFFF0F1EE),
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDDE3DE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9F7),
    surfaceContainer = Color(0xFFF1F4F1),
    surfaceContainerHigh = Color(0xFFEBEEEA),
    surfaceContainerHighest = Color(0xFFE5E8E4),
    // The fixed roles are the same in both modes by Material's design: a
    // colour that must not change with the theme. Left at their defaults
    // they are the reference violet, which is how a stray one shows up
    // purple in an app that has no purple in it.
    primaryFixed = Color(0xFFA9F0C6),
    primaryFixedDim = Color(0xFF6FDD9F),
    onPrimaryFixed = Color(0xFF00210F),
    onPrimaryFixedVariant = Color(0xFF00522F),
    secondaryFixed = Color(0xFFC8E8D8),
    secondaryFixedDim = Color(0xFFA9CCBB),
    onSecondaryFixed = Color(0xFF082018),
    onSecondaryFixedVariant = Color(0xFF2C4A3D),
    tertiaryFixed = Color(0xFF6FF6F8),
    tertiaryFixedDim = Color(0xFF4CD9DB),
    onTertiaryFixed = Color(0xFF002020),
    onTertiaryFixedVariant = Color(0xFF004F51),
)

private val BrandDarkScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    inversePrimary = Color(0xFF14603C),
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = DarkPrimary,
    inverseSurface = Color(0xFFE2E3DE),
    inverseOnSurface = Color(0xFF2E312F),
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF262926),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121412),
    surfaceContainerHigh = Color(0xFF1A1C1A),
    surfaceContainerHighest = Color(0xFF222422),
    primaryFixed = Color(0xFFA9F0C6),
    primaryFixedDim = Color(0xFF6FDD9F),
    onPrimaryFixed = Color(0xFF00210F),
    onPrimaryFixedVariant = Color(0xFF00522F),
    secondaryFixed = Color(0xFFC8E8D8),
    secondaryFixedDim = Color(0xFFA9CCBB),
    onSecondaryFixed = Color(0xFF082018),
    onSecondaryFixedVariant = Color(0xFF2C4A3D),
    tertiaryFixed = Color(0xFF6FF6F8),
    tertiaryFixedDim = Color(0xFF4CD9DB),
    onTertiaryFixed = Color(0xFF002020),
    onTertiaryFixedVariant = Color(0xFF004F51),
)

/**
 * The true black the app stands on whenever it is drawn dark.
 *
 * A palette taken from a wallpaper brings its own surfaces: a very dark grey
 * with the wallpaper's hue in it, which is the blue-grey the user saw and
 * asked away. Following the phone keeps the wallpaper's colours - that is
 * what "Material You" is - but not its surfaces: every surface role is put on
 * black, and the wallpaper's hue stays in the primary, secondary and tertiary
 * where it is the app's accent rather than its background.
 */
private fun ColorScheme.onTrueBlack(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF262926),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121412),
    surfaceContainerHigh = Color(0xFF1A1C1A),
    surfaceContainerHighest = Color(0xFF222422),
)

object JemRecColors {

    /**
     * The record red, which Memo's record button is lit in. Once the launcher
     * icon's colour, now its own thing: the icon is black and green and does
     * not use it. Kept as a fixed value, NOT taken from the scheme, because a
     * record light has to read as red whatever the theme.
     */
    val iconRecord: Color = Color(0xFFE8564B)

    /** Starts playback. */
    val play: Color
        @Composable @ReadOnlyComposable get() = if (LocalDark.current) Color(0xFF6FDF9B) else Color(0xFF14713C)

    /** A call with a favourite contact - the gold star convention used
     *  everywhere for favourites, a touch lighter on dark for contrast. */
    val favorite: Color
        @Composable @ReadOnlyComposable get() = if (LocalDark.current) Color(0xFFFFCA28) else Color(0xFFF9A825)

    /**
     * The favourite star on a SELECTED filter chip.
     *
     * A selected chip's pill is `secondary`, which is a LIGHT tone in dark
     * theme - and the bright gold above washed out against it, pale on pale. So
     * on dark theme the selected star is a deeper amber that stands off the pale
     * pill while still reading as gold. Light theme needs none of this: there
     * the selected pill is dark, so the bright gold is kept.
     */
    val favoriteSelected: Color
        @Composable @ReadOnlyComposable get() = if (LocalDark.current) Color(0xFF7A5900) else Color(0xFFF9A825)

    /**
     * The green of a joined recording's badge.
     *
     * The user asked for a green badge by name (2026-12-08), and it has to
     * read as green under every theme - a Material You wallpaper can turn
     * primary into anything - because it says what a file IS, not what the
     * theme happens to be. Filled and dark-inked on light, lit and dark-inked
     * on dark, so the word stays legible at 200% text.
     */
    val merged: Color
        @Composable @ReadOnlyComposable get() = if (LocalDark.current) Color(0xFF6FDF9B) else Color(0xFF1F8A50)

    /** The word on [merged]: near-black on both, where the fill is a green. */
    val onMerged: Color
        @Composable @ReadOnlyComposable get() = if (LocalDark.current) Color(0xFF06280F) else Color(0xFFFFFFFF)

    /**
     * Deletes a recording - to Recently deleted, since the trash; still the
     * destructive colour.
     *
     * Just the scheme's `error` now that error is the icon's coral rather than
     * Material's crimson - so delete, the record mark and the destructive button
     * are all one red. Kept as a name so call sites read "delete", not "error",
     * where deletion is what they mean.
     */
    val delete: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error
}

/** Whether the app is drawn dark: the phone's mode, or the user's own choice
 *  (LightDark). Read this, never isSystemInDarkTheme(), which only knows the
 *  phone's. */
val LocalDark = staticCompositionLocalOf { false }

/** Which look is on, for the pieces each look draws its own way. */
val LocalLook = staticCompositionLocalOf { Look.MEMO }

/**
 * The look and light or dark the app is drawn in, as chosen: what Settings
 * and its Theme screen say is picked. Read from the theme, so what they say
 * is what is drawn. A copy kept in the screen's state said Memo and System
 * until the first refresh was done - seconds, with the recorder down - over
 * an app in Deck.
 */
val LocalLookChoice = staticCompositionLocalOf { LookChoice() }

/**
 * The scheme the app is drawn in: the rules at the top of this file, as the
 * user set them.
 *
 * Following the phone takes the phone's own palette - Android's dynamic
 * colours, read from the wallpaper (dynamicLightColorScheme and
 * dynamicDarkColorScheme, API 31 and later, which is the minimum here) - so
 * the app wears the phone's colours as the system apps beside it do, and a
 * new wallpaper repaints it. Dark from a wallpaper is still put on true
 * black (onTrueBlack): the wallpaper gives the accent, not the background.
 *
 * A chosen Light or Dark is the app's own colours and nothing of the
 * wallpaper's, the same on every phone: white or true black, and the icon's
 * emerald.
 */
@Composable
internal fun schemeFor(choice: LookChoice, dark: Boolean): ColorScheme = when (choice.lightDark) {
    LightDark.PHONE -> {
        val context = LocalContext.current
        if (dark) dynamicDarkColorScheme(context).onTrueBlack() else dynamicLightColorScheme(context)
    }
    LightDark.LIGHT -> BrandLightScheme
    LightDark.DARK -> BrandDarkScheme
}

/**
 * Each look's type for everything drawn in Material's styles - the screens
 * past Settings' list, the dialogs and sheets, chips, buttons, the empty
 * lists - as its own pieces have it: Memo the phone's; Deck engraved, Share
 * Tech Mono, as its keys' legends and its LCD's small print are (Doto stays
 * the LCD's word alone); Multitrack Space Grotesk for names and titles and
 * JetBrains Mono for the rest, as its lanes and its Settings rows are. Until
 * 2026-10-23 only each look's own pieces had its type, and whatever used
 * Material's styles was in the phone's font in every look: the user found
 * Deck's names and its Recordings and Calls keys in it.
 */
internal fun typographyFor(look: Look, arabic: Boolean = false): Typography = if (arabic) {
    // None of the looks' faces has Arabic letters: in Arabic every look
    // reads in Cairo, and the look still shows in its colours and shapes.
    Typography().inFamilies(names = LookFonts.arabic, rest = LookFonts.arabic)
} else when (look) {
    Look.MEMO -> Typography()
    // No letter spacing added: Material's suits a proportional face, and on a
    // mono one, every letter already as wide as an m, it spread names out
    // ("O l i v i a") and put "Exact call tracking" on two lines. Deck's own
    // styles never added any.
    Look.DECK -> Typography().inFamilies(names = LookFonts.engraved, rest = LookFonts.engraved, spacing = 0.sp)
    Look.MULTITRACK -> Typography().inFamilies(names = LookFonts.grotesk, rest = LookFonts.mono)
}

/** Each look's monospace, for what is set as code - the Diagnostics log, a
 *  file name's example: the phone's in Memo, Deck's engraved face,
 *  Multitrack's readouts' face. It was the phone's in every look. */
@Composable
@ReadOnlyComposable
internal fun lookMono(): FontFamily = when (LocalLook.current) {
    Look.MEMO -> FontFamily.Monospace
    Look.DECK -> LookFonts.engraved
    Look.MULTITRACK -> LookFonts.mono
}

/** [names] for the display, headline and title styles and bodyLarge - what
 *  names a thing; [rest] for the smaller body and the label styles - what
 *  is said about it, and the buttons'. By role: Material's titleSmall and
 *  labelLarge are the same style, so telling them apart by their values
 *  would put the buttons in the names' type. */
private fun Typography.inFamilies(names: FontFamily, rest: FontFamily, spacing: TextUnit = TextUnit.Unspecified): Typography {
    fun TextStyle.set(family: FontFamily) = copy(fontFamily = family, letterSpacing = if (spacing.isSpecified) spacing else letterSpacing)
    return Typography(
        displayLarge = displayLarge.set(names),
        displayMedium = displayMedium.set(names),
        displaySmall = displaySmall.set(names),
        headlineLarge = headlineLarge.set(names),
        headlineMedium = headlineMedium.set(names),
        headlineSmall = headlineSmall.set(names),
        titleLarge = titleLarge.set(names),
        titleMedium = titleMedium.set(names),
        titleSmall = titleSmall.set(names),
        bodyLarge = bodyLarge.set(names),
        bodyMedium = bodyMedium.set(rest),
        bodySmall = bodySmall.set(rest),
        labelLarge = labelLarge.set(rest),
        labelMedium = labelMedium.set(rest),
        labelSmall = labelSmall.set(rest),
    )
}

@Composable
fun JemRecTheme(choice: LookChoice = LookChoice(), content: @Composable () -> Unit) {
    // Worked out here as well as told to Android (Looks): with the phone's
    // mode isSystemInDarkTheme() is right, and with the user's own it is right
    // too once Android has applied it - this is what makes it right before.
    val dark = when (choice.lightDark) {
        LightDark.PHONE -> isSystemInDarkTheme()
        LightDark.LIGHT -> false
        LightDark.DARK -> true
    }
    CompositionLocalProvider(LocalDark provides dark, LocalLook provides choice.look, LocalLookChoice provides choice) {
        val arabic = Language.isArabic(LocalContext.current)
        MaterialTheme(
            colorScheme = schemeFor(choice, dark),
            typography = typographyFor(choice.look, arabic),
            content = content,
        )
    }
}
