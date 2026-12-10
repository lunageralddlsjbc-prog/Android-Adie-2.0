package com.luna.autoedit

import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.google.android.material.button.MaterialButton
import java.io.File

class MainActivity : AppCompatActivity() {

    private var clips: List<Uri> = emptyList()
    private var musicUri: Uri? = null
    private var player: ExoPlayer? = null
    private lateinit var tvStatus: TextView
    private lateinit var playerView: PlayerView
    private lateinit var spStyle: Spinner

    private val pickClips = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        clips = it
        tvStatus.text = "Loaded ${it.size} clip(s). Ready to Auto-Edit."
    }
    private val pickMusic = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
        musicUri = it
        tvStatus.text = if (it != null) "Music loaded (Beat-Sync enabled)." else "No music selected."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        playerView = findViewById(R.id.playerView)
        spStyle = findViewById(R.id.spStyle)

        spStyle.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf("Gaming Montage", "Velocity Beat", "MLBB Tactical Overlay")
        )

        findViewById<MaterialButton>(R.id.btnPickClips).setOnClickListener { pickClips.launch(arrayOf("video/*")) }
        findViewById<MaterialButton>(R.id.btnPickMusic).setOnClickListener { pickMusic.launch(arrayOf("audio/*")) }
        findViewById<MaterialButton>(R.id.btnAutoEdit).setOnClickListener { runAutoEdit() }
    }

    private fun runAutoEdit() {
        if (clips.isEmpty()) { tvStatus.text = "Please pick gameplay video(s) first."; return }
        val style = EditStyle.entries[spStyle.selectedItemPosition]
        val outFile = File(cacheDir, "LunaEdit_${System.currentTimeMillis()}.mp4")
        tvStatus.text = "Analyzing gameplay & beats..."

        Thread {
            val segments = mutableListOf<ClipSegment>()
            clips.forEach { uri ->
                segments.addAll(HighlightScanner.scanGameplayHighlights(this, uri) { msg ->
                    runOnUiThread { tvStatus.text = msg }
                })
            }
            val beats = musicUri?.let { BeatDetector.detectBeatDropsMs(this, it, segments.size + 1) }
            val synced = if (beats != null && beats.size >= 2) {
                segments.mapIndexed { i, seg ->
                    val len = (beats.getOrElse(i + 1) { beats.last() + 2000L } - beats[i]).coerceIn(1200L, 4200L)
                    seg.copy(endMs = (seg.startMs + len).coerceAtLeast(seg.startMs + 800L))
                }
            } else segments

            runOnUiThread {
                tvStatus.text = "Rendering ${synced.size} highlight(s)..."
                AutoEditEngine(this).exportMontage(
                    segments = synced, musicUri = musicUri, style = style, outputPath = outFile.absolutePath,
                    onDone = { saved ->
                        tvStatus.text = "Exported to Gallery: $saved"
                        player?.release()
                        player = ExoPlayer.Builder(this).build().also { exo ->
                            playerView.player = exo
                            exo.setMediaItem(MediaItem.fromUri(Uri.fromFile(outFile)))
                            exo.prepare(); exo.play()
                        }
                    },
                    onError = { err -> tvStatus.text = "Export error: $err" }
                )
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
    }
}
