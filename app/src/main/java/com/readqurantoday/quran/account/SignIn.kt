package com.readqurantoday.quran.account

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.edit
import androidx.core.net.toUri
import com.readqurantoday.quran.ui.notice
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

/** Sign-in with Quran ID: its own page in a browser tab, with PKCE, the code exchanged through our helper. */
object SignIn {

    // What this sign-in must come back with; kept beside the session, out of backups
    private const val PENDING_STATE = "pending-state"
    private const val PENDING_VERIFIER = "pending-verifier"

    private fun store(context: Context) = context.getSharedPreferences(Session.PREFS, Context.MODE_PRIVATE)

    private fun random(bytes: Int): String {
        val b = ByteArray(bytes).also { SecureRandom().nextBytes(it) }
        return Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    /** Opens Quran ID's sign-in page; it returns through the helper to [SignInReturn]. */
    fun start(activity: Activity) {
        val env = QuranId.env(activity)
        val verifier = random(32)
        val state = "${QuranId.app(activity)}.${random(16)}"
        store(activity).edit { putString(PENDING_STATE, state); putString(PENDING_VERIFIER, verifier) }

        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val page = env.authorize.toUri().buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", env.clientId)
            .appendQueryParameter("redirect_uri", QuranId.REDIRECT)
            .appendQueryParameter("scope", QuranId.SCOPES)
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
        try {
            CustomTabsIntent.Builder().build().launchUrl(activity, page)
        } catch (_: ActivityNotFoundException) {
            // No browser on the phone: the address is shown, as for every other link
            activity.notice(page.toString())
        }
    }

    /** Finishes a sign-in from the address it came back to: true when the reader is now signed in. Off the main thread. */
    fun complete(context: Context, back: Uri): Boolean {
        val pending = store(context)
        val state = pending.getString(PENDING_STATE, null)
        val verifier = pending.getString(PENDING_VERIFIER, null)
        pending.edit { remove(PENDING_STATE); remove(PENDING_VERIFIER) }

        val code = back.getQueryParameter("code")
        // Only the sign-in this phone began, so a stray link cannot sign it in to someone else's account
        if (code == null || state == null || verifier == null || back.getQueryParameter("state") != state) return false

        val reply = request(
            "${QuranId.HELPER}/token", "POST",
            JSONObject().put("env", QuranId.env(context).name).put("code", code).put("code_verifier", verifier).toString()
        )
        if (!reply.ok) return false
        Session.keep(context, JSONObject(reply.body))
        return true
    }
}
