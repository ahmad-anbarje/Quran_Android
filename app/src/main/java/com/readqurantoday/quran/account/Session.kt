package com.readqurantoday.quran.account

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import org.json.JSONObject

/** The signed-in reader's Quran ID tokens, sealed on the phone and renewed through our helper. */
object Session {

    // Left out of backups (res/xml/backup_*.xml): a sign-in belongs to this phone
    const val PREFS = "quran-id"
    private const val TOKENS = "tokens"
    private const val NAME = "name"
    // Renewed a minute early, so a request never sets out with a token about to lapse
    private const val MARGIN = 60_000L

    private fun store(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun signedIn(context: Context) = store(context).contains(TOKENS)

    /** The reader's name from Quran ID, when it gave one. */
    fun name(context: Context): String? = store(context).getString(NAME, null)

    /** Keeps a token response: the tokens sealed, the reader's name from its ID token. */
    fun keep(context: Context, reply: JSONObject) {
        val old = tokens(context)
        val tokens = JSONObject()
            .put("access", reply.getString("access_token"))
            // A renewal may leave the refresh token as it was
            .put("refresh", reply.optString("refresh_token").ifEmpty { old?.optString("refresh").orEmpty() })
            .put("expires", System.currentTimeMillis() + reply.optLong("expires_in", 3600) * 1000)
        store(context).edit {
            putString(TOKENS, seal(tokens.toString()))
            nameOf(reply.optString("id_token"))?.let { putString(NAME, it) }
        }
    }

    fun signOut(context: Context) {
        store(context).edit { clear() }
        Sync.forget(context)
    }

    /** A live access token, renewed first when it is about to lapse; null when signed out or the sign-in has ended. Off the main thread. */
    fun accessToken(context: Context): String? {
        val tokens = tokens(context) ?: return null
        if (tokens.getLong("expires") - MARGIN > System.currentTimeMillis()) return tokens.getString("access")
        val reply = request(
            "${QuranId.HELPER}/refresh", "POST",
            JSONObject().put("env", QuranId.env(context).name).put("refresh_token", tokens.optString("refresh")).toString()
        )
        // Refused, the sign-in is over and the reader signs in again; unreached, it is tried next time
        if (reply.status in 400..499) signOut(context)
        if (!reply.ok) return null
        keep(context, JSONObject(reply.body))
        return tokens(context)?.getString("access")
    }

    private fun tokens(context: Context): JSONObject? =
        store(context).getString(TOKENS, null)?.let(::unseal)?.let(::JSONObject)

    // The ID token comes straight from Quran Foundation through our helper, so its claims are read without a check
    private fun nameOf(idToken: String): String? {
        val payload = idToken.split(".").getOrNull(1) ?: return null
        val claims = try {
            JSONObject(String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)))
        } catch (_: Exception) {
            return null
        }
        val full = claims.optString("name")
        if (full.isNotBlank()) return full
        val first = claims.optString("given_name").ifBlank { claims.optString("first_name") }
        val last = claims.optString("family_name").ifBlank { claims.optString("last_name") }
        return "$first $last".trim().ifBlank { null }
    }
}
