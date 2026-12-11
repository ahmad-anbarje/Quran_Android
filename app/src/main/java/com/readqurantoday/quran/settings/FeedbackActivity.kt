package com.readqurantoday.quran.settings

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.BundleCompat
import com.readqurantoday.quran.R
import com.readqurantoday.quran.audio.Recite
import com.readqurantoday.quran.offMain
import com.readqurantoday.quran.ui.CardsActivity
import com.readqurantoday.quran.ui.Choice
import com.readqurantoday.quran.ui.card
import com.readqurantoday.quran.ui.notice
import com.readqurantoday.quran.ui.sheet

private const val SHOTS = "shots"

/** Report an issue or suggest something; sent to our own server, with email as the fallback. */
class FeedbackActivity : CardsActivity(R.string.set_report) {

    private lateinit var into: LinearLayout
    private var kind = Feedback.BUG
    private var severity: String? = null
    private var sending = false

    private lateinit var message: EditText
    private lateinit var email: EditText
    private lateinit var severityCard: View
    private val kindRows = HashMap<String, View>()
    private val severityRows = HashMap<String?, View>()
    private lateinit var send: TextView

    // Picked by the reader, shrunk only when the report goes
    private val shots = ArrayList<Uri>()
    private lateinit var shotsRow: LinearLayout
    private lateinit var addShots: TextView
    private val pickShots = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Feedback.MOST_SHOTS)) { picked ->
        shots.addAll(picked.filter { it !in shots }.take(Feedback.MOST_SHOTS - shots.size))
        sayShots()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The reciter list is read to name the chosen reciter in the report
        Recite.load(this)

        into = cards
        build()
        savedInstanceState?.let { BundleCompat.getParcelableArrayList(it, SHOTS, Uri::class.java) }?.let { shots.addAll(it) }
        sayShots()
        sayBars()
    }

    private fun build() {
        val blow = layoutInflater

        blow.card(into, R.string.fb_kind, Feedback.KINDS.map { (key, label) ->
            choice(label) { kind = key; say() }.also { kindRows[key] = it }
        })

        blow.card(into, R.string.fb_severity, Feedback.SEVERITIES.map { (key, label) ->
            choice(label) { severity = key; say() }.also { severityRows[key] = it }
        })
        severityCard = into.getChildAt(into.childCount - 1)

        message = input(R.string.fb_message_hint, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES).apply {
            minLines = 5
        }
        blow.card(into, R.string.fb_message, listOf(message))

        val row = blow.inflate(R.layout.row_feedback_shots, into, false)
        shotsRow = row.findViewById(R.id.fb_shots)
        addShots = action(R.string.fb_shots_add) {
            pickShots.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        blow.card(into, R.string.fb_shots, listOf(row, addShots, note(R.string.fb_shots_note)))

        email = input(R.string.fb_email_hint, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS).apply {
            // The one field the phone may fill: the reader's own address
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
                setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS)
            }
        }
        blow.card(into, R.string.fb_email, listOf(email, note(R.string.fb_details_note)))

        send = action(R.string.fb_send) { submit() }
        blow.card(into, 0, listOf(send, action(R.string.fb_by_email) { byEmail() }))

        say()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelableArrayList(SHOTS, shots)
    }

    // A thumbnail each, removed with a tap; the button goes once the report holds all it can
    private fun sayShots() {
        shotsRow.removeAllViews()
        val side = resources.getDimensionPixelSize(R.dimen.feedback_shot)
        val gap = resources.getDimensionPixelSize(R.dimen.feedback_shot_gap)
        shots.forEachIndexed { i, uri ->
            val thumb = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(side, side).apply { marginEnd = gap }
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundResource(R.drawable.chip_outline)
                clipToOutline = true
                contentDescription = getString(R.string.fb_shot_remove, i + 1)
                setOnClickListener { shots.remove(uri); sayShots() }
            }
            shotsRow.addView(thumb)
            offMain({ runCatching { picture(this, uri, side * 2) }.getOrNull() }) { it?.let(thumb::setImageBitmap) }
        }
        (shotsRow.parent as View).visibility = if (shots.isEmpty()) View.GONE else View.VISIBLE
        addShots.visibility = if (shots.size < Feedback.MOST_SHOTS) View.VISIBLE else View.GONE
    }

    // Tick on the chosen rows; severity only matters for a problem
    private fun say() {
        for ((key, row) in kindRows) row.findViewById<TextView>(R.id.set_value).text = if (key == kind) "✓" else ""
        for ((key, row) in severityRows) row.findViewById<TextView>(R.id.set_value).text = if (key == severity) "✓" else ""
        severityCard.visibility = if (kind == Feedback.BUG) View.VISIBLE else View.GONE
        send.alpha = if (sending) 0.5f else 1f
        send.isEnabled = !sending
    }

    private fun submit() {
        val text = message.text.toString().trim()
        if (text.length < Feedback.MIN_MESSAGE) {
            notice(getString(R.string.fb_too_short))
            return
        }
        val address = email.text.toString().trim()
        if (address.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            notice(getString(R.string.fb_bad_email))
            return
        }
        sending = true
        say()
        val picked = shots.toList()
        offMain({
            // A picture that cannot be read is left out rather than holding the report back
            val images = picked.mapNotNull { shrinkShot(this, it) }
            Feedback.send(this, Feedback.Report(kind, if (kind == Feedback.BUG) severity else null, text, address.ifEmpty { null }, images))
        }) { result ->
            sending = false
            say()
            when (result) {
                Feedback.Result.SENT -> {
                    notice(getString(R.string.fb_thanks))
                    message.setText("")
                    shots.clear()
                    sayShots()
                }
                Feedback.Result.TOO_MANY -> notice(getString(R.string.fb_too_many))
                Feedback.Result.FAILED -> sheet(
                    getString(R.string.fb_failed),
                    listOf(Choice(getString(R.string.fb_by_email)))
                ) { byEmail() }
            }
        }
    }

    private fun byEmail() = reportIssue(message.text.toString().trim())

    private fun choice(label: Int, pick: () -> Unit): View =
        layoutInflater.inflate(R.layout.row_setting, into, false).also {
            it.findViewById<TextView>(R.id.set_label).setText(label)
            it.setOnClickListener { pick() }
        }

    private fun input(hint: Int, type: Int): EditText =
        (layoutInflater.inflate(R.layout.row_setting_input, into, false) as EditText).also {
            it.setHint(hint)
            it.inputType = type
        }

    private fun note(text: Int): View =
        (layoutInflater.inflate(R.layout.row_setting_note, into, false) as TextView).also { it.setText(text) }

    private fun action(label: Int, act: () -> Unit): TextView =
        (layoutInflater.inflate(R.layout.row_setting_action, into, false) as TextView).also {
            it.setText(label)
            it.setOnClickListener { act() }
        }
}
