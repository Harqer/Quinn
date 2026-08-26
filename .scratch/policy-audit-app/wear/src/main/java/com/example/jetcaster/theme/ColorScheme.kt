/*
 * Copyright 2021 The Android Open Source Project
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

package com.example.jetcaster.theme

import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import com.musically.studio.ui.theme.backgroundDark
import com.musically.studio.ui.theme.primaryDark
import com.musically.studio.ui.theme.secondaryDark
import com.musically.studio.ui.theme.secondaryContainerDark
import com.musically.studio.ui.theme.tertiaryDark
import com.musically.studio.ui.theme.tertiaryContainerDark
import com.musically.studio.ui.theme.errorDark
import com.musically.studio.ui.theme.onBackgroundDark
import com.musically.studio.ui.theme.onSurfaceDark
import com.musically.studio.ui.theme.onSurfaceVariantDark
import com.musically.studio.ui.theme.surfaceContainerDark
import com.musically.studio.ui.theme.surfaceDark
import com.musically.studio.ui.theme.surfaceContainerHighDark
import com.musically.studio.ui.theme.outlineDark
import com.musically.studio.ui.theme.outlineVariantDark

/**
 * Wear OS color scheme using new semantic brand tokens.
 */
internal val wearColorPalette: ColorScheme = ColorScheme(
    primary = primaryDark,
    primaryDim = primaryDark,
    onPrimary = backgroundDark,
    primaryContainer = surfaceContainerDark,
    onPrimaryContainer = primaryDark,
    secondary = secondaryDark,
    secondaryDim = secondaryDark,
    onSecondary = backgroundDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = secondaryDark,
    tertiary = tertiaryDark,
    onTertiary = backgroundDark,
    tertiaryContainer = tertiaryContainerDark,
    error = errorDark,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = backgroundDark,
    onBackground = onBackgroundDark,
    onSurface = onSurfaceDark,
    onSurfaceVariant = onSurfaceVariantDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerLow = surfaceDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
)
