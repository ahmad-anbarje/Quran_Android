package com.readqurantoday.quran.page

/** Where the running head's two labels stand in the status band: their centres across the page. */
internal data class HeadPlaces(val surah: Float, val juz: Float)

/** The surah in the left corner and the juz in the right, within [from] and [to], each slid past the [camera] if it would cover it. */
internal fun headPlaces(from: Float, to: Float, surahHalf: Float, juzHalf: Float,
                        camera: ClosedFloatingPointRange<Float>?, gap: Float): HeadPlaces {
    fun hits(centre: Float, half: Float) =
        camera != null && half > 0f && centre + half + gap > camera.start && centre - half - gap < camera.endInclusive

    var surah = from + surahHalf
    if (hits(surah, surahHalf)) surah = camera!!.endInclusive + gap + surahHalf
    var juz = to - juzHalf
    if (hits(juz, juzHalf)) juz = camera!!.start - gap - juzHalf
    return HeadPlaces(surah, juz)
}
