package com.readqurantoday.quran.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.readqurantoday.quran.settings.Settings

// Screens open in the app's language and look at once; on a first run the system takes it up only after the first screen shows
abstract class LanguageActivity : AppCompatActivity() {

    // The look this screen was made in; one chosen since, on another screen, remakes it
    private var madeIn = Settings.LOOK_CLASSIC

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(Settings.inLanguage(base))
        // After AppCompat's own wrapping, which keeps the night bit but would drop the look's UI mode
        Settings.lookOverride(baseContext, baseContext.resources.configuration.uiMode)?.let(::applyOverrideConfiguration)
    }

    override fun onResume() {
        super.onResume()
        if (Settings.look(this) != madeIn) recreate()
    }

    // Every screen draws under the system bars on every Android version, as Android 15 does by default
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        madeIn = Settings.look(this)
    }
}
