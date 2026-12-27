package com.readqurantoday.quran.index

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.audio.Recite
import com.readqurantoday.quran.data.Search
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.ui.called
import com.readqurantoday.quran.ui.figures

// Surah list, or search results in sections when something is typed
class SurahAdapter(
    private val all: List<Surahs.Surah>,
    private val names: Typeface?,
    private val onOpen: (Surahs.Surah) -> Unit,
    private val onPage: (Int) -> Unit,
    private val onVerse: (Int, Int) -> Unit,
    private val onPlay: (Surahs.Surah) -> Unit,
    private val onPlayPage: (Int) -> Unit,
    private val onPlayVerse: (Int, Int) -> Unit,
    private val onReciter: (Surahs.Surah) -> Unit,
    private val playingId: () -> Int,
    // The index shows every surah until something is typed; search shows nothing until then
    private val blankShowsAll: Boolean = true
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val T_NAME = 0
        private const val T_HEAD = 1
        private const val T_PAGE = 2
        private const val T_NONE = 3
        private const val T_VERSE = 4
    }

    class Head(v: View) : RecyclerView.ViewHolder(v)
    class None(v: View) : RecyclerView.ViewHolder(v)

    // Everything a bind touches, found once
    class Page(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.page_title)
        val where: TextView = v.findViewById(R.id.page_where)
        val play: View = v.findViewById(R.id.btn_play)
        val reciter: View = v.findViewById(R.id.btn_reciter)
        val playButton = PlayButton(v)
    }

    class Verse(v: View) : RecyclerView.ViewHolder(v) {
        val play: View = v.findViewById(R.id.btn_play)
        val reciter: View = v.findViewById(R.id.btn_reciter)
        val playButton = PlayButton(v)
    }

    private var fit: SurahFit? = null

    private fun fitFor(list: ViewGroup) = fit ?: surahFit(list, all, names)?.also { fit = it } ?: SurahFit()

    private val whole = all.map { Search.Hit.Name(it) }
    private var shown: List<Search.Hit> = if (blankShowsAll) whole else emptyList()

    /** Hand the box's contents over; an empty box shows the whole index, or nothing. */
    fun submit(query: String) {
        val plan = Search.plan(query, all)
        shown = plan.ifEmpty { if (blankShowsAll) whole else emptyList() }
        notifyDataSetChanged()
    }

    override fun getItemCount() = shown.size

    override fun getItemViewType(position: Int) = when (shown[position]) {
        is Search.Hit.Name  -> T_NAME
        is Search.Hit.Head  -> T_HEAD
        is Search.Hit.Page  -> T_PAGE
        is Search.Hit.None  -> T_NONE
        is Search.Hit.Verse -> T_VERSE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val blow = LayoutInflater.from(parent.context)
        return when (viewType) {
            T_HEAD  -> Head(blow.inflate(R.layout.item_search_head, parent, false))
            T_PAGE  -> Page(blow.inflate(R.layout.item_search_page, parent, false))
            T_NONE  -> None(blow.inflate(R.layout.item_search_none, parent, false))
            T_VERSE -> Verse(blow.inflate(R.layout.item_search_ayah, parent, false))
            else    -> SurahRow(blow.inflate(R.layout.item_surah, parent, false), names, fitFor(parent))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val hit = shown[position]) {
            is Search.Hit.None  -> Unit
            is Search.Hit.Head  -> (holder.itemView as TextView).setText(hit.title)
            is Search.Hit.Page  -> bindPage(holder as Page, hit.page)
            is Search.Hit.Verse -> bindVerse(holder as Verse, hit)
            is Search.Hit.Name  -> bindSurah(holder as SurahRow, hit.surah, position)
        }
    }

    private fun bindVerse(holder: Verse, hit: Search.Hit.Verse) {
        val row = holder.itemView
        val a = hit.ayah
        fillAyahRow(row, hit)

        row.setOnClickListener { onVerse(a.surah, a.ayah) }
        holder.play.setOnClickListener { onPlayVerse(a.surah, a.ayah) }
        Surahs.of(a.surah)?.let { s -> holder.reciter.setOnClickListener { onReciter(s) } }
        val here = Recite.playing == a.surah && Recite.playingAyah(row.context) == a.ayah
        holder.playButton.say(playing = here && Recite.wantsToPlay(), waiting = here && Recite.waiting())
    }

    private fun bindPage(holder: Page, page: Int) {
        val row = holder.itemView
        val ctx = row.context
        holder.title.text = ctx.getString(R.string.search_page, figures(page, ctx.resources))
        val surah = Surahs.headOfPage(page)
        holder.where.text = if (surah == null) "" else ctx.getString(R.string.search_page_in, surah.called(ctx.resources))
        holder.where.visibility = if (surah == null) View.GONE else View.VISIBLE
        row.setOnClickListener { onPage(page) }
        holder.play.setOnClickListener { onPlayPage(page) }
        Surahs.ofPage(page)?.let { s -> holder.reciter.setOnClickListener { onReciter(s) } }
        val here = Recite.playingPage(ctx) == page
        holder.playButton.say(playing = here && Recite.wantsToPlay(), waiting = here && Recite.waiting())
    }

    private fun bindSurah(holder: SurahRow, s: Surahs.Surah, position: Int) {
        holder.fill(s)
        /* The seam belongs between two surahs, not under the last of a section. */
        val next = shown.getOrNull(position + 1)
        holder.divider.visibility = if (next is Search.Hit.Name) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener { onOpen(s) }
        holder.playBtn.setOnClickListener { onPlay(s) }
        holder.reciterBtn.setOnClickListener { onReciter(s) }

        // playing: the assigned track even if paused; active: currently running. Only the row's button tells it
        val playing = playingId() == s.id
        val active  = playing && Recite.wantsToPlay()
        holder.playButton.say(playing = active, waiting = playing && Recite.waiting())
    }
}
