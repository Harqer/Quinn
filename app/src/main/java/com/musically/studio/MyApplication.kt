package com.musically.studio

import android.app.Application
import com.meta.wearable.dat.core.Wearables
import com.musically.studio.logging.CrashlyticsTree
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.google.android.recaptcha.Recaptcha
import com.google.android.recaptcha.RecaptchaClient
import com.google.android.recaptcha.RecaptchaException

@HiltAndroidApp
class MyApplication : Application() {

    private val recaptchaScope = CoroutineScope(Dispatchers.IO)


    override fun onCreate() {
        super.onCreate()
        
        val isDebug = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        
        val prefs = getSharedPreferences("mave_prefs", android.content.Context.MODE_PRIVATE)
        val hasAcceptedPrivacy = prefs.getBoolean("has_accepted_privacy_policy", false)
        
        if (isDebug) {
            Timber.plant(Timber.DebugTree())
        }
        
        // Plant CrashlyticsTree only after the user has accepted the privacy policy 
        if (hasAcceptedPrivacy) {
            Timber.plant(CrashlyticsTree())
        }
        try {
            val result = Wearables.initialize(this)
            result.onFailure { error ->
                Timber.e("Failed to initialize DAT: $error")
            }
        } catch (e: Exception) {
            Timber.e(e, "Exception during Wearables.initialize")
        }

        
        initializeRecaptchaClient()
    }

    private fun initializeRecaptchaClient() {
        recaptchaScope.launch {
            try {
                val key = getString(R.string.recaptcha_key_id)
                if (key != "REPLACE_WITH_YOUR_KEY") {
                    val client = Recaptcha.fetchClient(this@MyApplication, key)
                    com.musically.studio.ui.RecaptchaProvider.client = client
                }
            } catch (e: RecaptchaException) {
                Timber.e(e, "Failed to initialize RecaptchaClient")
            }
        }
    }
}
