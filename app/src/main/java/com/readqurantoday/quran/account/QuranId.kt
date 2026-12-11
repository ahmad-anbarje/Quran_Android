package com.readqurantoday.quran.account

import android.content.Context

/** One Quran Foundation environment: its client, where its sign-in page is, and its User APIs. */
data class QuranIdEnv(val name: String, val clientId: String, val authorize: String, val api: String)

/** Quran ID's addresses for this build: the test build signs in to pre-live, the Play build to production. */
object QuranId {

    // Our Cloudflare helper holds the client secret; the website repo's quran-id/ is its code
    const val HELPER = "https://readqurantoday.com/quran-id"
    const val REDIRECT = "$HELPER/callback"
    const val SCOPES = "openid offline_access bookmark profile"

    // Pages are the same 604 in QCF V2 and our v4, so page bookmarks are kept in V2's mushaf
    const val MUSHAF = 1

    private val PRELIVE = QuranIdEnv(
        "prelive", "ff8c7c63-1eb0-410e-a59c-11e116480183",
        "https://prelive-oauth2.quran.com/oauth2/auth", "https://apis-prelive.quran.foundation/auth"
    )
    private val PRODUCTION = QuranIdEnv(
        "production", "e2143aa2-6c80-4112-aaec-5ebf02f302e1",
        "https://oauth2.quran.com/oauth2/auth", "https://apis.quran.foundation/auth"
    )

    fun env(context: Context) = if (context.packageName.endsWith(".dev")) PRELIVE else PRODUCTION

    // Which app the helper hands the sign-in back to: the start of state, as its callback reads it
    fun app(context: Context) = if (context.packageName.endsWith(".dev")) "dev" else "quran"
}
