package com.readqurantoday.quran.ui

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.readqurantoday.quran.R

/** The app's own face, for text drawn on a canvas where the theme's fontFamily cannot reach. */
fun uiFont(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.cairo)
