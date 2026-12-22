package com.readqurantoday.quran.settings

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import com.readqurantoday.quran.R
import com.readqurantoday.quran.account.Sync
import com.readqurantoday.quran.data.Mushaf
import java.util.Locale

object Settings {

    private const val PREFS = "reader"
    private const val THEME = "theme"
    private const val MARKS = "bookmarks"
    private const val LAST_PAGE = "last-page"
    private const val RECITER = "reciter"
    private const val LANG = "language"
    private const val HL_COLOR      = "hl-color"
    private const val AYAH_COLOR    = "ayah-color"
    // Old on/off bold keys, still read until a weight is chosen
    private const val BOLD_LIT      = "bold-lit"
    private const val BOLD_AYAH     = "bold-ayah"
    private const val BOLD_INK      = "bold-ink"
    private const val INK_WEIGHT    = "ink-weight"
    private const val LIT_WEIGHT    = "lit-weight"
    private const val AYAH_WEIGHT   = "ayah-weight"
    private const val LABEL_WEIGHT  = "label-weight"
    /* Suffixed -day or -night: see themed(). */
    private const val INK_COLOR     = "ink-color"
    private const val PAPER_COLOR   = "paper-color"

    const val BY_SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2

    private fun store(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // --- theme ---

    fun theme(context: Context) = store(context).getInt(THEME, BY_SYSTEM)

    fun setTheme(context: Context, mode: Int) {
        store(context).edit { putInt(THEME, mode) }
        apply(mode)
    }

    fun applyTheme(context: Context) = apply(theme(context))

    private fun apply(mode: Int) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    // --- look ---

    private const val LOOK = "look"
    const val LOOK_BLUE = 0
    const val LOOK_GREEN = 1

    /** The app's whole look, its colours and shapes: blue, or green and gold. */
    fun look(context: Context) = store(context).getInt(LOOK, LOOK_BLUE)

    fun setLook(context: Context, look: Int) = store(context).edit { putInt(LOOK, look) }

    /**
     * The override that puts a screen now in [now] into the look chosen, null for the blue one. The green look's
     * resources are filed under the desk UI mode, which no phone is in, so a screen put in that mode draws from them.
     */
    fun lookOverride(context: Context, now: Configuration): Configuration? {
        if (look(context) != LOOK_GREEN) return null
        return Configuration().apply {
            uiMode = (now.uiMode and Configuration.UI_MODE_TYPE_MASK.inv()) or Configuration.UI_MODE_TYPE_DESK
            // An override replaces the ones under it, so the language is carried too
            setLocales(now.locales)
        }
    }

    private const val STYLE_ADVANCED = "style-advanced"

    /** Whether reading style shows each colour and weight to set by hand. */
    fun styleAdvanced(context: Context) = store(context).getBoolean(STYLE_ADVANCED, false)

    fun setStyleAdvanced(context: Context, on: Boolean) = store(context).edit { putBoolean(STYLE_ADVANCED, on) }

    // --- saved pages ---

    fun marks(context: Context): List<Int> =
        store(context).getStringSet(MARKS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .sorted()

    fun clearMarks(context: Context) {
        store(context).edit { remove(MARKS) }
        Sync.marksChanged(context)
    }

    fun marked(context: Context, page: Int) = marks(context).contains(page)

    fun toggleMark(context: Context, page: Int): Boolean {
        val kept = marks(context).toMutableSet()
        val on = kept.add(page)
        if (!on) kept.remove(page)
        storeMarks(context, kept)
        Sync.marksChanged(context)
        return on
    }

    /** The saved pages as given, without telling the sync: it is the sync that calls this. */
    fun storeMarks(context: Context, pages: Set<Int>) =
        store(context).edit { putStringSet(MARKS, pages.map { it.toString() }.toSet()) }

    // --- language ---

    /** The app's own language: the one chosen to read in, else the one kept before every language had the app's words. */
    fun language(context: Context): String =
        readerLanguage(context) ?: store(context).getString(LANG, null) ?: "ar"

    fun applyLanguage(context: Context) = speak(language(context))

    /** [base] with the chosen language, when the system has not applied it yet. */
    fun inLanguage(base: Context): Context {
        val want = Locale.forLanguageTag(language(base))
        val config = base.resources.configuration
        if (config.locales[0].language == want.language) return base
        // Views set to follow the locale take their direction from the default, not the context
        Locale.setDefault(want)
        return base.createConfigurationContext(Configuration(config).apply { setLocale(want) })
    }

    private const val READER_LANG = "reader-language"

    /** The language chosen to read in, which translations and word meanings follow; null until one is chosen. */
    fun readerLanguage(context: Context): String? = store(context).getString(READER_LANG, null)

    /** Takes [tag] as the reader's language: the app speaks it, and the translation follows it afresh. */
    fun setReaderLanguage(context: Context, tag: String) {
        store(context).edit {
            putString(READER_LANG, tag)
            remove(TRANSLATION)
            remove(MEANING_TAFSIR)
        }
        speak(tag)
    }

    private fun speak(tag: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    // --- reciter ---

    fun reciter(context: Context): String? = store(context).getString(RECITER, null)

    fun setReciter(context: Context, id: String) {
        store(context).edit { putString(RECITER, id) }
    }

    // --- last page ---

    fun lastPage(context: Context) = store(context).getInt(LAST_PAGE, 0)

    fun setLastPage(context: Context, page: Int) {
        storeLastPage(context, page)
        Sync.read(context)
    }

    /** The last page as given, without telling the sync: it is the sync that calls this. */
    fun storeLastPage(context: Context, page: Int) = store(context).edit { putInt(LAST_PAGE, page) }

    // --- page motion ---

    private const val PAGE_TURN = "page-turn"

    /* Turn pages like paper (true) or slide them (false, the default). */
    fun pageTurn(context: Context) = store(context).getBoolean(PAGE_TURN, false)

    fun setPageTurn(context: Context, on: Boolean) {
        store(context).edit { putBoolean(PAGE_TURN, on) }
    }

    // --- recitation speed ---

    private const val SPEED = "speed"

    /* How fast recitation plays; 1 is as recorded. */
    fun speed(context: Context) = store(context).getFloat(SPEED, 1f)

    fun setSpeed(context: Context, speed: Float) {
        store(context).edit { putFloat(SPEED, speed) }
    }

    // --- transliteration ---

    private const val TRANSLIT = "translit"

    private const val TAJWEED = "tajweed"

    /* A Latin reading over the lit word; on until the reader turns it off. */
    /** A context that decides pronunciation for itself, as a video's drawing does, rather than by this setting. */
    interface OwnPhonetics {
        val phonetics: Boolean
        // The word's meaning under its pronunciation, as the reader shows it
        val meaning: Boolean
    }

    fun translit(context: Context) = (context as? OwnPhonetics)?.phonetics ?: store(context).getBoolean(TRANSLIT, true)

    fun setTranslit(context: Context, on: Boolean) {
        store(context).edit { putBoolean(TRANSLIT, on) }
    }

    /** Whether pages are drawn in the coloured Tajweed edition. */
    fun tajweed(context: Context) = store(context).getBoolean(TAJWEED, false)

    fun setTajweed(context: Context, on: Boolean) {
        store(context).edit { putBoolean(TAJWEED, on) }
        restyled()
    }

    // --- translation and tafsir ---

    private const val MEANING_TAFSIR = "meaning-tafsir"
    private const val TRANSLATION = "translation"

    /** Whether the meaning sheet opens on the tafsir; until one is read, as the app's language suggests. */
    fun meaningTafsir(context: Context) = store(context).getBoolean(MEANING_TAFSIR, language(context) == "ar")

    fun setMeaningTafsir(context: Context, on: Boolean) = store(context).edit { putBoolean(MEANING_TAFSIR, on) }

    /** The translation chosen, by its id in the list; null until one is. */
    fun translation(context: Context): String? = store(context).getString(TRANSLATION, null)

    fun setTranslation(context: Context, id: String) = store(context).edit { putString(TRANSLATION, id) }

    // --- recently read ---

    /** A place read lately: its surah, the page, and when, in epoch ms (0 unknown). */
    data class Read(val surah: Int, val page: Int, val at: Long)

    private const val RECENT = "recent"
    private const val RECENT_PAGES = "recent_pages"

    // Every surah and every page read, once each, with when it was last read
    private const val SURAHS_KEPT = Mushaf.SURAHS
    private const val PAGES_KEPT = Mushaf.PAGES

    /** Surahs read lately, newest first, each at the page it was left on. */
    private fun recent(ctx: Context): List<Read> = reads(ctx, RECENT)

    /** Pages read lately, newest first, each once. Until any were kept, the surahs' last pages stand in. */
    fun recentPages(ctx: Context): List<Read> =
        reads(ctx, RECENT_PAGES).ifEmpty { recent(ctx).sortedByDescending { it.at } }.take(PAGES_KEPT)

    /** Note that [page] of [surah] was just read. */
    fun noteRead(ctx: Context, surah: Int, page: Int) {
        if (surah <= 0 || page <= 0) return
        val now = Read(surah, page, System.currentTimeMillis())
        store(ctx).edit {
            putString(RECENT, said((listOf(now) + recent(ctx).filter { it.surah != surah }).take(SURAHS_KEPT)))
            putString(RECENT_PAGES, said((listOf(now) + recentPages(ctx).filter { it.page != page }).take(PAGES_KEPT)))
        }
    }

    private fun reads(ctx: Context, key: String): List<Read> =
        store(ctx).getString(key, "").orEmpty().split(';').mapNotNull { entry ->
            val p = entry.split(':')
            if (p.size != 3) return@mapNotNull null
            val surah = p[0].toIntOrNull() ?: return@mapNotNull null
            val page = p[1].toIntOrNull() ?: return@mapNotNull null
            Read(surah, page, p[2].toLongOrNull() ?: 0L)
        }

    private fun said(reads: List<Read>) = reads.joinToString(";") { "${it.surah}:${it.page}:${it.at}" }

    // --- page style ---

    // Bumped by any style change; pages re-read their style when it differs
    @Volatile
    var styleVersion = 0
        private set

    private fun restyled() { styleVersion++ }

    private const val PAGE_FRAME = "page-frame"
    private const val HEAD_GUIDES = "head-guides"

    /** Test builds only: red lines where the status band, the border and the camera end. */
    fun headGuides(ctx: Context) = pageTuning(ctx) && store(ctx).getBoolean(HEAD_GUIDES, false)

    /** Whether this is a debuggable test build, not the Play one. */
    fun testBuild(ctx: Context) = ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Whether a test build offers the page tuning switches; off until the page is tuned again. */
    fun pageTuning(ctx: Context) = PAGE_TUNING && testBuild(ctx)

    private const val PAGE_TUNING = false

    private const val TUNE = "tune-"
    private const val TUNE_ON = "tune-on-"
    private const val TUNE_PANEL = "tune-panel"

    /** Test builds only: the page measures' steppers shown over the reader. */
    fun tunePanel(ctx: Context) = pageTuning(ctx) && store(ctx).getBoolean(TUNE_PANEL, false)

    /** While the tuning panel shows: a page switch set by hand, else [default]. */
    fun tuneOn(ctx: Context, key: String, default: Boolean) =
        if (tunePanel(ctx)) store(ctx).getBoolean(TUNE_ON + key, default) else default

    fun setTuneOn(ctx: Context, key: String, on: Boolean) {
        store(ctx).edit { putBoolean(TUNE_ON + key, on) }
        restyled()
    }

    fun resetTune(ctx: Context, keys: List<String>) {
        store(ctx).edit { keys.forEach { remove(TUNE + it); remove(TUNE_ON + it) } }
        restyled()
    }

    fun setTunePanel(ctx: Context, on: Boolean) = store(ctx).edit { putBoolean(TUNE_PANEL, on) }

    /** While the tuning panel shows: a page measure set by hand, else [default]. */
    fun tune(ctx: Context, key: String, default: Int) =
        if (tunePanel(ctx)) store(ctx).getInt(TUNE + key, default) else default

    // Keys an earlier test build kept as another kind, dropped so they read as their default
    fun dropStaleTune(ctx: Context) {
        val all = store(ctx).all
        store(ctx).edit {
            all.forEach { (k, v) -> if (k.startsWith(TUNE) && !k.startsWith(TUNE_ON) && v !is Int && k != TUNE_PANEL) remove(k) }
        }
    }

    fun setTune(ctx: Context, key: String, value: Int) {
        store(ctx).edit { putInt(TUNE + key, value) }
        restyled()
    }

    fun setHeadGuides(ctx: Context, on: Boolean) {
        store(ctx).edit { putBoolean(HEAD_GUIDES, on) }
        restyled()
    }

    /** Whether the page wears its band, almonds and rule, by day and by night alike; the labels' cartouches stay either way. */
    fun pageFrame(ctx: Context) = store(ctx).run {
        // Before one switch, day and night each kept their own; the day's choice carries over
        if (contains(PAGE_FRAME)) getBoolean(PAGE_FRAME, true) else getBoolean("$PAGE_FRAME-day", true)
    }

    fun setPageFrame(ctx: Context, on: Boolean) {
        store(ctx).edit {
            putBoolean(PAGE_FRAME, on)
            remove("$PAGE_FRAME-day")
            remove("$PAGE_FRAME-night")
        }
        restyled()
    }

    // --- reading style ---

    // Style is stored per theme so dark ink chosen by day does not land on dark paper at night
    private fun themed(ctx: Context, key: String): String = key + if (ctx.isNight) "-night" else "-day"

    // Own value, else a colour saved before per-theme keys (0 = unset), else the theme default
    private fun colour(ctx: Context, key: String, shared: String?, default: Int): Int {
        val s = store(ctx)
        val own = themed(ctx, key)
        return when {
            s.contains(own) -> s.getInt(own, 0)
            shared != null && s.getInt(shared, 0) != 0 -> s.getInt(shared, 0)
            else -> ctx.getColor(default)
        }
    }

    private fun setColour(ctx: Context, key: String, color: Int) {
        store(ctx).edit { putInt(themed(ctx, key), color) }
        restyled()
    }

    // Clears the old shared key too, or it would outrank the restored default
    private fun resetColour(ctx: Context, key: String, shared: String?) {
        store(ctx).edit {
            remove(themed(ctx, key))
            if (shared != null) remove(shared)
        }
        restyled()
    }

    // --- colours ---

    /* The lit word. ink_lit is themed: a red legible on cream by day, a quiet blue by night. */
    fun highlightColor(ctx: Context) = colour(ctx, HL_COLOR, HL_COLOR, R.color.ink_lit)
    fun setHighlightColor(ctx: Context, color: Int) = setColour(ctx, HL_COLOR, color)
    fun resetHighlightColor(ctx: Context) = resetColour(ctx, HL_COLOR, HL_COLOR)

    /* The ayah markers. ayah_mark is themed: the accent blue by day, a lighter blue by night. */
    fun resolvedAyahColor(ctx: Context) = colour(ctx, AYAH_COLOR, AYAH_COLOR, R.color.ayah_mark)

    /** Whether the reader chose the markers' colour; until then they are drawn as the website's medallions. */
    fun ownAyahColor(ctx: Context) = store(ctx).run { contains(themed(ctx, AYAH_COLOR)) || getInt(AYAH_COLOR, 0) != 0 }
    fun setAyahColor(ctx: Context, color: Int) = setColour(ctx, AYAH_COLOR, color)
    fun resetAyahColor(ctx: Context) = resetColour(ctx, AYAH_COLOR, AYAH_COLOR)

    fun inkColor(ctx: Context) = colour(ctx, INK_COLOR, null, R.color.ink)
    fun setInkColor(ctx: Context, color: Int) = setColour(ctx, INK_COLOR, color)
    fun resetInkColor(ctx: Context) = resetColour(ctx, INK_COLOR, null)

    fun paperColor(ctx: Context) = colour(ctx, PAPER_COLOR, null, R.color.paper)
    fun setPaperColor(ctx: Context, color: Int) = setColour(ctx, PAPER_COLOR, color)
    fun resetPaperColor(ctx: Context) = resetColour(ctx, PAPER_COLOR, null)

    // --- weights ---

    const val WEIGHT_REGULAR = 0
    const val WEIGHT_LIGHT = 1
    const val WEIGHT_MEDIUM = 2
    const val WEIGHT_BOLD = 3

    // Own value, else a pre-per-theme weight, else the old bold flag if ever set, else the default
    private fun weight(ctx: Context, key: String, old: String, default: Int): Int {
        val s = store(ctx)
        val own = themed(ctx, key)
        return when {
            s.contains(own) -> s.getInt(own, WEIGHT_REGULAR)
            s.contains(key) -> s.getInt(key, WEIGHT_REGULAR)
            s.contains(old) -> if (s.getBoolean(old, false)) WEIGHT_BOLD else WEIGHT_REGULAR
            else -> ctx.resources.getInteger(default)
        }
    }

    private fun setWeight(ctx: Context, key: String, weight: Int) {
        store(ctx).edit { putInt(themed(ctx, key), weight) }
        restyled()
    }

    fun inkWeight(ctx: Context) = weight(ctx, INK_WEIGHT, BOLD_INK, R.integer.default_ink_weight)
    fun setInkWeight(ctx: Context, weight: Int) = setWeight(ctx, INK_WEIGHT, weight)

    fun litWeight(ctx: Context) = weight(ctx, LIT_WEIGHT, BOLD_LIT, R.integer.default_lit_weight)
    fun setLitWeight(ctx: Context, weight: Int) = setWeight(ctx, LIT_WEIGHT, weight)

    fun ayahWeight(ctx: Context) = weight(ctx, AYAH_WEIGHT, BOLD_AYAH, R.integer.default_ayah_weight)
    fun setAyahWeight(ctx: Context, weight: Int) = setWeight(ctx, AYAH_WEIGHT, weight)

    /** The juz, hizb and page numbers around the page; the surah name keeps its own calligraphy. */
    fun labelWeight(ctx: Context) = weight(ctx, LABEL_WEIGHT, LABEL_WEIGHT, R.integer.default_label_weight)
    fun setLabelWeight(ctx: Context, weight: Int) = setWeight(ctx, LABEL_WEIGHT, weight)

    // Removes pre-per-theme keys too, or they would outrank the restored defaults
    fun resetStyle(ctx: Context) {
        store(ctx).edit {
            for (key in listOf(HL_COLOR, AYAH_COLOR, INK_COLOR, PAPER_COLOR, INK_WEIGHT, LIT_WEIGHT, AYAH_WEIGHT, LABEL_WEIGHT, PAGE_FRAME)) {
                remove(themed(ctx, key))
            }
            for (old in listOf(HL_COLOR, AYAH_COLOR, INK_WEIGHT, LIT_WEIGHT, AYAH_WEIGHT, BOLD_LIT, BOLD_AYAH, BOLD_INK, PAGE_FRAME)) {
                remove(old)
            }
        }
        restyled()
    }
}

/** Whether this context is drawn dark: the reader's theme on a screen, which the app's own context does not carry. */
val Context.isNight: Boolean
    get() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
