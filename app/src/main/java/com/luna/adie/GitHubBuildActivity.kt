package com.luna.adie

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

class GitHubBuildActivity : AppCompatActivity() {

    private lateinit var etRepo: EditText
    private lateinit var etToken: EditText
    private lateinit var tvStatus: TextView
    private val client = OkHttpClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_github_build)

        val prefs = getSharedPreferences("adie_prefs", MODE_PRIVATE)
        etRepo = findViewById(R.id.etRepo)
        etToken = findViewById(R.id.etToken)
        tvStatus = findViewById(R.id.tvBuildStatus)

        etRepo.setText(prefs.getString("repo", "lunageralddlsjbc-prog/Android-Adie-2.0"))
        etToken.setText(prefs.getString("token", ""))

        findViewById<Button>(R.id.btnCheckStatus).setOnClickListener {
            savePrefs()
            checkLatestRun()
        }

        findViewById<Button>(R.id.btnDownloadInstall).setOnClickListener {
            savePrefs()
            downloadAndInstallLatestApk()
        }
    }

    private fun savePrefs() {
        getSharedPreferences("adie_prefs", MODE_PRIVATE).edit()
            .putString("repo", etRepo.text.toString().trim())
            .putString("token", etToken.text.toString().trim())
            .apply()
    }

    private fun checkLatestRun() {
        val repo = etRepo.text.toString().trim()
        val token = etToken.text.toString().trim()
        tvStatus.text = "Checking GitHub Actions for $repo..."

        Thread {
            try {
                val json = JSONObject(httpGet("https://api.github.com/repos/$repo/actions/runs?per_page=1", token))
                val runs = json.getJSONArray("workflow_runs")
                if (runs.length() == 0) {
                    runOnUiThread { tvStatus.text = "No workflow runs found yet." }
                    return@Thread
                }
                val run = runs.getJSONObject(0)
                val info = "Run #${run.getLong("id")}\nStatus: ${run.getString("status")}\nResult: ${run.optString("conclusion", "running")}\nCreated: ${run.getString("created_at")}"
                runOnUiThread { tvStatus.text = info }
            } catch (e: Exception) {
                runOnUiThread { tvStatus.text = "Error: ${e.message}" }
            }
        }.start()
    }

    private fun downloadAndInstallLatestApk() {
        val repo = etRepo.text.toString().trim()
        val token = etToken.text.toString().trim()
        if (token.isEmpty()) {
            tvStatus.text = "Please paste a GitHub Token to download artifacts."
            return
        }
        tvStatus.text = "Fetching latest APK artifact..."

        Thread {
            try {
                val runsJson = JSONObject(httpGet("https://api.github.com/repos/$repo/actions/runs?per_page=1", token))
                val runId = runsJson.getJSONArray("workflow_runs").getJSONObject(0).getLong("id")
                val artJson = JSONObject(httpGet("https://api.github.com/repos/$repo/actions/runs/$runId/artifacts", token))
                val artifacts = artJson.getJSONArray("artifacts")
                if (artifacts.length() == 0) {
                    runOnUiThread { tvStatus.text = "No APK artifacts found in run #$runId yet." }
                    return@Thread
                }
                val downloadUrl = artifacts.getJSONObject(0).getString("archive_download_url")
                runOnUiThread { tvStatus.text = "Downloading APK..." }

                val req = Request.Builder().url(downloadUrl)
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer $token")
                    .build()

                val outApk = File(cacheDir, "cloud_build.apk")
                var found = false
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) throw RuntimeException("HTTP ${res.code}")
                    ZipInputStream(res.body!!.byteStream()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory && entry.name.endsWith(".apk")) {
                                FileOutputStream(outApk).use { fos -> zis.copyTo(fos) }
                                found = true
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                }
                runOnUiThread {
                    if (found) {
                        tvStatus.text = "Installing ${outApk.name}..."
                        ApkInstaller.installApkFile(this, outApk)
                    } else {
                        tvStatus.text = "No .apk found inside downloaded artifact."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { tvStatus.text = "Download error: ${e.message}" }
            }
        }.start()
    }

    private fun httpGet(url: String, token: String): String {
        val builder = Request.Builder().url(url).header("Accept", "application/vnd.github+json")
        if (token.isNotEmpty()) builder.header("Authorization", "Bearer $token")
        client.newCall(builder.build()).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw RuntimeException("HTTP ${res.code}: $body")
            return body
        }
    }
}
