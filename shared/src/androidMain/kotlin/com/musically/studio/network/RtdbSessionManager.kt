package com.musically.studio.network

import io.github.jan.supabase.SupabaseClient
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class RtdbSessionManager @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    
    fun observeSessionState(uid: String): Flow<Map<String, Any>?> = callbackFlow {
        // TODO: Implement Supabase Realtime observation
        trySend(null)
        awaitClose { }
    }
}
