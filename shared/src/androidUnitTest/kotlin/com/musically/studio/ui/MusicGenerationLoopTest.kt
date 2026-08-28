package com.musically.studio.ui

import android.content.Context
import com.musically.studio.network.GeminiLiveManager
import com.musically.studio.network.RtdbSessionManager
import com.musically.studio.data.repository.ChatRepository
import com.musically.studio.data.repository.DataConnectRepository
import io.github.jan.supabase.SupabaseClient
import io.mockk.every
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.functions.functions
import io.mockk.mockk
import io.mockk.coEvery
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

class MusicGenerationLoopTest {

    @Test
    fun `generateMusicFromCameraImage triggers thinking state`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val geminiLiveManager = mockk<GeminiLiveManager>(relaxed = true)
        val supabaseClient = mockk<SupabaseClient>(relaxed = true)
        val dataConnectRepository = mockk<DataConnectRepository>(relaxed = true)
        val chatRepository = mockk<ChatRepository>(relaxed = true)
        val rtdbSessionManager = mockk<RtdbSessionManager>(relaxed = true)

        val viewModel = MainViewModel(
            context,
            geminiLiveManager,
            supabaseClient,
            dataConnectRepository,
            chatRepository,
            rtdbSessionManager
        )

        // WHEN: generateMusicFromCameraImage is called
        viewModel.generateMusicFromCameraImage("test_image_base64")

        // THEN: Thinking text should be updated
        assertEquals("Analyzing the atmosphere and creating your song...", viewModel.thinkingText.value)
    }
}
