package com.luna.adie

import android.content.ContentValues
import android.content.Context
import android.content.res.AssetManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ProjectManager {

    private const val TEMPLATE_PATH = "templates/ai_video_editor"

    fun projectsRoot(context: Context): File {
        val dir = File(context.filesDir, "projects")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listProjects(context: Context): List<File> {
        return projectsRoot(context)
            .listFiles { file -> file.isDirectory }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun createFromVideoTemplate(context: Context, rawName: String): File {
        val cleanName = rawName.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
            .ifEmpty { "LunaAutoEdit_${System.currentTimeMillis() % 10000}" }
        val target = uniqueDir(context, cleanName)
        copyAssetFolder(context.assets, TEMPLATE_PATH, target)
        return target
    }

    fun copyProject(context: Context, source: File): File {
        val target = uniqueDir(context, "${source.name}_copy")
        source.copyRecursively(target, overwrite = true)
        return target
    }

    fun deleteProject(projectDir: File): Boolean {
        return projectDir.deleteRecursively()
    }

    fun listEditableFiles(projectDir: File): List<File> {
        return projectDir.walkTopDown()
            .filter { it.isFile && !it.path.contains("/build/") }
            .sortedBy { it.relativeTo(projectDir).path }
            .toList()
    }

    fun exportProjectZip(context: Context, projectDir: File): File {
        val zipFile = File(context.cacheDir, "${projectDir.name}.zip")
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            projectDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val entryName = "${projectDir.name}/${file.relativeTo(projectDir).path}"
                zos.putNextEntry(ZipEntry(entryName))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        return zipFile
    }

    fun saveZipToDownloads(context: Context, zipFile: File): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, zipFile.name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AdieProjects")
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out ->
            zipFile.inputStream().use { it.copyTo(out) }
        }
        return "Download/AdieProjects/${zipFile.name}"
    }

    private fun uniqueDir(context: Context, baseName: String): File {
        val root = projectsRoot(context)
        var candidate = File(root, baseName)
        var index = 2
        while (candidate.exists()) {
            candidate = File(root, "${baseName}_$index")
            index++
        }
        candidate.mkdirs()
        return candidate
    }

    private fun copyAssetFolder(assets: AssetManager, assetPath: String, destDir: File) {
        val items = assets.list(assetPath) ?: return
        if (items.isEmpty()) {
            destDir.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                FileOutputStream(destDir).use { output -> input.copyTo(output) }
            }
        } else {
            destDir.mkdirs()
            for (item in items) {
                copyAssetFolder(assets, "$assetPath/$item", File(destDir, item))
            }
        }
    }
}
