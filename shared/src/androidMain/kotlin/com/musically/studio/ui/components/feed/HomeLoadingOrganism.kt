/**
 * @AtomicLevel: Atom
 * @SemanticPurpose: Android Component for HomeLoadingOrganism.kt
 */

package com.musically.studio.ui.components.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun HomeLoadingOrganism(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
    }
}
