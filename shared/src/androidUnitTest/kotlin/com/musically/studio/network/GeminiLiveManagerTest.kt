package com.musically.studio.network

import io.github.jan.supabase.SupabaseClient
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class GeminiLiveManagerTest {

    @Test
    fun testInitialConnectionState() {
        val supabaseClient: SupabaseClient = mockk(relaxed = true)
        
        val manager = GeminiLiveManager(supabaseClient)
        
        assertEquals(ConnectionState.DISCONNECTED, manager.connectionState.value)
    }
}
