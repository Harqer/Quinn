package com.musically.studio.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.PostgresAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

enum class GameMode {
    REMIX,
    TRIVIA_NAME_THAT_TUNE,
    TRIVIA_GUESS_BY_TIME
}

enum class SessionStatus {
    LOBBY,
    IN_GAME,
    RESULTS
}

enum class TriviaState {
    BIDDING,
    PLAYING_AUDIO,
    GUESSING,
    REVEAL,
    NONE
}

@Serializable
data class JamParticipant(
    val uid: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val score: Int = 0
)

@Serializable
data class JamQueueItem(
    val id: String = "",
    val trackId: String = "",
    val trackName: String = "",
    val audioUrl: String = "",
    val addedByUid: String = "",
    val timestamp: Long = 0L
)

@Serializable
data class JamSession(
    val roomId: String = "",
    val hostId: String = "",
    val gameMode: String = GameMode.REMIX.name,
    val status: String = SessionStatus.LOBBY.name,
    val participants: Map<String, JamParticipant> = emptyMap(),
    val tracks: Map<String, String> = emptyMap(),
    val currentTriviaTrack: String = "",
    val triviaCategory: String = "All",
    val requiredNotes: Int = 0,
    val currentTriviaState: String = TriviaState.BIDDING.name,
    val currentBidderUid: String = "",
    val lowestBidNotes: Int = -1,
    val latestGuessAudioUrl: String = "",
    val latestGuessTranscription: String = "",
    val roundWinnerUid: String = "",
    val lastGuessCorrect: Boolean = false,
    val lastActualSong: String = "",
    val sharedQueue: Map<String, JamQueueItem> = emptyMap()
)

@Singleton
class JamSessionRepository @Inject constructor(
    private val supabase: SupabaseClient
) {

    suspend fun createRoom(hostId: String, hostName: String, hostAvatar: String, gameMode: GameMode, triviaCategory: String = "All"): String {
        var roomCode = (10000..99999).random().toString()
        val session = JamSession(
            roomId = roomCode,
            hostId = hostId,
            gameMode = gameMode.name,
            status = SessionStatus.LOBBY.name,
            triviaCategory = triviaCategory,
            participants = mapOf(
                hostId to JamParticipant(uid = hostId, displayName = hostName, avatarUrl = hostAvatar)
            )
        )
        try {
            supabase.postgrest["jam_sessions"].insert(session)
        } catch (e: Exception) {
            Timber.e(e, "Failed to create room with explicit code, trying again")
            roomCode = (10000..99999).random().toString()
            val newSession = session.copy(roomId = roomCode)
            supabase.postgrest["jam_sessions"].insert(newSession)
        }
        return roomCode
    }

    suspend fun joinRoom(roomCode: String, uid: String, displayName: String, avatarUrl: String): Boolean {
        return try {
            val session = supabase.postgrest["jam_sessions"]
                .select { filter { eq("roomId", roomCode) } }
                .decodeSingleOrNull<JamSession>() ?: return false
            
            val newParticipants = session.participants.toMutableMap()
            newParticipants[uid] = JamParticipant(uid = uid, displayName = displayName, avatarUrl = avatarUrl)
            
            supabase.postgrest["jam_sessions"]
                .update({ set("participants", newParticipants) }) {
                    filter { eq("roomId", roomCode) }
                }
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to join room $roomCode")
            false
        }
    }

    fun observeRoom(roomCode: String): Flow<JamSession?> {
        val channel = supabase.realtime.channel("public:jam_sessions:roomId=eq.$roomCode")
        val flow = channel.postgresChangeFlow<PostgresAction>(schema = "public")
            .mapNotNull {
                supabase.postgrest["jam_sessions"]
                    .select { filter { eq("roomId", roomCode) } }
                    .decodeSingleOrNull<JamSession>()
            }
            .onStart { 
                supabase.realtime.connect()
                channel.subscribe() 
                val initial = supabase.postgrest["jam_sessions"]
                    .select { filter { eq("roomId", roomCode) } }
                    .decodeSingleOrNull<JamSession>()
                if (initial != null) {
                    emit(initial)
                }
            }
            .catch { e -> Timber.e(e, "Error observing room") }
        
        return flow
    }

    suspend fun updateStatus(roomCode: String, status: SessionStatus) {
        supabase.postgrest["jam_sessions"].update({ set("status", status.name) }) {
            filter { eq("roomId", roomCode) }
        }
    }

    suspend fun addTrackLayer(roomCode: String, layerId: String, prompt: String) {
        val session = supabase.postgrest["jam_sessions"]
            .select { filter { eq("roomId", roomCode) } }
            .decodeSingleOrNull<JamSession>() ?: return
        
        val newTracks = session.tracks.toMutableMap()
        newTracks[layerId] = prompt
        
        supabase.postgrest["jam_sessions"].update({ set("tracks", newTracks) }) {
            filter { eq("roomId", roomCode) }
        }
    }

    suspend fun setTriviaTarget(roomCode: String, trackId: String, notes: Int = 0) {
        supabase.postgrest["jam_sessions"].update(
            {
                set("currentTriviaTrack", trackId)
                set("requiredNotes", notes)
            }
        ) { filter { eq("roomId", roomCode) } }
    }
    
    suspend fun updateTriviaState(roomCode: String, state: TriviaState) {
        supabase.postgrest["jam_sessions"].update({ set("currentTriviaState", state.name) }) {
            filter { eq("roomId", roomCode) }
        }
    }

    suspend fun submitTriviaGuess(roomCode: String, wasCorrect: Boolean, actualSong: String) {
        supabase.postgrest["jam_sessions"].update(
            {
                set("lastGuessCorrect", wasCorrect)
                set("lastActualSong", actualSong)
                set("currentTriviaState", TriviaState.REVEAL.name)
            }
        ) { filter { eq("roomId", roomCode) } }
    }

    suspend fun addTrackToQueue(roomCode: String, trackId: String, trackName: String, audioUrl: String, addedByUid: String) {
        val session = supabase.postgrest["jam_sessions"]
            .select { filter { eq("roomId", roomCode) } }
            .decodeSingleOrNull<JamSession>() ?: return
        
        val newQueue = session.sharedQueue.toMutableMap()
        val queueId = java.util.UUID.randomUUID().toString()
        newQueue[queueId] = JamQueueItem(
            id = queueId,
            trackId = trackId,
            trackName = trackName,
            audioUrl = audioUrl,
            addedByUid = addedByUid,
            timestamp = System.currentTimeMillis()
        )
        
        supabase.postgrest["jam_sessions"].update({ set("sharedQueue", newQueue) }) {
            filter { eq("roomId", roomCode) }
        }
    }
}
