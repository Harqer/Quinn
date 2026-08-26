/*
 * Copyright 2024 The Android Open Source Project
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

package com.example.jetcaster.ui.queue
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding


import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.jetcaster.wear.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier


import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.FilledIconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonShapes
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PlaceholderState
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.material3.placeholder
import androidx.wear.compose.material3.placeholderShimmer
import androidx.wear.compose.material3.rememberPlaceholderState
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales

import com.musically.studio.ui.jetcaster.core.player.model.PlayerEpisode
import com.example.jetcaster.ui.components.MediaContent
import com.example.jetcaster.ui.preview.WearPreviewEpisodes

@Composable fun QueueScreen(
    onPlayButtonClick: () -> Unit,
    onEpisodeItemClick: (PlayerEpisode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    queueViewModel: QueueViewModel = hiltViewModel(),
) {
    val uiState by queueViewModel.uiState.collectAsStateWithLifecycle()
    val placeholderState = rememberPlaceholderState(isVisible = uiState is QueueScreenState.Loading)

    QueueScreen(
        uiState = uiState,
        onPlayButtonClick = onPlayButtonClick,
        placeholderState = placeholderState,
        onPlayEpisodes = queueViewModel::onPlayEpisodes,
        modifier = modifier,
        onEpisodeItemClick = onEpisodeItemClick,
        onDeleteQueueEpisodes = queueViewModel::onDeleteQueueEpisodes,
        onDismiss = onDismiss,
    )
}

@Composable
fun QueueScreen(
    uiState: QueueScreenState,
    placeholderState: PlaceholderState,
    onPlayButtonClick: () -> Unit,
    onPlayEpisodes: (List<PlayerEpisode>) -> Unit,
    onEpisodeItemClick: (PlayerEpisode) -> Unit,
    onDeleteQueueEpisodes: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val columnState = rememberTransformingLazyColumnState()
    ScreenScaffold(
        scrollState = columnState,
        modifier = modifier.placeholderShimmer(placeholderState),
    ) { contentPadding ->
        when (uiState) {
            is QueueScreenState.Loaded -> QueueScreenLoaded(
                episodeList = uiState.episodeList,
                onPlayButtonClick = onPlayButtonClick,
                onPlayEpisodes = onPlayEpisodes,
                onDeleteQueueEpisodes = onDeleteQueueEpisodes,
                onEpisodeItemClick = onEpisodeItemClick,
                columnState = columnState,
                contentPadding = contentPadding,
                placeholderState = placeholderState,
            )

            QueueScreenState.Loading -> QueueScreenLoaded(
                episodeList = emptyList(),
                onPlayButtonClick = onPlayButtonClick,
                onPlayEpisodes = onPlayEpisodes,
                onDeleteQueueEpisodes = onDeleteQueueEpisodes,
                onEpisodeItemClick = onEpisodeItemClick,
                columnState = columnState,
                contentPadding = contentPadding,
                placeholderState = placeholderState,
                playEnabled = false,
            )

            QueueScreenState.Empty -> QueueScreenEmpty(onDismiss)
        }
    }
}

@Composable
fun QueueScreenLoaded(
    episodeList: List<PlayerEpisode>,
    onPlayButtonClick: () -> Unit,
    onPlayEpisodes: (List<PlayerEpisode>) -> Unit,
    onDeleteQueueEpisodes: () -> Unit,
    onEpisodeItemClick: (PlayerEpisode) -> Unit,
    columnState: TransformingLazyColumnState,
    contentPadding: PaddingValues,
    placeholderState: PlaceholderState,
    modifier: Modifier = Modifier,
    playEnabled: Boolean = true,
) {
    val transformationSpec = rememberTransformationSpec()
    TransformingLazyColumn(
        modifier = modifier,
        state = columnState,
        contentPadding = contentPadding,
    ) {
        item {
            ListHeader(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        16.dp,
                        16.dp,
                    )
                    .transformedHeight(this, transformationSpec)
                    .placeholder(placeholderState),
                transformation = SurfaceTransformation(transformationSpec),
            ) {
                Text(
                    text = stringResource(R.string.loading),
                )
            }
        }
        item {
            ButtonsContent(
                episodes = episodeList,
                onPlayButtonClick = onPlayButtonClick,
                onPlayEpisodes = onPlayEpisodes,
                onDeleteQueueEpisodes = onDeleteQueueEpisodes,
                placeholderState = placeholderState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .transformedHeight(this, transformationSpec),
                enabled = playEnabled,
            )
        }
        items(episodeList) { episode ->
            MediaContent(
                episode = episode,
                onItemClick = onEpisodeItemClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .transformedHeight(this, transformationSpec),
                transformation = SurfaceTransformation(transformationSpec),
            )
        }
    }
}

@Composable
fun QueueScreenEmpty(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(
        visible = true,
        onDismissRequest = { onDismiss() },
        title = { Text(stringResource(R.string.loading)) },
        text = { Text(stringResource(R.string.loading)) },
        modifier = modifier,
    )
}

@Composable
fun ButtonsContent(
    episodes: List<PlayerEpisode>,
    onPlayButtonClick: () -> Unit,
    onPlayEpisodes: (List<PlayerEpisode>) -> Unit,
    onDeleteQueueEpisodes: () -> Unit,
    placeholderState: PlaceholderState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource1 = remember { MutableInteractionSource() }
    val interactionSource2 = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .padding(bottom = 16.dp)
            .height(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        ButtonGroup(Modifier.fillMaxWidth()) {
            FilledIconButton(
                onClick = {
                    onPlayButtonClick()
                    onPlayEpisodes(episodes)
                },
                modifier = Modifier
                    .weight(weight = 0.7F)
                    .animateWidth(interactionSource1)
                    .placeholder(placeholderState = placeholderState),
                enabled = enabled,
                interactionSource = interactionSource1,
                shapes = IconButtonShapes(MaterialTheme.shapes.medium),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.loading),
                )
            }
            FilledIconButton(
                onClick = onDeleteQueueEpisodes,
                modifier = Modifier
                    .weight(weight = 0.3F)
                    .animateWidth(interactionSource2)
                    .placeholder(placeholderState = placeholderState),
                interactionSource = interactionSource2,
                enabled = enabled,
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.loading),
                )
            }
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun QueueScreenLoadedPreview(
    @PreviewParameter(WearPreviewEpisodes::class)
    episode: PlayerEpisode,
) {
    val columnState = rememberTransformingLazyColumnState()
    QueueScreenLoaded(
        episodeList = listOf(episode),
        onPlayButtonClick = {},
        onPlayEpisodes = {},
        onDeleteQueueEpisodes = {},
        onEpisodeItemClick = {},
        columnState = columnState,
        contentPadding = PaddingValues(),
        placeholderState = rememberPlaceholderState(isVisible = false),
        playEnabled = false,
    )
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun QueueScreenEmptyPreview() {
    val context = androidx.compose.ui.platform.LocalContext.current
    QueueScreenEmpty(onDismiss = {})
}
