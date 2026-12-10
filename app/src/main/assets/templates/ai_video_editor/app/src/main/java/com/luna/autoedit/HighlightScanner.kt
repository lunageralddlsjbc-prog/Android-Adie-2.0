package com.luna.autoedit

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

data class ClipSegment(val uri: Uri, val startMs: Long, val endMs: Long, val label: String)

object HighlightScanner {
    private val keywords = listOf(
        "SAVAGE", "MANIAC", "TRIPLE KILL", "DOUBLE KILL", "MEGA KILL",
        "KILLING SPREE", "GODLIKE", "LEGENDARY", "FIRST BLOOD", "VICTORY"
    )

    fun scanGameplayHighlights(context: Context, videoUri: Uri, onProgress: (String) -> Unit): List<ClipSegment> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, videoUri)
        val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 8000L
        val found = mutableListOf<ClipSegment>()
        var t = 0L
        while (t < dur) {
            onProgress("AI Scanning ${(t * 100 / dur.coerceAtLeast(1L)).coerceAtMost(100)}%...")
            val bmp = retriever.getFrameAtTime(t * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (bmp != null) {
                try {
                    val res = Tasks.await(recognizer.process(InputImage.fromBitmap(bmp, 0)))
                    val hit = keywords.firstOrNull { res.text.uppercase().contains(it) }
                    if (hit != null) {
                        val s = (t - 2200L).coerceIn(0L, dur)
                        val e = (t + 1600L).coerceIn(s + 500L, dur)
                        if (found.isEmpty() || s > found.last().endMs - 400L) {
                            found.add(ClipSegment(videoUri, s, e, hit))
                        }
                    }
                } catch (_: Exception) {
                } finally { bmp.recycle() }
            }
            t += 1800L
        }
        retriever.release()
        if (found.isEmpty()) {
            val mid = dur / 2L
            return listOf(
                ClipSegment(videoUri, 0L, dur.coerceAtMost(3500L), "EARLY PLAY"),
                ClipSegment(videoUri, mid.coerceIn(0L, dur), (mid + 3500L).coerceAtMost(dur), "CLASH")
            )
        }
        return found
    }
}
