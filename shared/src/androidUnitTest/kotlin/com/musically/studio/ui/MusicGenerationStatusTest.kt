package com.musically.studio.ui

import kotlinx.serialization.json.Json
import org.junit.Test
import kotlin.test.assertEquals

class MusicGenerationStatusTest {

    @Test
    fun `MusicGenerationStatus deserializes granular phases`() {
        val json = """{"jobId":"123","status":"SYNTHESIZING"}"""
        val response = Json.decodeFromString<MusicGenerationStatusResponse>(json)

        // This should fail initially because SYNTHESIZING is not in the enum
        assertEquals(MusicGenerationStatus.SYNTHESIZING, response.status)
    }
}
