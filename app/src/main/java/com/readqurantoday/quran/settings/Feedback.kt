package com.readqurantoday.quran.settings

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.Base64
import com.readqurantoday.quran.R
import com.readqurantoday.quran.audio.Recite
import com.readqurantoday.quran.data.Mushaf
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Sends a report to readqurantoday.com's feedback endpoint. */
object Feedback {

    private const val ENDPOINT = "https://readqurantoday.com/api/feedback"
    const val MIN_MESSAGE = 5
    // The server takes no more with one report
    const val MOST_SHOTS = 4

    const val BUG = "bug"

    /** What the report is about, with its label; the keys are what the server accepts. */
    val KINDS = listOf(
        BUG to R.string.fb_kind_bug,
        "suggestion" to R.string.fb_kind_suggestion,
        "feature" to R.string.fb_kind_feature,
        "other" to R.string.fb_kind_other
    )

    /** How much a problem gets in the way; null is "not sure". */
    val SEVERITIES = listOf(
        null to R.string.fb_severity_none,
        "low" to R.string.fb_severity_low,
        "medium" to R.string.fb_severity_medium,
        "high" to R.string.fb_severity_high
    )

    /** [shots] are JPEGs already shrunk to send. */
    data class Report(val kind: String, val severity: String?, val message: String, val email: String?, val shots: List<ByteArray> = emptyList())

    enum class Result { SENT, TOO_MANY, FAILED }

    /** The app and phone details sent with every report, and shown to the user as sent. */
    data class Details(
        val version: String, val android: String, val sdk: Int, val device: String, val language: String, val page: Int,
        val theme: String, val themeShown: String, val motion: String, val reciter: String?, val screen: String
    )

    fun details(context: Context): Details {
        val version = appVersion(context)
        val config = context.resources.configuration
        val theme = when (Settings.theme(context)) {
            Settings.LIGHT -> "light"
            Settings.DARK -> "dark"
            else -> "system"
        }
        val night = context.isNight
        val orientation = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
        return Details(
            version, Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
            "${Build.MANUFACTURER} ${Build.MODEL}", Settings.language(context), Settings.lastPage(context),
            theme = theme,
            themeShown = if (night) "dark" else "light",
            motion = if (Settings.pageTurn(context)) "turn" else "slide",
            reciter = Recite.chosen(context)?.name,
            screen = "$orientation ${config.screenWidthDp}x${config.screenHeightDp}"
        )
    }

    /** Blocking network call: run off the main thread. */
    fun send(context: Context, report: Report): Result {
        val d = details(context)
        val body = JSONObject()
            .put("source", "android")
            .put("kind", report.kind)
            .put("message", report.message)
            .apply {
                report.severity?.let { put("severity", it) }
                report.email?.let { put("email", it) }
                if (report.shots.isNotEmpty()) put("shots", JSONArray(report.shots.map { Base64.encodeToString(it, Base64.NO_WRAP) }))
            }
            .put("app", JSONObject()
                .put("version", d.version)
                .put("android", d.android)
                .put("sdk", d.sdk)
                .put("device", d.device)
                .put("language", d.language)
                .put("theme", d.theme)
                .put("themeShown", d.themeShown)
                .put("motion", d.motion)
                .put("screen", d.screen)
                .apply {
                    if (d.page in 1..Mushaf.PAGES) put("page", d.page)
                    d.reciter?.let { put("reciter", it.take(80)) }
                })
            .toString()
            .toByteArray()

        return try {
            val c = URL(ENDPOINT).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 8000
                // Pictures take a while to go up on a slow connection
                c.readTimeout = if (report.shots.isEmpty()) 8000 else 30000
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
                when (c.responseCode) {
                    201 -> Result.SENT
                    429 -> Result.TOO_MANY
                    else -> Result.FAILED
                }
            } finally {
                c.disconnect()
            }
        } catch (_: Exception) {
            Result.FAILED
        }
    }
}
