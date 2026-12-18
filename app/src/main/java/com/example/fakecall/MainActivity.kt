package com.example.fakecall

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** Geri sayım halkası. */
private class RingView(context: Context) : View(context) {
    var progress = 1f
        set(value) {
            field = value
            invalidate()
        }
    private val stroke = 8f * resources.displayMetrics.density
    private val box = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        box.set(stroke, stroke, width - stroke, height - stroke)
        paint.color = Color.parseColor("#26FFFFFF")
        canvas.drawOval(box, paint)
        paint.color = Color.parseColor("#1FC274")
        canvas.drawArc(box, -90f, 360f * progress, false, paint)
    }
}

class MainActivity : Activity() {

    private val matchP = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapC = ViewGroup.LayoutParams.WRAP_CONTENT
    private val presets = listOf(5L, 10L, 30L, 60L)

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("sahte_arama", Context.MODE_PRIVATE) }

    private lateinit var nameInput: EditText
    private lateinit var numberInput: EditText
    private lateinit var avatar: TextView
    private lateinit var previewName: TextView
    private lateinit var previewNumber: TextView
    private lateinit var delayRow: LinearLayout
    private lateinit var overlay: FrameLayout
    private lateinit var overlayTitle: TextView
    private lateinit var countText: TextView
    private lateinit var ring: RingView

    private var delaySec = 5L
    private var endAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            val left = endAt - SystemClock.elapsedRealtime()
            if (left <= 0) {
                stopCountdown()
                launchCall()
                return
            }
            ring.progress = left.toFloat() / (delaySec * 1000f)
            countText.text = clock((left + 999) / 1000)
            handler.postDelayed(this, 33)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#0D0B16")
        window.navigationBarColor = Color.parseColor("#1A1D2B")
        delaySec = prefs.getLong("delay", 5L)

        val stage = FrameLayout(this)
        stage.addView(
            GradientBg(
                this,
                intArrayOf(
                    Color.parseColor("#0D0B16"),
                    Color.parseColor("#171327"),
                    Color.parseColor("#1A1D2B")
                ),
                listOf(
                    Blob(0.1f, 0.12f, 0.30f, Color.parseColor("#553A4580")),
                    Blob(0.95f, 0.45f, 0.32f, Color.parseColor("#44723C40"))
                )
            ),
            FrameLayout.LayoutParams(matchP, matchP)
        )

        val content = column().apply { setPadding(dp(20), dp(24), dp(20), dp(16)) }
        content.addView(label("Sahte Arama", 30f, bold = true))
        content.addView(label("Kim, ne zaman arasın?", 16f, "#B3FFFFFF"), margins(top = 4))
        content.addView(previewCard(), margins(top = 24))

        content.addView(section("Arayan"), margins(top = 28))
        nameInput = input("İsim", prefs.getString("name", "Anne") ?: "Anne").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        content.addView(nameInput, margins(top = 10))
        content.addView(quickNames(), margins(top = 10))
        numberInput = input(
            "Numara",
            prefs.getString("number", "+90 532 123 45 67") ?: ""
        ).apply { inputType = InputType.TYPE_CLASS_PHONE }
        content.addView(numberInput, margins(top = 10))

        content.addView(section("Ne zaman?"), margins(top = 28))
        delayRow = LinearLayout(this)
        content.addView(delayRow, margins(top = 10))
        content.addView(
            label("Arama gelene kadar uygulamadan çıkma.", 14f, "#99FFFFFF"),
            margins(top = 14)
        )

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content, FrameLayout.LayoutParams(matchP, wrapC))
        }
        val start = label("Aramayı başlat", 18f, bold = true).apply {
            gravity = Gravity.CENTER
            background = pill("#0F8A4D", 18)
            isClickable = true
            setOnClickListener { startCountdown() }
        }
        val page = column()
        page.addView(scroll, LinearLayout.LayoutParams(matchP, 0, 1f))
        page.addView(start, LinearLayout.LayoutParams(matchP, dp(58)).apply {
            setMargins(dp(20), dp(8), dp(20), dp(20))
        })
        stage.addView(page, FrameLayout.LayoutParams(matchP, matchP))

        overlay = buildOverlay()
        stage.addView(overlay, FrameLayout.LayoutParams(matchP, matchP))
        setContentView(stage)

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = refreshPreview()
        }
        nameInput.addTextChangedListener(watcher)
        numberInput.addTextChangedListener(watcher)
        refreshPreview()
        refreshDelays()
    }

    // ---------- parçalar ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun margins(top: Int = 0) =
        LinearLayout.LayoutParams(matchP, wrapC).apply { topMargin = dp(top) }

    private fun label(s: String, sp: Float, color: String = "#FFFFFF", bold: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = sp
            setTextColor(Color.parseColor(color))
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun section(s: String) = label(s, 16f, bold = true)

    private fun shape(color: String, radius: Int, border: String? = null) =
        GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
            if (border != null) setStroke(dp(1), Color.parseColor(border))
        }

    private fun pill(color: String, radius: Int, border: String? = null) = RippleDrawable(
        ColorStateList.valueOf(Color.parseColor("#40FFFFFF")),
        shape(color, radius, border),
        null
    )

    private fun input(hintText: String, value: String) = EditText(this).apply {
        hint = hintText
        setText(value)
        textSize = 17f
        setSingleLine(true)
        setTextColor(Color.WHITE)
        setHintTextColor(Color.parseColor("#99FFFFFF"))
        background = shape("#1FFFFFFF", 16, "#33FFFFFF")
        setPadding(dp(16), dp(15), dp(16), dp(15))
    }

    private fun previewCard(): View {
        val card = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = shape("#1FFFFFFF", 24)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        avatar = label("", 26f, bold = true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#5B4B9A"))
            }
        }
        card.addView(avatar, LinearLayout.LayoutParams(dp(64), dp(64)))
        val texts = column()
        previewName = label("", 22f, bold = true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        previewNumber = label("", 15f, "#B3FFFFFF").apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        texts.addView(previewName)
        texts.addView(previewNumber, margins(top = 3))
        card.addView(texts, LinearLayout.LayoutParams(0, wrapC, 1f).apply { marginStart = dp(16) })
        return card
    }

    private fun chip(s: String, selected: Boolean, onClick: () -> Unit) =
        label(s, 15f, if (selected) "#14121F" else "#FFFFFF", bold = selected).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            minHeight = dp(48)
            background = if (selected) pill("#FFFFFF", 24) else pill("#1FFFFFFF", 24)
            setOnClickListener { onClick() }
        }

    private fun quickNames(): View {
        val row = LinearLayout(this)
        listOf("Anne", "Baba", "Patron", "Ev", "Arkadaşım").forEach { who ->
            val c = chip(who, false) {
                nameInput.setText(who)
                nameInput.setSelection(who.length)
            }
            c.setPadding(dp(18), 0, dp(18), 0)
            row.addView(c, LinearLayout.LayoutParams(wrapC, dp(48)).apply { marginEnd = dp(8) })
        }
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
    }

    private fun refreshDelays() {
        delayRow.removeAllViews()
        val custom = delaySec !in presets
        presets.forEach { s ->
            addDelayChip(chip(clockLabel(s), s == delaySec) {
                delaySec = s
                refreshDelays()
            }, false)
        }
        addDelayChip(chip(if (custom) clockLabel(delaySec) else "Özel", custom) { askDelay() }, true)
    }

    private fun addDelayChip(v: View, last: Boolean) {
        delayRow.addView(v, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
            if (!last) marginEnd = dp(6)
        })
    }

    private fun askDelay() {
        val field = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Saniye"
            setText(delaySec.toString())
            selectAll()
        }
        val box = FrameLayout(this).apply {
            setPadding(dp(22), dp(8), dp(22), 0)
            addView(field)
        }
        AlertDialog.Builder(this)
            .setTitle("Kaç saniye sonra arasın?")
            .setView(box)
            .setNegativeButton("Vazgeç", null)
            .setPositiveButton("Tamam") { _, _ ->
                field.text.toString().toLongOrNull()?.let {
                    delaySec = it.coerceIn(1L, 3600L)
                    refreshDelays()
                }
            }
            .show()
    }

    private fun clockLabel(s: Long) = when {
        s < 60 -> "$s sn"
        s % 60 == 0L -> "${s / 60} dk"
        else -> clock(s)
    }

    private fun clock(s: Long) =
        if (s < 60) "$s" else String.format(Locale.US, "%d:%02d", s / 60, s % 60)

    private fun callerName() = nameInput.text.toString().trim().ifBlank { "Bilinmeyen" }

    private fun refreshPreview() {
        val n = callerName()
        previewName.text = n
        previewNumber.text = numberInput.text.toString().ifBlank { "Numara yok" }
        avatar.text = n.substring(0, n.offsetByCodePoints(0, 1)).uppercase(Locale("tr", "TR"))
    }

    // ---------- geri sayım ----------

    private fun buildOverlay(): FrameLayout {
        val col = column().apply { gravity = Gravity.CENTER_HORIZONTAL }
        overlayTitle = label("", 22f, bold = true).apply { gravity = Gravity.CENTER }
        col.addView(overlayTitle, margins())

        val dial = FrameLayout(this)
        ring = RingView(this)
        countText = label("", 60f, bold = true).apply { gravity = Gravity.CENTER }
        dial.addView(ring, FrameLayout.LayoutParams(matchP, matchP))
        dial.addView(countText, FrameLayout.LayoutParams(matchP, matchP))
        col.addView(dial, LinearLayout.LayoutParams(dp(220), dp(220)).apply { topMargin = dp(32) })

        col.addView(
            label("Ekran açık kalacak, uygulamadan çıkma.", 15f, "#B3FFFFFF").apply {
                gravity = Gravity.CENTER
            },
            margins(top = 32)
        )
        val cancel = label("İptal et", 17f, bold = true).apply {
            gravity = Gravity.CENTER
            background = pill("#33FFFFFF", 27)
            setOnClickListener { stopCountdown() }
        }
        col.addView(cancel, LinearLayout.LayoutParams(dp(180), dp(54)).apply { topMargin = dp(32) })

        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#F20D0B16"))
            isClickable = true
            visibility = View.GONE
            addView(col, FrameLayout.LayoutParams(matchP, wrapC, Gravity.CENTER).apply {
                marginStart = dp(24)
                marginEnd = dp(24)
            })
        }
    }

    private fun startCountdown() {
        if (endAt != 0L) return
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(nameInput.windowToken, 0)
        prefs.edit()
            .putString("name", nameInput.text.toString())
            .putString("number", numberInput.text.toString())
            .putLong("delay", delaySec)
            .apply()

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        overlayTitle.text = "Arayacak kişi: ${callerName()}"
        overlay.animate().cancel()
        overlay.alpha = 0f
        overlay.visibility = View.VISIBLE
        overlay.animate().alpha(1f).setDuration(200).start()
        endAt = SystemClock.elapsedRealtime() + delaySec * 1000
        handler.post(tick)
    }

    private fun stopCountdown() {
        handler.removeCallbacks(tick)
        endAt = 0L
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        overlay.animate().cancel()
        overlay.visibility = View.GONE
    }

    private fun launchCall() {
        startActivity(Intent(this, FakeCallActivity::class.java).apply {
            putExtra("name", callerName())
            putExtra("number", numberInput.text.toString())
        })
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (endAt != 0L) {
            stopCountdown()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
