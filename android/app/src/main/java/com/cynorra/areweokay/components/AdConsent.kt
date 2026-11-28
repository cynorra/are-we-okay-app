package com.cynorra.areweokay.components

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Google UMP consent flow. Ads start only once UMP allows requests.
 * Needs a published message under AdMob > Privacy & messaging.
 */
object AdConsent {
    private var adsStarted = false

    fun gatherThenStartAds(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w("AdConsent", error.message)
                    startIfAllowed(activity, info)
                }
            },
            { error ->
                Log.w("AdConsent", error.message)
                startIfAllowed(activity, info)
            }
        )
        // Consent given in an earlier session is usable right away.
        startIfAllowed(activity, info)
    }

    private fun startIfAllowed(activity: Activity, info: ConsentInformation) {
        if (adsStarted || !info.canRequestAds()) return
        adsStarted = true
        MobileAds.initialize(activity.applicationContext) { AdGate.sdkReady = true }
    }

    fun privacyOptionsRequired(activity: Activity): Boolean =
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w("AdConsent", error.message)
        }
    }
}
