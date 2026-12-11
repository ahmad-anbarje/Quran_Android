package com.readqurantoday.quran.account

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import androidx.core.os.HandlerCompat
import com.readqurantoday.quran.settings.Settings
import java.util.concurrent.Executors

/**
 * Keeps the saved pages and the last page read the same here and in the reader's Quran ID account.
 *
 * Saved pages merge three ways against the set both sides last agreed on, so an add or a removal on either side
 * carries over; the first sync only adds. The last page read is Quran ID's first reading bookmark slot, and the
 * side that moved last wins.
 */
object Sync {

    // Left out of backups with the session: it describes this phone's sign-in
    const val PREFS = "quran-id-sync"
    private const val AGREED = "agreed"
    private const val MERGED = "merged"
    private const val READ_AT = "read-at"
    private const val SENT_AT = "sent-at"

    // Saved pages go out soon after a change; the last page waits for the reading to settle
    private const val AFTER_MARK = 3_000L
    private const val AFTER_READ = 20_000L
    // A screen coming back asks at most this often
    private const val MIN_GAP = 60_000L

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    // Marks the one waiting run, so a newer change replaces it
    private val waiting = Any()
    private var lastRun = 0L

    private fun store(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** A saved page was added or removed here. */
    fun marksChanged(context: Context) = soon(context, AFTER_MARK)

    /** A page was read; it becomes the last page in the account once reading settles. */
    fun read(context: Context) {
        store(context).edit { putLong(READ_AT, System.currentTimeMillis()) }
        soon(context, AFTER_READ)
    }

    /** A screen came back into view: catch up with the account, unless that was done a moment ago. */
    fun resumed(context: Context) {
        if (System.currentTimeMillis() - lastRun > MIN_GAP) soon(context)
    }

    fun soon(context: Context, delay: Long = 0) {
        if (!Session.signedIn(context)) return
        val app = context.applicationContext
        main.removeCallbacksAndMessages(waiting)
        HandlerCompat.postDelayed(main, { worker.execute { once(app) } }, waiting, delay)
    }

    /** On sign-out: the next sign-in starts afresh, merging and taking nothing away. */
    fun forget(context: Context) {
        main.removeCallbacksAndMessages(waiting)
        store(context).edit { clear() }
    }

    private fun once(context: Context) {
        lastRun = System.currentTimeMillis()
        val token = Session.accessToken(context) ?: return
        val api = UserApi(context, token)
        marks(context, api)
        lastPage(context, api)
    }

    // --- saved pages ---

    private fun marks(context: Context, api: UserApi) {
        val remote = api.pageBookmarks() ?: return
        val local = Settings.marks(context).toSet()
        val prefs = store(context)
        val agreed = prefs.getStringSet(AGREED, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        val first = !prefs.getBoolean(MERGED, false)

        val localAdds = if (first) local else local - agreed
        val localGone = if (first) emptySet() else agreed - local
        val remoteAdds = if (first) remote.keys else remote.keys - agreed
        val remoteGone = if (first) emptySet() else agreed - remote.keys

        // A page that failed to go out stays out of the agreed set, so it is tried again next time
        val sent = (localAdds - remote.keys).filter { api.addPage(it) }.toSet()
        val failedAdds = localAdds - remote.keys - sent
        val removed = localGone.filter { page -> remote[page]?.let(api::delete) ?: true }.toSet()
        val failedRemovals = localGone - removed

        val kept = (local + (remoteAdds - local) - (remoteGone - localAdds)).toSet()
        if (kept != local) Settings.storeMarks(context, kept)
        prefs.edit {
            putStringSet(AGREED, ((kept - failedAdds) + failedRemovals).map { it.toString() }.toSet())
            putBoolean(MERGED, true)
        }
    }

    // --- the last page read ---

    private fun lastPage(context: Context, api: UserApi) {
        val prefs = store(context)
        val readAt = prefs.getLong(READ_AT, 0)
        val remote = api.readingSlot()
        if (remote != null && remote.second > readAt) {
            if (remote.first != Settings.lastPage(context)) Settings.storeLastPage(context, remote.first)
            prefs.edit { putLong(READ_AT, remote.second); putLong(SENT_AT, remote.second) }
            return
        }
        val page = Settings.lastPage(context)
        if (page > 0 && readAt > prefs.getLong(SENT_AT, 0) && api.setReadingSlot(page)) {
            prefs.edit { putLong(SENT_AT, readAt) }
        }
    }
}
