package com.example.fakecall

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

internal class Blob(val x: Float, val y: Float, val r: Float, val color: Int)

/** Ekran görüntülerindeki bulanık, renkli arka plan. */
internal class GradientBg(
    context: Context,
    private val base: IntArray,
    private val blobs: List<Blob>
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, 0f, h, base, null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        for (b in blobs) {
            paint.shader = RadialGradient(
                b.x * w, b.y * h, b.r * h,
                b.color, b.color and 0x00FFFFFF, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
        }
    }
}

class FakeCallActivity : Activity() {

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout

    private var name = ""
    private var number = ""
    private var answeredAt = 0L
    private var timerView: TextView? = null
    private var unit = 1f
    private var pulse: ValueAnimator? = null

    private val tick = object : Runnable {
        override fun run() {
            timerView?.text = elapsedText()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        name = intent.getStringExtra("name") ?: "Bilinmeyen"
        number = intent.getStringExtra("number") ?: ""
        unit = resources.displayMetrics.widthPixels / 1080f

        root = FrameLayout(this)
        setContentView(root)

        showIncoming()
        startRinging()
    }

    // ---------- yardımcılar (ölçüler 1080 px genişlikli ekran görüntüsüne göre) ----------

    private fun u(px: Int) = (px * unit).toInt()
    private fun c(hex: String) = Color.parseColor(hex)

    private fun text(s: String, px: Float, bold: Boolean = false, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_PX, px * unit)
            setTextColor(color)
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            gravity = Gravity.CENTER
        }

    private fun icon(res: Int, sizePx: Int) = ImageView(this).apply {
        setImageResource(res)
        setColorFilter(Color.WHITE)
        layoutParams = FrameLayout.LayoutParams(u(sizePx), u(sizePx), Gravity.CENTER)
    }

    private fun circleBtn(res: Int, bg: Int, iconPx: Int, onClick: () -> Unit) =
        FrameLayout(this).apply {
            background = rippled(GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bg)
            })
            addView(icon(res, iconPx))
            setOnClickListener { onClick() }
        }

    private fun rippled(content: GradientDrawable) =
        RippleDrawable(ColorStateList.valueOf(c("#55FFFFFF")), content, null)

    private fun fadeIn(v: View) {
        v.alpha = 0f
        v.animate().alpha(1f).setDuration(250).start()
    }

    /** Yanıtla düğmesinin arkasında genişleyen halka. */
    private fun startPulse(halo: View) {
        pulse = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1400
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val t = it.animatedValue as Float
                halo.scaleX = 1f + 0.6f * t
                halo.scaleY = 1f + 0.6f * t
                halo.alpha = 0.5f * (1f - t)
            }
            start()
        }
    }

    private fun stopPulse() {
        pulse?.cancel()
        pulse = null
    }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }

    private fun lpTop(top: Int) = LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = u(top) }

    private fun hdBadge() = text("HD", 30f, true).apply {
        setPadding(u(8), 0, u(8), 0)
        background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke(u(4), Color.WHITE)
            cornerRadius = 10f * unit
        }
    }

    private fun statusRow(inner: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(hdBadge())
        addView(inner, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = u(16) })
    }

    private fun subtitle(): String =
        if (number.startsWith("+90") || number.startsWith("0") || number.startsWith("5"))
            "Türkiye" else number

    private fun elapsedText(): String {
        val s = (SystemClock.elapsedRealtime() - answeredAt) / 1000
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
    }

    // ---------- 1) Gelen arama ----------

    private fun showIncoming() {
        root.removeAllViews()
        root.addView(
            GradientBg(
                this,
                intArrayOf(c("#0A0A10"), c("#1B1030"), c("#6B7189"), c("#8A8FA0")),
                listOf(
                    Blob(0.22f, 0.50f, 0.35f, c("#B03A4580")),
                    Blob(0.95f, 0.35f, 0.40f, c("#A0723C40")),
                    Blob(0.90f, 0.68f, 0.30f, c("#908B6246"))
                )
            ),
            FrameLayout.LayoutParams(MATCH, MATCH)
        )

        val top = column()
        top.addView(statusRow(text("Gelen arama", 46f, true)))
        top.addView(text(name, 100f, true).apply { setPadding(u(40), 0, u(40), 0) }, lpTop(70))
        top.addView(text("Telefon  $number", 46f, true), lpTop(10))
        root.addView(top, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP).apply { topMargin = u(48) })

        val halo = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c("#12A85F"))
            }
        }
        root.addView(
            halo,
            FrameLayout.LayoutParams(u(200), u(200), Gravity.BOTTOM or Gravity.START).apply {
                leftMargin = u(136); bottomMargin = u(238)
            }
        )
        startPulse(halo)

        val accept = circleBtn(R.drawable.ic_call, c("#12A85F"), 100) { answerCall() }
            .apply { contentDescription = "Yanıtla" }
        root.addView(
            accept,
            FrameLayout.LayoutParams(u(200), u(200), Gravity.BOTTOM or Gravity.START).apply {
                leftMargin = u(136); bottomMargin = u(238)
            }
        )
        val decline = circleBtn(R.drawable.ic_call_end, c("#D93A35"), 100) { declineCall() }
            .apply { contentDescription = "Reddet" }
        root.addView(
            decline,
            FrameLayout.LayoutParams(u(200), u(200), Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = u(134); bottomMargin = u(238)
            }
        )

        val msg = column()
        msg.addView(View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.WHITE); cornerRadius = 10f * unit
            }
        }, LinearLayout.LayoutParams(u(266), u(8)))
        msg.addView(text("Mesaj gönder", 46f, true), lpTop(20))
        root.addView(msg, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply {
            bottomMargin = u(36)
        })
    }

    // ---------- 2) Görüşme ----------

    private fun gridCell(
        res: Int,
        label: String,
        toggle: Boolean,
        onClick: (() -> Unit)? = null
    ): LinearLayout {
        val cell = LinearLayout(this)
        cell.orientation = LinearLayout.VERTICAL
        cell.gravity = Gravity.CENTER_HORIZONTAL

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 75f * unit
            setColor(c("#4DFFFFFF"))
        }
        val ic = icon(res, 84)
        val btn = FrameLayout(this)
        btn.background = rippled(bg)
        btn.contentDescription = label
        if (onClick != null) btn.setOnClickListener { onClick() }
        btn.addView(ic)
        if (toggle) {
            var on = false
            btn.setOnClickListener {
                on = !on
                bg.setColor(if (on) Color.WHITE else c("#4DFFFFFF"))
                ic.setColorFilter(if (on) Color.BLACK else Color.WHITE)
            }
        }
        cell.addView(btn, LinearLayout.LayoutParams(u(182), u(182)))
        cell.addView(text(label, 44f, true), lpTop(12))
        return cell
    }

    private fun gridRow(a: View, b: View, d: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(a, LinearLayout.LayoutParams(0, WRAP, 1f))
        addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
        addView(d, LinearLayout.LayoutParams(0, WRAP, 1f))
    }

    private fun keypad(onHide: () -> Unit): LinearLayout {
        val pad = column()
        val typed = text("", 64f, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.START
        }
        pad.addView(typed, LinearLayout.LayoutParams(MATCH, u(100)))
        listOf("123", "456", "789", "*0#").forEach { keys ->
            val row = LinearLayout(this)
            keys.forEach { key ->
                val b = text(key.toString(), 68f, true).apply {
                    background = rippled(GradientDrawable().apply {
                        cornerRadius = 65f * unit
                        setColor(c("#33FFFFFF"))
                    })
                    setOnClickListener { typed.append(key.toString()) }
                }
                row.addView(b, LinearLayout.LayoutParams(0, u(130), 1f).apply {
                    setMargins(u(14), u(10), u(14), u(10))
                })
            }
            pad.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        pad.addView(
            text("Tuş takımını gizle", 44f, true).apply {
                setPadding(u(50), u(34), u(50), u(34))
                setOnClickListener { onHide() }
            },
            LinearLayout.LayoutParams(WRAP, WRAP)
        )
        return pad
    }

    private fun showInCall() {
        root.removeAllViews()
        root.addView(
            GradientBg(
                this,
                intArrayOf(c("#14090F"), c("#2E1020"), c("#5A5D75"), c("#6F7584")),
                listOf(
                    Blob(0.20f, 0.45f, 0.35f, c("#A0504C7A")),
                    Blob(0.90f, 0.40f, 0.40f, c("#A0805040")),
                    Blob(0.95f, 0.70f, 0.30f, c("#80907A60"))
                )
            ),
            FrameLayout.LayoutParams(MATCH, MATCH)
        )

        timerView = text(elapsedText(), 54f, true)
        val top = column()
        top.addView(statusRow(timerView!!))
        top.addView(text(name, 100f, true).apply { setPadding(u(40), 0, u(40), 0) }, lpTop(70))
        top.addView(text(subtitle(), 46f, false), lpTop(10))
        root.addView(top, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP).apply { topMargin = u(48) })

        val bottom = column()
        val grid = column()
        var hide: () -> Unit = {}
        val pad = keypad { hide() }
        val swap = { open: Boolean ->
            grid.visibility = if (open) View.GONE else View.VISIBLE
            pad.visibility = if (open) View.VISIBLE else View.GONE
            fadeIn(if (open) pad else grid)
        }
        hide = { swap(false) }
        grid.addView(
            gridRow(
                gridCell(R.drawable.ic_add, "Arama ekle", false),
                gridCell(R.drawable.ic_mic_off, "Sessiz", true),
                gridCell(R.drawable.ic_bluetooth, "Bluetooth", true)
            ),
            LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = u(50) }
        )
        grid.addView(
            gridRow(
                gridCell(R.drawable.ic_volume, "Hoparlör", true),
                gridCell(R.drawable.ic_dialpad, "Tuş takımı", false) { swap(true) },
                gridCell(R.drawable.ic_more, "Daha fazla", false)
            ),
            LinearLayout.LayoutParams(MATCH, WRAP)
        )
        bottom.addView(grid, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            marginStart = u(110); marginEnd = u(110)
        })
        pad.visibility = View.GONE
        bottom.addView(pad, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            marginStart = u(110); marginEnd = u(110)
        })
        bottom.addView(
            circleBtn(R.drawable.ic_call_end, c("#D93A35"), 100) { endCall() }
                .apply { contentDescription = "Aramayı bitir" },
            LinearLayout.LayoutParams(u(190), u(190)).apply { topMargin = u(80) }
        )
        root.addView(bottom, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply {
            bottomMargin = u(228)
        })

        fadeIn(root)
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 500)
    }

    // ---------- 3) Arama sonlandırıldı ----------

    private fun showEnded(duration: String) {
        handler.removeCallbacks(tick)
        timerView = null
        root.removeAllViews()
        root.setBackgroundColor(Color.BLACK)

        val red = c("#F28B82")
        val top = column()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_call_end)
            setColorFilter(red)
        }, LinearLayout.LayoutParams(u(56), u(56)))
        row.addView(
            text("$duration Arama sonlandırıldı", 46f, false, red),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = u(12) }
        )
        top.addView(row)
        top.addView(text(name, 84f, false).apply { setPadding(u(40), 0, u(40), 0) }, lpTop(150))
        root.addView(top, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP).apply { topMargin = u(125) })

        val bottom = column()
        bottom.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_person)
            setColorFilter(Color.WHITE)
        }, LinearLayout.LayoutParams(u(100), u(100)))
        bottom.addView(text("Kişiyi\ngörüntüle", 40f, false), lpTop(10))

        val btns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        fun add(res: Int, color: String) {
            btns.addView(
                circleBtn(res, c(color), 78) { finish() },
                LinearLayout.LayoutParams(u(157), u(157)).apply {
                    marginStart = u(53); marginEnd = u(53)
                }
            )
        }
        add(R.drawable.ic_call, "#12A85F")
        add(R.drawable.ic_message, "#2E9BF5")
        add(R.drawable.ic_video, "#12A85F")
        bottom.addView(btns, lpTop(110))

        root.addView(bottom, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply {
            bottomMargin = u(560)
        })

        fadeIn(root)
        handler.postDelayed({ finish() }, 3000)
    }

    // ---------- aksiyonlar ----------

    private fun answerCall() {
        stopRinging()
        answeredAt = SystemClock.elapsedRealtime()
        showInCall()
    }

    private fun declineCall() {
        stopRinging()
        finish()
    }

    private fun endCall() {
        val d = elapsedText()
        showEnded(d)
    }

    // ---------- zil sesi + titreşim ----------

    private fun startRinging() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
            if (Build.VERSION.SDK_INT >= 28) isLooping = true
            play()
        }
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 800, 800)
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    private fun stopRinging() {
        stopPulse()
        ringtone?.stop()
        vibrator?.cancel()
    }

    override fun onDestroy() {
        stopRinging()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
