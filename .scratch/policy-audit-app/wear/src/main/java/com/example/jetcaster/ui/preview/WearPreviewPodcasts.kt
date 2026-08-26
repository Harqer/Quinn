/*
 * Copyright 2022 The Android Open Source Project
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

package com.example.jetcaster.ui.preview
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.musically.studio.ui.jetcaster.core.model.PodcastInfo
import androidx.compose.ui.res.stringResource
import com.example.jetcaster.wear.R

public class WearPreviewPodcasts : PreviewParameterProvider<com.musically.studio.ui.jetcaster.core.model.PodcastInfo> {
    public override val values: Sequence<com.musically.studio.ui.jetcaster.core.model.PodcastInfo>
        get() = sequenceOf(com.musically.studio.ui.jetcaster.core.model.PodcastInfo(uri = "preview_podcast_uri", title = "Preview Podcast", author = "Preview Author", imageUrl = ""))
}
