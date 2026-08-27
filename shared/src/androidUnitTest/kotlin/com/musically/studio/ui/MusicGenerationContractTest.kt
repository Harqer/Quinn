package com.musically.studio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicGenerationContractTest {
    @Test
    fun promptIncludesOnlyAvailableContext() {
        val cases = listOf(
            Triple(" sunset ", listOf("Artist A", "", "Artist B"), listOf("Recent Song")) to
                "Create an original song dedicated to this atmosphere: sunset. Keep it aligned with the listener's musical taste when taste data is available. Favorite artists: Artist A, Artist B. Recent listening: Recent Song.",
            Triple("forest at dawn", emptyList(), emptyList()) to
                "Create an original song dedicated to this atmosphere: forest at dawn. Keep it aligned with the listener's musical taste when taste data is available."
        )

        cases.forEach { (input, expected) ->
            assertEquals(expected, buildMusicGenerationPrompt(input.first, input.second, input.third))
        }
    }
}
