package com.readqurantoday.quran.account

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.readqurantoday.quran.R
import com.readqurantoday.quran.index.SurahListActivity
import com.readqurantoday.quran.offMain

/** Where Quran ID's sign-in comes back to: finishes it unseen, then returns to settings, closing the sign-in tab above it. */
class SignInReturn : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val back = intent.data ?: return finish()
        offMain({ SignIn.complete(applicationContext, back) }) { signedIn ->
            if (signedIn) Sync.soon(applicationContext)
            Toast.makeText(applicationContext, if (signedIn) R.string.quran_id_signed_in else R.string.quran_id_failed, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, SurahListActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish()
        }
    }
}
