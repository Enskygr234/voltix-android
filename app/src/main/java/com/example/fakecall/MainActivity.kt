package com.example.fakecall

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        val title = TextView(this).apply {
            text = "Sahte Arama"
            textSize = 26f
        }
        val name = EditText(this).apply {
            hint = "Arayan kişi"
            setText("Anne")
        }
        val number = EditText(this).apply {
            hint = "Numara"
            setText("+90 532 123 45 67")
            inputType = InputType.TYPE_CLASS_PHONE
        }
        val delay = EditText(this).apply {
            hint = "Kaç saniye sonra çalsın?"
            setText("5")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val info = TextView(this).apply {
            text = "Not: Arama gelene kadar uygulamayı açık ve ekranı aktif tut."
            textSize = 13f
            setPadding(0, pad / 2, 0, pad / 2)
        }
        val start = Button(this).apply {
            text = "Aramayı başlat"
            setOnClickListener {
                val sec = delay.text.toString().toLongOrNull() ?: 5L
                val n = name.text.toString().ifBlank { "Bilinmeyen" }
                val num = number.text.toString()
                Toast.makeText(context, "$sec sn sonra arama gelecek", Toast.LENGTH_SHORT).show()
                Handler(Looper.getMainLooper()).postDelayed({
                    startActivity(Intent(this@MainActivity, FakeCallActivity::class.java).apply {
                        putExtra("name", n)
                        putExtra("number", num)
                    })
                }, sec * 1000)
            }
        }
        listOf(title, name, number, delay, info, start).forEach { root.addView(it) }
        setContentView(root)
    }
}
