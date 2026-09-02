package com.example.jetcaster

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.musically.studio.network.ConnectionState
import com.musically.studio.ui.MainViewModel

data class MaveWearUiState(
    val isConnected: Boolean,
    val transcript: String,
)

@Composable
fun MaveWearApp(viewModel: MainViewModel = hiltViewModel()) {
    val connectionState by viewModel.geminiLiveManager.connectionState.collectAsState()
    val isConnected = connectionState == ConnectionState.CONNECTED
    val transcript by viewModel.geminiLiveManager.transcripts.collectAsState()

    MaveWearContent(
        uiState = MaveWearUiState(isConnected = isConnected, transcript = transcript),
        onToggleConnection = {
            if (isConnected) {
                viewModel.geminiLiveManager.disconnect()
            } else {
                viewModel.geminiLiveManager.connect()
            }
        },
    )
}

@Composable
fun MaveWearContent(
    uiState: MaveWearUiState,
    onToggleConnection: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = if (uiState.isConnected) "Listening..." else "Tap to Speak",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onToggleConnection,
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isConnected) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ),
            ) {
                Text(if (uiState.isConnected) "Stop" else "Mic")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = uiState.transcript,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
