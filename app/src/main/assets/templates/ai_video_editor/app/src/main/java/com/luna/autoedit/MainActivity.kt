package com.luna.autoedit

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {

    private var selectedClips: List<Uri> = emptyList()
    private var selectedMusic: Uri? = null
    private lateinit var tvStatus: TextView

    private val pickClips = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        selectedClips = uris
        tvStatus.text = "Selected ${uris.size} clips"
    }

    private val pickMusic = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        selectedMusic = uri
        tvStatus.text = "Music selected: ${uri != null}"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tvStatus = TextView(this).apply {
            text = "Luna AutoEdit AI\nPick gameplay clips & music to auto-edit."
            textSize = 16f
        }

        val btnClips = Button(this).apply {
            text = "1. Pick Gameplay Clips"
            setOnClickListener { pickClips.launch(arrayOf("video/*")) }
        }
        val btnMusic = Button(this).apply {
            text = "2. Pick Background Music"
            setOnClickListener { pickMusic.launch(arrayOf("audio/*")) }
        }
        val btnExport = Button(this).apply {
            text = "3. Auto-Edit & Export MP4"
            setOnClickListener {
                if (selectedClips.isEmpty()) {
                    tvStatus.text = "Please pick at least 1 video clip first."
                    return@setOnClickListener
                }
                val out = File(cacheDir, "luna_montage_${System.currentTimeMillis()}.mp4")
                tvStatus.text = "Rendering montage..."
                AutoEditEngine(this@MainActivity).exportMontage(
                    clipUris = selectedClips,
                    musicUri = selectedMusic,
                    zoomScale = 1.15f,
                    outputPath = out.absolutePath,
                    onDone = { tvStatus.text = "Done! Saved: ${out.absolutePath}" },
                    onError = { err -> tvStatus.text = "Error: $err" }
                )
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
            addView(tvStatus)
            addView(btnClips)
            addView(btnMusic)
            addView(btnExport)
        }
        setContentView(layout)
    }
}
