package com.readqurantoday.quran.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri

const val SITE_URL = "https://readqurantoday.com/"
const val PRIVACY_URL = "https://readqurantoday.com/privacy/"
const val STORE_URL = "https://play.google.com/store/apps/details?id=com.readqurantoday.quran"
const val SOURCE_URL = "https://github.com/ahmad-anbarje/Quran_Android"
const val DOCKER_URL = "https://hub.docker.com/r/ahmadanbarje/quran"
const val INSTAGRAM_URL = "https://www.instagram.com/readqurantoday/"
const val FACEBOOK_URL = "https://www.facebook.com/profile.php?id=61597210487799"
const val THREADS_URL = "https://www.threads.com/@readqurantoday"
const val TIKTOK_URL = "https://www.tiktok.com/@the_great_quran_offical"
const val TELEGRAM_URL = "https://t.me/readqurantoday"

// With no browser on the phone, the address is shown so it can still be typed elsewhere
fun Activity.openLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        notice(url)
    }
}
