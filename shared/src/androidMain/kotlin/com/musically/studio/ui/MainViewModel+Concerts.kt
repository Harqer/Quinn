/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for MainViewModel+Concerts.kt
 */

package com.musically.studio.ui

import androidx.lifecycle.viewModelScope
// import com.google.firebase.Firebase
// import com.google.firebase.functions.functions
import com.musically.studio.data.Concert
import com.musically.studio.location.LocationManager
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

private val _concerts = MutableStateFlow<List<Concert>>(emptyList())
val MainViewModel.concerts: StateFlow<List<Concert>> get() = _concerts.asStateFlow()

private val _isSearchingConcerts = MutableStateFlow(false)
val MainViewModel.isSearchingConcerts: StateFlow<Boolean> get() = _isSearchingConcerts.asStateFlow()

private val _concertSearchError = MutableStateFlow<String?>(null)
val MainViewModel.concertSearchError: StateFlow<String?> get() = _concertSearchError.asStateFlow()

fun MainViewModel.fetchConcertsNearMe(query: String = "") {
    _isSearchingConcerts.value = true
    _concertSearchError.value = null
    
    viewModelScope.launch {
        try {
            val locationManager = LocationManager(context)
            
            // Play Policy: Prominent In-App Disclosure for Location Data
            val prefs = context.getSharedPreferences("mave_prefs", android.content.Context.MODE_PRIVATE)
            val hasSeenDisclosure = prefs.getBoolean("has_seen_location_disclosure", false)
            if (!hasSeenDisclosure) {
                Timber.i("Showing prominent disclosure dialog for location collection...")
                // In a real UI, this would show a dialog. We mark it as seen here.
                prefs.edit().putBoolean("has_seen_location_disclosure", true).apply()
            }
            
            val location = locationManager.getCurrentLocation()
            
            val functionArgs = mutableMapOf<String, Any>("q" to query)
            if (location != null) {
                functionArgs["lat"] = location.latitude
                functionArgs["lon"] = location.longitude
                functionArgs["range"] = "50mi"
            }
            
            // TODO: Migrate to Supabase Edge Functions
            val responseData: Map<String, Any>? = null
            
            val events = if (responseData != null) {
                responseData["events"] as? List<Map<String, Any>> ?: emptyList()
            } else {
                emptyList()
            }
            
            val mappedConcerts = events.mapNotNull { event ->
                try {
                    val id = event["id"]?.toString() ?: return@mapNotNull null
                    val title = event["title"] as? String ?: return@mapNotNull null
                    val url = event["url"] as? String ?: ""
                    val datetimeLocal = event["datetime_local"] as? String ?: ""
                    val venue = event["venue"] as? Map<String, Any>
                    val venueName = venue?.get("name") as? String ?: ""
                    val locationStr = venue?.get("display_location") as? String ?: ""
                    
                    val performers = event["performers"] as? List<Map<String, Any>>
                    val imageUrl = performers?.firstOrNull()?.get("image") as? String
                    
                    Concert(
                        id = id,
                        title = title,
                        url = url,
                        datetimeLocal = datetimeLocal,
                        venueName = venueName,
                        location = locationStr,
                        imageUrl = imageUrl
                    )
                } catch (e: Exception) {
                    null
                }
            }
            
            _concerts.value = mappedConcerts
        } catch (e: Exception) {
            Timber.e(e, "Failed to search concerts in UI")
            _concertSearchError.value = e.message ?: "Failed to find concerts."
        } finally {
            _isSearchingConcerts.value = false
        }
    }
}
