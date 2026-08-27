package com.musically.studio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFailsWith
import org.junit.Test

class MusicGenerationModelsTest {
    @Test
    fun acceptedAndStatusResponsesEnforceTerminalPayloads() {
        val valid = listOf(
            MusicGenerationAccepted("job-1", MusicGenerationStatus.PROCESSING),
            MusicGenerationStatusResponse("job-1", MusicGenerationStatus.PROCESSING),
            MusicGenerationStatusResponse(
                "job-1", MusicGenerationStatus.COMPLETED,
                GeneratedTrack("track-1", "Vibe", "https://audio.example/vibe.mp3")
            ),
            MusicGenerationStatusResponse("job-1", MusicGenerationStatus.FAILED, error = "Try again")
        )
        valid.forEach { assertEquals(it, it.requireValid()) }

        val invalid = listOf<Any>(
            MusicGenerationAccepted("", MusicGenerationStatus.PROCESSING),
            MusicGenerationAccepted("job-1", MusicGenerationStatus.COMPLETED),
            MusicGenerationStatusResponse("", MusicGenerationStatus.PROCESSING),
            MusicGenerationStatusResponse("job-1", MusicGenerationStatus.COMPLETED),
            MusicGenerationStatusResponse("job-1", MusicGenerationStatus.FAILED)
        )
        invalid.forEach { response ->
            assertFailsWith<IllegalArgumentException> {
                when (response) {
                    is MusicGenerationAccepted -> response.requireValid()
                    is MusicGenerationStatusResponse -> response.requireValid()
                }
            }
        }
    }
}
