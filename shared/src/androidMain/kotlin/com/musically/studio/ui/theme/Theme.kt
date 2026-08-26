/*
 * Copyright 2020 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.musically.studio.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.musically.studio.ui.theme.JetcasterShapes
import com.musically.studio.ui.theme.JetcasterTypography
import com.musically.studio.ui.theme.backgroundDark
import com.musically.studio.ui.theme.backgroundDarkHighContrast
import com.musically.studio.ui.theme.backgroundDarkMediumContrast
import com.musically.studio.ui.theme.backgroundLight
import com.musically.studio.ui.theme.backgroundLightHighContrast
import com.musically.studio.ui.theme.backgroundLightMediumContrast
import com.musically.studio.ui.theme.errorContainerDark
import com.musically.studio.ui.theme.errorContainerDarkHighContrast
import com.musically.studio.ui.theme.errorContainerDarkMediumContrast
import com.musically.studio.ui.theme.errorContainerLight
import com.musically.studio.ui.theme.errorContainerLightHighContrast
import com.musically.studio.ui.theme.errorContainerLightMediumContrast
import com.musically.studio.ui.theme.errorDark
import com.musically.studio.ui.theme.errorDarkHighContrast
import com.musically.studio.ui.theme.errorDarkMediumContrast
import com.musically.studio.ui.theme.errorLight
import com.musically.studio.ui.theme.errorLightHighContrast
import com.musically.studio.ui.theme.errorLightMediumContrast
import com.musically.studio.ui.theme.inverseOnSurfaceDark
import com.musically.studio.ui.theme.inverseOnSurfaceDarkHighContrast
import com.musically.studio.ui.theme.inverseOnSurfaceDarkMediumContrast
import com.musically.studio.ui.theme.inverseOnSurfaceLight
import com.musically.studio.ui.theme.inverseOnSurfaceLightHighContrast
import com.musically.studio.ui.theme.inverseOnSurfaceLightMediumContrast
import com.musically.studio.ui.theme.inversePrimaryDark
import com.musically.studio.ui.theme.inversePrimaryDarkHighContrast
import com.musically.studio.ui.theme.inversePrimaryDarkMediumContrast
import com.musically.studio.ui.theme.inversePrimaryLight
import com.musically.studio.ui.theme.inversePrimaryLightHighContrast
import com.musically.studio.ui.theme.inversePrimaryLightMediumContrast
import com.musically.studio.ui.theme.inverseSurfaceDark
import com.musically.studio.ui.theme.inverseSurfaceDarkHighContrast
import com.musically.studio.ui.theme.inverseSurfaceDarkMediumContrast
import com.musically.studio.ui.theme.inverseSurfaceLight
import com.musically.studio.ui.theme.inverseSurfaceLightHighContrast
import com.musically.studio.ui.theme.inverseSurfaceLightMediumContrast
import com.musically.studio.ui.theme.onBackgroundDark
import com.musically.studio.ui.theme.onBackgroundDarkHighContrast
import com.musically.studio.ui.theme.onBackgroundDarkMediumContrast
import com.musically.studio.ui.theme.onBackgroundLight
import com.musically.studio.ui.theme.onBackgroundLightHighContrast
import com.musically.studio.ui.theme.onBackgroundLightMediumContrast
import com.musically.studio.ui.theme.onErrorContainerDark
import com.musically.studio.ui.theme.onErrorContainerDarkHighContrast
import com.musically.studio.ui.theme.onErrorContainerDarkMediumContrast
import com.musically.studio.ui.theme.onErrorContainerLight
import com.musically.studio.ui.theme.onErrorContainerLightHighContrast
import com.musically.studio.ui.theme.onErrorContainerLightMediumContrast
import com.musically.studio.ui.theme.onErrorDark
import com.musically.studio.ui.theme.onErrorDarkHighContrast
import com.musically.studio.ui.theme.onErrorDarkMediumContrast
import com.musically.studio.ui.theme.onErrorLight
import com.musically.studio.ui.theme.onErrorLightHighContrast
import com.musically.studio.ui.theme.onErrorLightMediumContrast
import com.musically.studio.ui.theme.onPrimaryContainerDark
import com.musically.studio.ui.theme.onPrimaryContainerDarkHighContrast
import com.musically.studio.ui.theme.onPrimaryContainerDarkMediumContrast
import com.musically.studio.ui.theme.onPrimaryContainerLight
import com.musically.studio.ui.theme.onPrimaryContainerLightHighContrast
import com.musically.studio.ui.theme.onPrimaryContainerLightMediumContrast
import com.musically.studio.ui.theme.onPrimaryDark
import com.musically.studio.ui.theme.onPrimaryDarkHighContrast
import com.musically.studio.ui.theme.onPrimaryDarkMediumContrast
import com.musically.studio.ui.theme.onPrimaryLight
import com.musically.studio.ui.theme.onPrimaryLightHighContrast
import com.musically.studio.ui.theme.onPrimaryLightMediumContrast
import com.musically.studio.ui.theme.onSecondaryContainerDark
import com.musically.studio.ui.theme.onSecondaryContainerDarkHighContrast
import com.musically.studio.ui.theme.onSecondaryContainerDarkMediumContrast
import com.musically.studio.ui.theme.onSecondaryContainerLight
import com.musically.studio.ui.theme.onSecondaryContainerLightHighContrast
import com.musically.studio.ui.theme.onSecondaryContainerLightMediumContrast
import com.musically.studio.ui.theme.onSecondaryDark
import com.musically.studio.ui.theme.onSecondaryDarkHighContrast
import com.musically.studio.ui.theme.onSecondaryDarkMediumContrast
import com.musically.studio.ui.theme.onSecondaryLight
import com.musically.studio.ui.theme.onSecondaryLightHighContrast
import com.musically.studio.ui.theme.onSecondaryLightMediumContrast
import com.musically.studio.ui.theme.onSurfaceDark
import com.musically.studio.ui.theme.onSurfaceDarkHighContrast
import com.musically.studio.ui.theme.onSurfaceDarkMediumContrast
import com.musically.studio.ui.theme.onSurfaceLight
import com.musically.studio.ui.theme.onSurfaceLightHighContrast
import com.musically.studio.ui.theme.onSurfaceLightMediumContrast
import com.musically.studio.ui.theme.onSurfaceVariantDark
import com.musically.studio.ui.theme.onSurfaceVariantDarkHighContrast
import com.musically.studio.ui.theme.onSurfaceVariantDarkMediumContrast
import com.musically.studio.ui.theme.onSurfaceVariantLight
import com.musically.studio.ui.theme.onSurfaceVariantLightHighContrast
import com.musically.studio.ui.theme.onSurfaceVariantLightMediumContrast
import com.musically.studio.ui.theme.onTertiaryContainerDark
import com.musically.studio.ui.theme.onTertiaryContainerDarkHighContrast
import com.musically.studio.ui.theme.onTertiaryContainerDarkMediumContrast
import com.musically.studio.ui.theme.onTertiaryContainerLight
import com.musically.studio.ui.theme.onTertiaryContainerLightHighContrast
import com.musically.studio.ui.theme.onTertiaryContainerLightMediumContrast
import com.musically.studio.ui.theme.onTertiaryDark
import com.musically.studio.ui.theme.onTertiaryDarkHighContrast
import com.musically.studio.ui.theme.onTertiaryDarkMediumContrast
import com.musically.studio.ui.theme.onTertiaryLight
import com.musically.studio.ui.theme.onTertiaryLightHighContrast
import com.musically.studio.ui.theme.onTertiaryLightMediumContrast
import com.musically.studio.ui.theme.outlineDark
import com.musically.studio.ui.theme.outlineDarkHighContrast
import com.musically.studio.ui.theme.outlineDarkMediumContrast
import com.musically.studio.ui.theme.outlineLight
import com.musically.studio.ui.theme.outlineLightHighContrast
import com.musically.studio.ui.theme.outlineLightMediumContrast
import com.musically.studio.ui.theme.outlineVariantDark
import com.musically.studio.ui.theme.outlineVariantDarkHighContrast
import com.musically.studio.ui.theme.outlineVariantDarkMediumContrast
import com.musically.studio.ui.theme.outlineVariantLight
import com.musically.studio.ui.theme.outlineVariantLightHighContrast
import com.musically.studio.ui.theme.outlineVariantLightMediumContrast
import com.musically.studio.ui.theme.primaryContainerDark
import com.musically.studio.ui.theme.primaryContainerDarkHighContrast
import com.musically.studio.ui.theme.primaryContainerDarkMediumContrast
import com.musically.studio.ui.theme.primaryContainerLight
import com.musically.studio.ui.theme.primaryContainerLightHighContrast
import com.musically.studio.ui.theme.primaryContainerLightMediumContrast
import com.musically.studio.ui.theme.primaryDark
import com.musically.studio.ui.theme.primaryDarkHighContrast
import com.musically.studio.ui.theme.primaryDarkMediumContrast
import com.musically.studio.ui.theme.primaryLight
import com.musically.studio.ui.theme.primaryLightHighContrast
import com.musically.studio.ui.theme.primaryLightMediumContrast
import com.musically.studio.ui.theme.scrimDark
import com.musically.studio.ui.theme.scrimDarkHighContrast
import com.musically.studio.ui.theme.scrimDarkMediumContrast
import com.musically.studio.ui.theme.scrimLight
import com.musically.studio.ui.theme.scrimLightHighContrast
import com.musically.studio.ui.theme.scrimLightMediumContrast
import com.musically.studio.ui.theme.secondaryContainerDark
import com.musically.studio.ui.theme.secondaryContainerDarkHighContrast
import com.musically.studio.ui.theme.secondaryContainerDarkMediumContrast
import com.musically.studio.ui.theme.secondaryContainerLight
import com.musically.studio.ui.theme.secondaryContainerLightHighContrast
import com.musically.studio.ui.theme.secondaryContainerLightMediumContrast
import com.musically.studio.ui.theme.secondaryDark
import com.musically.studio.ui.theme.secondaryDarkHighContrast
import com.musically.studio.ui.theme.secondaryDarkMediumContrast
import com.musically.studio.ui.theme.secondaryLight
import com.musically.studio.ui.theme.secondaryLightHighContrast
import com.musically.studio.ui.theme.secondaryLightMediumContrast
import com.musically.studio.ui.theme.surfaceBrightDark
import com.musically.studio.ui.theme.surfaceBrightDarkHighContrast
import com.musically.studio.ui.theme.surfaceBrightDarkMediumContrast
import com.musically.studio.ui.theme.surfaceBrightLight
import com.musically.studio.ui.theme.surfaceBrightLightHighContrast
import com.musically.studio.ui.theme.surfaceBrightLightMediumContrast
import com.musically.studio.ui.theme.surfaceContainerDark
import com.musically.studio.ui.theme.surfaceContainerDarkHighContrast
import com.musically.studio.ui.theme.surfaceContainerDarkMediumContrast
import com.musically.studio.ui.theme.surfaceContainerHighDark
import com.musically.studio.ui.theme.surfaceContainerHighDarkHighContrast
import com.musically.studio.ui.theme.surfaceContainerHighDarkMediumContrast
import com.musically.studio.ui.theme.surfaceContainerHighLight
import com.musically.studio.ui.theme.surfaceContainerHighLightHighContrast
import com.musically.studio.ui.theme.surfaceContainerHighLightMediumContrast
import com.musically.studio.ui.theme.surfaceContainerHighestDark
import com.musically.studio.ui.theme.surfaceContainerHighestDarkHighContrast
import com.musically.studio.ui.theme.surfaceContainerHighestDarkMediumContrast
import com.musically.studio.ui.theme.surfaceContainerHighestLight
import com.musically.studio.ui.theme.surfaceContainerHighestLightHighContrast
import com.musically.studio.ui.theme.surfaceContainerHighestLightMediumContrast
import com.musically.studio.ui.theme.surfaceContainerLight
import com.musically.studio.ui.theme.surfaceContainerLightHighContrast
import com.musically.studio.ui.theme.surfaceContainerLightMediumContrast
import com.musically.studio.ui.theme.surfaceContainerLowDark
import com.musically.studio.ui.theme.surfaceContainerLowDarkHighContrast
import com.musically.studio.ui.theme.surfaceContainerLowDarkMediumContrast
import com.musically.studio.ui.theme.surfaceContainerLowLight
import com.musically.studio.ui.theme.surfaceContainerLowLightHighContrast
import com.musically.studio.ui.theme.surfaceContainerLowLightMediumContrast
import com.musically.studio.ui.theme.surfaceContainerLowestDark
import com.musically.studio.ui.theme.surfaceContainerLowestDarkHighContrast
import com.musically.studio.ui.theme.surfaceContainerLowestDarkMediumContrast
import com.musically.studio.ui.theme.surfaceContainerLowestLight
import com.musically.studio.ui.theme.surfaceContainerLowestLightHighContrast
import com.musically.studio.ui.theme.surfaceContainerLowestLightMediumContrast
import com.musically.studio.ui.theme.surfaceDark
import com.musically.studio.ui.theme.surfaceDarkHighContrast
import com.musically.studio.ui.theme.surfaceDarkMediumContrast
import com.musically.studio.ui.theme.surfaceDimDark
import com.musically.studio.ui.theme.surfaceDimDarkHighContrast
import com.musically.studio.ui.theme.surfaceDimDarkMediumContrast
import com.musically.studio.ui.theme.surfaceDimLight
import com.musically.studio.ui.theme.surfaceDimLightHighContrast
import com.musically.studio.ui.theme.surfaceDimLightMediumContrast
import com.musically.studio.ui.theme.surfaceLight
import com.musically.studio.ui.theme.surfaceLightHighContrast
import com.musically.studio.ui.theme.surfaceLightMediumContrast
import com.musically.studio.ui.theme.surfaceVariantDark
import com.musically.studio.ui.theme.surfaceVariantDarkHighContrast
import com.musically.studio.ui.theme.surfaceVariantDarkMediumContrast
import com.musically.studio.ui.theme.surfaceVariantLight
import com.musically.studio.ui.theme.surfaceVariantLightHighContrast
import com.musically.studio.ui.theme.surfaceVariantLightMediumContrast
import com.musically.studio.ui.theme.tertiaryContainerDark
import com.musically.studio.ui.theme.tertiaryContainerDarkHighContrast
import com.musically.studio.ui.theme.tertiaryContainerDarkMediumContrast
import com.musically.studio.ui.theme.tertiaryContainerLight
import com.musically.studio.ui.theme.tertiaryContainerLightHighContrast
import com.musically.studio.ui.theme.tertiaryContainerLightMediumContrast
import com.musically.studio.ui.theme.tertiaryDark
import com.musically.studio.ui.theme.tertiaryDarkHighContrast
import com.musically.studio.ui.theme.tertiaryDarkMediumContrast
import com.musically.studio.ui.theme.tertiaryLight
import com.musically.studio.ui.theme.tertiaryLightHighContrast
import com.musically.studio.ui.theme.tertiaryLightMediumContrast

private val lightScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    inversePrimary = inversePrimaryLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val darkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    inversePrimary = inversePrimaryDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
)

private val mediumContrastLightColorScheme = lightColorScheme(
    primary = primaryLightMediumContrast,
    onPrimary = onPrimaryLightMediumContrast,
    primaryContainer = primaryContainerLightMediumContrast,
    onPrimaryContainer = onPrimaryContainerLightMediumContrast,
    secondary = secondaryLightMediumContrast,
    onSecondary = onSecondaryLightMediumContrast,
    secondaryContainer = secondaryContainerLightMediumContrast,
    onSecondaryContainer = onSecondaryContainerLightMediumContrast,
    tertiary = tertiaryLightMediumContrast,
    onTertiary = onTertiaryLightMediumContrast,
    tertiaryContainer = tertiaryContainerLightMediumContrast,
    onTertiaryContainer = onTertiaryContainerLightMediumContrast,
    error = errorLightMediumContrast,
    onError = onErrorLightMediumContrast,
    errorContainer = errorContainerLightMediumContrast,
    onErrorContainer = onErrorContainerLightMediumContrast,
    background = backgroundLightMediumContrast,
    onBackground = onBackgroundLightMediumContrast,
    surface = surfaceLightMediumContrast,
    onSurface = onSurfaceLightMediumContrast,
    surfaceVariant = surfaceVariantLightMediumContrast,
    onSurfaceVariant = onSurfaceVariantLightMediumContrast,
    outline = outlineLightMediumContrast,
    outlineVariant = outlineVariantLightMediumContrast,
    scrim = scrimLightMediumContrast,
    inverseSurface = inverseSurfaceLightMediumContrast,
    inverseOnSurface = inverseOnSurfaceLightMediumContrast,
    inversePrimary = inversePrimaryLightMediumContrast,
    surfaceDim = surfaceDimLightMediumContrast,
    surfaceBright = surfaceBrightLightMediumContrast,
    surfaceContainerLowest = surfaceContainerLowestLightMediumContrast,
    surfaceContainerLow = surfaceContainerLowLightMediumContrast,
    surfaceContainer = surfaceContainerLightMediumContrast,
    surfaceContainerHigh = surfaceContainerHighLightMediumContrast,
    surfaceContainerHighest = surfaceContainerHighestLightMediumContrast,
)

private val highContrastLightColorScheme = lightColorScheme(
    primary = primaryLightHighContrast,
    onPrimary = onPrimaryLightHighContrast,
    primaryContainer = primaryContainerLightHighContrast,
    onPrimaryContainer = onPrimaryContainerLightHighContrast,
    secondary = secondaryLightHighContrast,
    onSecondary = onSecondaryLightHighContrast,
    secondaryContainer = secondaryContainerLightHighContrast,
    onSecondaryContainer = onSecondaryContainerLightHighContrast,
    tertiary = tertiaryLightHighContrast,
    onTertiary = onTertiaryLightHighContrast,
    tertiaryContainer = tertiaryContainerLightHighContrast,
    onTertiaryContainer = onTertiaryContainerLightHighContrast,
    error = errorLightHighContrast,
    onError = onErrorLightHighContrast,
    errorContainer = errorContainerLightHighContrast,
    onErrorContainer = onErrorContainerLightHighContrast,
    background = backgroundLightHighContrast,
    onBackground = onBackgroundLightHighContrast,
    surface = surfaceLightHighContrast,
    onSurface = onSurfaceLightHighContrast,
    surfaceVariant = surfaceVariantLightHighContrast,
    onSurfaceVariant = onSurfaceVariantLightHighContrast,
    outline = outlineLightHighContrast,
    outlineVariant = outlineVariantLightHighContrast,
    scrim = scrimLightHighContrast,
    inverseSurface = inverseSurfaceLightHighContrast,
    inverseOnSurface = inverseOnSurfaceLightHighContrast,
    inversePrimary = inversePrimaryLightHighContrast,
    surfaceDim = surfaceDimLightHighContrast,
    surfaceBright = surfaceBrightLightHighContrast,
    surfaceContainerLowest = surfaceContainerLowestLightHighContrast,
    surfaceContainerLow = surfaceContainerLowLightHighContrast,
    surfaceContainer = surfaceContainerLightHighContrast,
    surfaceContainerHigh = surfaceContainerHighLightHighContrast,
    surfaceContainerHighest = surfaceContainerHighestLightHighContrast,
)

private val mediumContrastDarkColorScheme = darkColorScheme(
    primary = primaryDarkMediumContrast,
    onPrimary = onPrimaryDarkMediumContrast,
    primaryContainer = primaryContainerDarkMediumContrast,
    onPrimaryContainer = onPrimaryContainerDarkMediumContrast,
    secondary = secondaryDarkMediumContrast,
    onSecondary = onSecondaryDarkMediumContrast,
    secondaryContainer = secondaryContainerDarkMediumContrast,
    onSecondaryContainer = onSecondaryContainerDarkMediumContrast,
    tertiary = tertiaryDarkMediumContrast,
    onTertiary = onTertiaryDarkMediumContrast,
    tertiaryContainer = tertiaryContainerDarkMediumContrast,
    onTertiaryContainer = onTertiaryContainerDarkMediumContrast,
    error = errorDarkMediumContrast,
    onError = onErrorDarkMediumContrast,
    errorContainer = errorContainerDarkMediumContrast,
    onErrorContainer = onErrorContainerDarkMediumContrast,
    background = backgroundDarkMediumContrast,
    onBackground = onBackgroundDarkMediumContrast,
    surface = surfaceDarkMediumContrast,
    onSurface = onSurfaceDarkMediumContrast,
    surfaceVariant = surfaceVariantDarkMediumContrast,
    onSurfaceVariant = onSurfaceVariantDarkMediumContrast,
    outline = outlineDarkMediumContrast,
    outlineVariant = outlineVariantDarkMediumContrast,
    scrim = scrimDarkMediumContrast,
    inverseSurface = inverseSurfaceDarkMediumContrast,
    inverseOnSurface = inverseOnSurfaceDarkMediumContrast,
    inversePrimary = inversePrimaryDarkMediumContrast,
    surfaceDim = surfaceDimDarkMediumContrast,
    surfaceBright = surfaceBrightDarkMediumContrast,
    surfaceContainerLowest = surfaceContainerLowestDarkMediumContrast,
    surfaceContainerLow = surfaceContainerLowDarkMediumContrast,
    surfaceContainer = surfaceContainerDarkMediumContrast,
    surfaceContainerHigh = surfaceContainerHighDarkMediumContrast,
    surfaceContainerHighest = surfaceContainerHighestDarkMediumContrast,
)

private val highContrastDarkColorScheme = darkColorScheme(
    primary = primaryDarkHighContrast,
    onPrimary = onPrimaryDarkHighContrast,
    primaryContainer = primaryContainerDarkHighContrast,
    onPrimaryContainer = onPrimaryContainerDarkHighContrast,
    secondary = secondaryDarkHighContrast,
    onSecondary = onSecondaryDarkHighContrast,
    secondaryContainer = secondaryContainerDarkHighContrast,
    onSecondaryContainer = onSecondaryContainerDarkHighContrast,
    tertiary = tertiaryDarkHighContrast,
    onTertiary = onTertiaryDarkHighContrast,
    tertiaryContainer = tertiaryContainerDarkHighContrast,
    onTertiaryContainer = onTertiaryContainerDarkHighContrast,
    error = errorDarkHighContrast,
    onError = onErrorDarkHighContrast,
    errorContainer = errorContainerDarkHighContrast,
    onErrorContainer = onErrorContainerDarkHighContrast,
    background = backgroundDarkHighContrast,
    onBackground = onBackgroundDarkHighContrast,
    surface = surfaceDarkHighContrast,
    onSurface = onSurfaceDarkHighContrast,
    surfaceVariant = surfaceVariantDarkHighContrast,
    onSurfaceVariant = onSurfaceVariantDarkHighContrast,
    outline = outlineDarkHighContrast,
    outlineVariant = outlineVariantDarkHighContrast,
    scrim = scrimDarkHighContrast,
    inverseSurface = inverseSurfaceDarkHighContrast,
    inverseOnSurface = inverseOnSurfaceDarkHighContrast,
    inversePrimary = inversePrimaryDarkHighContrast,
    surfaceDim = surfaceDimDarkHighContrast,
    surfaceBright = surfaceBrightDarkHighContrast,
    surfaceContainerLowest = surfaceContainerLowestDarkHighContrast,
    surfaceContainerLow = surfaceContainerLowDarkHighContrast,
    surfaceContainer = surfaceContainerDarkHighContrast,
    surfaceContainerHigh = surfaceContainerHighDarkHighContrast,
    surfaceContainerHighest = surfaceContainerHighestDarkHighContrast,
)

@Composable
fun MaveAppTheme(dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            dynamicDarkColorScheme(context)
        }

        else -> darkScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
                shapes = JetcasterShapes,
        typography = JetcasterTypography,
        content = content,
    )
}
