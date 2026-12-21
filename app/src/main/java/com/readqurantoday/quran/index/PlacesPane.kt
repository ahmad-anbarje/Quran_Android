package com.readqurantoday.quran.index

import android.app.Activity
import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.readqurantoday.quran.R
import com.readqurantoday.quran.account.Session
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.stats.Stats
import com.readqurantoday.quran.ui.Choice
import com.readqurantoday.quran.ui.SwipeTabs
import com.readqurantoday.quran.ui.ViewPages
import com.readqurantoday.quran.ui.ago
import com.readqurantoday.quran.ui.figures
import com.readqurantoday.quran.ui.fillSurahTitle
import com.readqurantoday.quran.ui.juzNamed
import com.readqurantoday.quran.ui.keepToColumn
import com.readqurantoday.quran.ui.pageNamed
import com.readqurantoday.quran.ui.sheet

// Places tab: pages read today and saved pages, a swipe apart and never mixed
class PlacesPane(
    private val host: Activity,
    strip: View,
    pager: ViewPager2,
    private val open: (Int) -> Unit
) {

    // Recycling lists, so a long history builds only the rows in view; each tab's name says what its list holds
    private val lists = List(LISTS) { PlacesList() }
    private val pages = lists.map { list ->
        (host.layoutInflater.inflate(R.layout.part_places_list, pager, false) as RecyclerView).apply {
            layoutManager = LinearLayoutManager(host)
            adapter = list
            addItemDecoration(PlacesSeams(list, host.getColor(R.color.line), resources.displayMetrics.density))
            keepToColumn()
        }
    }

    private val tabs = SwipeTabs(
        pager, strip,
        intArrayOf(R.string.places_tab_today, R.string.marks_col_saved),
        // The slide between lists is their movement; a rise on top of it blinked the rows out mid-swipe
        ViewPages(pages)
    )

    // Rebuilt on every return: reading changes the history and saved pages
    fun build() {
        fill(PAGES, readToday().map { read -> PlacesList.Item.Row { pageRow(it, read) } }, R.string.no_recent_pages)
        val saved = Settings.marks(host)
        val clear = if (saved.size > 1) listOf(PlacesList.Item.Action(host.getString(R.string.marks_clear), ::askClear)) else emptyList()
        fill(SAVED, saved.map { page -> PlacesList.Item.Row { savedRow(it, page) } } + clear, R.string.no_marks)
    }

    // Every saved page goes at once, after a yes: the one delete that asks first
    private fun askClear() {
        val count = Settings.marks(host).size
        // Signed in, the account loses them too, and the question says so
        val ask = if (Session.signedIn(host)) R.string.marks_clear_ask_synced else R.string.marks_clear_ask
        host.sheet(host.getString(ask, figures(count, host.resources)), listOf(Choice(host.getString(R.string.dl_delete_do)))) {
            Settings.clearMarks(host)
            build()
        }
    }

    private fun fill(list: Int, rows: List<PlacesList.Item>, none: Int) {
        lists[list].show(rows.ifEmpty { listOf(PlacesList.Item.Empty(host.getString(none))) })
    }

    // Every page today counted as read, as the achievements count them; newest first where the time is known
    private fun readToday(): List<Settings.Read> {
        val at = Settings.recentPages(host).associate { it.page to it.at }
        return Stats.day(host, Stats.today()).pages
            .map { page -> Settings.Read(Surahs.ofPage(page)?.id ?: 0, page, at[page] ?: 0L) }
            .sortedWith(compareByDescending<Settings.Read> { it.at }.thenBy { it.page })
    }

    // As the saved list: the surah in the mushaf's hand, its juz and page beneath
    private fun pageRow(row: View, read: Settings.Read) {
        place(row, R.drawable.ic_surahs, read.page)
        Surahs.ofPage(read.page)?.let { fillSurahTitle(row.findViewById(R.id.place_title), it.id, R.dimen.surah_title) }
        row.findViewById<TextView>(R.id.place_detail).text = where(read.page)
        stamp(row, read.at)
    }

    private fun savedRow(row: View, page: Int) {
        place(row, R.drawable.ic_bookmark, page)
        Surahs.ofPage(page)?.let { fillSurahTitle(row.findViewById(R.id.place_title), it.id, R.dimen.surah_title) }
        row.findViewById<TextView>(R.id.place_detail).text = where(page)
        row.findViewById<ImageView>(R.id.place_remove_icon).imageTintList =
            ColorStateList.valueOf(host.getColor(R.color.icon_btn))
        row.findViewById<View>(R.id.place_remove).apply {
            visibility = View.VISIBLE
            /* Dropping a saved page rebuilds the lists, so the list closes up at once. */
            setOnClickListener {
                Settings.toggleMark(host, page)
                build()
            }
        }
    }

    // How long ago; entries carried over from before times were kept have none
    private fun stamp(row: View, at: Long) {
        if (at <= 0L) return
        row.findViewById<TextView>(R.id.place_when).apply {
            text = ago(at, host.resources)
            visibility = View.VISIBLE
        }
    }

    /* The row every list shares: the disc with its icon, and the tap that goes there. */
    private fun place(row: View, icon: Int, page: Int) {
        row.findViewById<ImageView>(R.id.place_icon).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(host.getColor(R.color.accent))
        }
        row.setOnClickListener { open(page) }
    }

    /* "Juz 1 · Page 3", in the figures the page itself uses. */
    private fun where(page: Int): String {
        val at = pageNamed(page, host.resources)
        val juz = Surahs.juzOfPage(page)
        return if (juz <= 0) at else host.getString(
            R.string.place_line, juzNamed(juz, host.resources), at
        )
    }

    private companion object {
        const val LISTS = 2
        const val PAGES = 0
        const val SAVED = 1
    }
}
