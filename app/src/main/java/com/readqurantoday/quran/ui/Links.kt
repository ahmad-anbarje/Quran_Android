package com.readqurantoday.quran.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri

const val SITE_URL = "https://readqurantoday.com/"
const val PRIVACY_URL = "https://readqurantoday.com/privacy/"
const val SOURCE_URL = "https://github.com/ahmad-anbarje/Quran_Android"
const val DOCKER_URL = "https://hub.docker.com/r/ahmadanbarje/quran"

// With no browser on the phone, the address is shown so it can still be typed elsewhere
fun Activity.openLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        notice(url)
    }
}
