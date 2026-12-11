package com.readqurantoday.quran.account

import android.content.Context
import com.readqurantoday.quran.data.Ayat
import com.readqurantoday.quran.data.Mushaf
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** The few User APIs the sync needs, with the reader's token. */
class UserApi(context: Context, private val token: String) {

    private val env = QuranId.env(context)
    private val headers get() = mapOf("x-auth-token" to token, "x-client-id" to env.clientId)

    private fun call(path: String, method: String = "GET", body: JSONObject? = null) =
        request(env.api + path, method, body?.toString(), headers)

    /** Saved pages in the account, page to bookmark id; null when the account could not be read. */
    fun pageBookmarks(): Map<Int, String>? {
        val out = HashMap<Int, String>()
        var after: String? = null
        do {
            val reply = call("/v1/bookmarks?type=page&mushafId=${QuranId.MUSHAF}&first=20" + (after?.let { "&after=$it" } ?: ""))
            if (!reply.ok) return null
            val json = JSONObject(reply.body)
            val rows = json.optJSONArray("data") ?: JSONArray()
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                // Quran.com marks the page in reading as a bookmark too; that is the last page read, not a saved one
                if (row.optBoolean("isReading") && !row.optBoolean("isInDefaultCollection")) continue
                out[row.getInt("key")] = row.getString("id")
            }
            val paging = json.optJSONObject("pagination")
            after = if (paging?.optBoolean("hasNextPage") == true) paging.optString("endCursor").ifEmpty { null } else null
        } while (after != null)
        return out
    }

    fun addPage(page: Int) = call("/v1/bookmarks", "POST",
        JSONObject().put("key", page).put("type", "page").put("mushafId", QuranId.MUSHAF)).ok

    fun delete(id: String) = call("/v1/bookmarks/$id", "DELETE").ok

    /** The first reading bookmark slot as a page and when it last moved, or null when it is empty or unread. */
    fun readingSlot(): Pair<Int, Long>? {
        val reply = call("/v1/reading-bookmarks")
        if (!reply.ok) return null
        val data = JSONObject(reply.body).opt("data")
        val rows = data as? JSONArray ?: JSONArray().apply { (data as? JSONObject)?.let { put(it) } }
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            if (row.optInt("slot") != 1 || row.isNull("key")) continue
            val page = when (row.optString("type")) {
                "page" -> row.getInt("key")
                // Saved on Quran.com at an ayah: the page it opens on here
                "ayah" -> Ayat.pageOf(row.getInt("key"), row.optInt("verseNumber"))
                else -> 0
            }
            return if (page in 1..Mushaf.PAGES) page to millis(row.optString("updatedAt")) else null
        }
        return null
    }

    fun setReadingSlot(page: Int) = call("/v1/reading-bookmarks", "POST",
        JSONObject().put("slot", 1).put("key", page).put("type", "page").put("mushafId", QuranId.MUSHAF)).ok
}

// ISO times as the API writes them, with or without milliseconds; java.time would need Android 8
private fun millis(iso: String): Long {
    for (pattern in listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX")) {
        val format = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        runCatching { return format.parse(iso)!!.time }
    }
    return 0
}
