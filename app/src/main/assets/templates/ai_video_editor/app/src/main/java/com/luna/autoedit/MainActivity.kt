package com.luna.autoedit

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this).apply {
            text = "Luna AutoEdit AI Ready!\nMedia3 + ML Kit loaded."
            textSize = 18f
            setPadding(40, 80, 40, 40)
        }
        setContentView(tv)
    }
}
