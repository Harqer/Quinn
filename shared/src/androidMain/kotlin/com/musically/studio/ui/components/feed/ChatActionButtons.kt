/**
 * @AtomicLevel: Molecule
 * @SemanticPurpose: Android Component for ChatActionButtons.kt
 */

package com.musically.studio.ui.components.feed
import com.musically.studio.ui.components.core.animated_images

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme.colorScheme

@Composable
fun AttachImageButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Default.Add, contentDescription = "Add")
    }
}

@Composable
fun CameraCaptureButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Default.PhotoCamera, contentDescription = "Camera", tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun SendButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val styleState = rememberUpdatedStyleState(interactionSource) { it.isEnabled = true }
    
    IconButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
    ) {
        Icon(
            imageVector = Icons.Default.ArrowUpward,
            contentDescription = "Send", tint = Color.Black
        )
    }
}

@Composable
fun VoiceInputButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Default.Mic, contentDescription = "Voice Input", tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun GenerateCoverArtButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Default.Palette, contentDescription = "Generate Cover Art", modifier = Modifier.size(20.dp))
    }
}

@Composable
fun GenerateVideoButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(animated_images, contentDescription = "Generate Video", modifier = Modifier.size(20.dp))
    }
}

@Composable
fun GeneratePodcastButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Default.Podcasts, contentDescription = "Generate Podcast", modifier = Modifier.size(20.dp))
    }
}

@Composable
fun GenerateAudiobookButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Generate Audiobook", modifier = Modifier.size(20.dp))
    }
}
