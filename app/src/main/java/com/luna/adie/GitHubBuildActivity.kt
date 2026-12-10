package com.luna.adie

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

class GitHubBuildActivity : AppCompatActivity() {

    private lateinit var etRepo: EditText
    private lateinit var etToken: EditText
    private lateinit var tvStatus: TextView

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
            tvStatus.text = "Please paste a GitHub Personal Access Token (Actions: Read) to download artifacts."
            return
        }
        tvStatus.text = "Fetching latest build artifact..."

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
                runOnUiThread { tvStatus.text = "Downloading APK ZIP..." }

                val apkFile = downloadAndUnzipApk(downloadUrl, token)
                runOnUiThread {
                    if (apkFile != null) {
                        tvStatus.text = "Installing ${apkFile.name}..."
                        ApkInstaller.installApkFile(this, apkFile)
                    } else {
                        tvStatus.text = "Downloaded ZIP did not contain an .apk file."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { tvStatus.text = "Download error: ${e.message}" }
            }
        }.start()
    }

    private fun httpGet(urlStr: String, token: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Android-Adie-2.0")
            if (token.isNotEmpty()) setRequestProperty("Authorization", "Bearer $token")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream.bufferedReader().readText()
        if (code !in 200..299) throw RuntimeException("HTTP $code: $body")
        return body
    }

    private fun downloadAndUnzipApk(apiUrl: String, token: String): File? {
        val first = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Android-Adie-2.0")
            setRequestProperty("Authorization", "Bearer $token")
        }
        val location = first.getHeaderField("Location") ?: apiUrl
        val downloadConn = URL(location).openConnection() as HttpURLConnection

        val outApk = File(cacheDir, "cloud_build.apk")
        ZipInputStream(downloadConn.inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".apk")) {
                    FileOutputStream(outApk).use { fos -> zis.copyTo(fos) }
                    return outApk
                }
                entry = zis.nextEntry
            }
        }
        return null
    }
}
