package com.luna.adie

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object GitHubPushManager {

    private val client = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    fun pushProject(
        projectDir: File,
        repo: String,
        token: String,
        branch: String = "main",
        onProgress: (String) -> Unit
    ) {
        val refJson = JSONObject(get("https://api.github.com/repos/$repo/git/ref/heads/$branch", token))
        val latestCommitSha = refJson.getJSONObject("object").getString("sha")

        val commitJson = JSONObject(get("https://api.github.com/repos/$repo/git/commits/$latestCommitSha", token))
        val baseTreeSha = commitJson.getJSONObject("tree").getString("sha")

        val files = projectDir.walkTopDown()
            .filter { it.isFile && !it.path.contains("/build/") && !it.path.contains("/.git/") }
            .toList()

        val treeArray = JSONArray()
        files.forEachIndexed { idx, file ->
            val relPath = file.relativeTo(projectDir).path.replace("\\", "/")
            onProgress("Uploading ${idx + 1}/${files.size}: ${file.name}")
            val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            val blobReq = JSONObject().put("content", b64).put("encoding", "base64")
            val blobRes = JSONObject(post("https://api.github.com/repos/$repo/git/blobs", token, blobReq))
            treeArray.put(
                JSONObject()
                    .put("path", relPath)
                    .put("mode", "100644")
                    .put("type", "blob")
                    .put("sha", blobRes.getString("sha"))
            )
        }

        onProgress("Creating Git commit...")
        val treeReq = JSONObject().put("base_tree", baseTreeSha).put("tree", treeArray)
        val treeRes = JSONObject(post("https://api.github.com/repos/$repo/git/trees", token, treeReq))

        val newCommitReq = JSONObject()
            .put("message", "Push ${projectDir.name} from Android Adie 2.0")
            .put("tree", treeRes.getString("sha"))
            .put("parents", JSONArray().put(latestCommitSha))
        val newCommitRes = JSONObject(post("https://api.github.com/repos/$repo/git/commits", token, newCommitReq))

        val updateRefReq = JSONObject().put("sha", newCommitRes.getString("sha"))
        patch("https://api.github.com/repos/$repo/git/refs/heads/$branch", token, updateRefReq)
        onProgress("Pushed! GitHub Actions is now building your APK.")
    }

    private fun get(url: String, token: String): String {
        val req = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw RuntimeException("GET $url -> ${res.code}: $body")
            return body
        }
    }

    private fun post(url: String, token: String, payload: JSONObject): String {
        val req = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw RuntimeException("POST $url -> ${res.code}: $body")
            return body
        }
    }

    private fun patch(url: String, token: String, payload: JSONObject): String {
        val req = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .patch(payload.toString().toRequestBody(jsonType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw RuntimeException("PATCH $url -> ${res.code}: $body")
            return body
        }
    }
}
