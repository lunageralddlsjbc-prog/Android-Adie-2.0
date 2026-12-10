package com.luna.adie

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.SchemeDarcula
import java.io.File
import java.io.FileOutputStream

class EditorActivity : AppCompatActivity() {

    private lateinit var editor: CodeEditor
    private lateinit var btnChooseFile: Button
    private var files: List<File> = emptyList()
    private var currentFile: File? = null
    private lateinit var projectDir: File

    private val importAssetLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@registerForActivityResult
        val assetsDir = File(projectDir, "app/src/main/assets").apply { mkdirs() }
        var count = 0
        uris.forEach { uri ->
            val name = queryFileName(uri) ?: "asset_${System.currentTimeMillis()}"
            val out = File(assetsDir, name)
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(out).use { output -> input.copyTo(output) }
                count++
            }
        }
        Toast.makeText(this, "Imported $count asset(s) to assets/", Toast.LENGTH_LONG).show()
        reloadFiles()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        val path = intent.getStringExtra("project_path")
        if (path == null) {
            finish()
            return
        }
        projectDir = File(path)

        editor = findViewById(R.id.codeEditor)
        editor.colorScheme = SchemeDarcula()
        editor.setTextSize(13f)

        btnChooseFile = findViewById(R.id.btnChooseFile)
        btnChooseFile.setOnClickListener { showFilePicker() }

        findViewById<Button>(R.id.btnNewFile).setOnClickListener { showNewFileDialog() }
        findViewById<Button>(R.id.btnFileActions).setOnClickListener { showMoreActions() }
        findViewById<Button>(R.id.btnSaveFile).setOnClickListener { saveCurrentFile() }

        setupSymbolBar()
        reloadFiles(preferName = "AutoEditEngine.kt")
    }

    private fun setupSymbolBar() {
        val bar = findViewById<LinearLayout>(R.id.symbolBar)
        val items = listOf(
            "Undo" to null, "Redo" to null,
            "Tab" to "    ", "{" to "{", "}" to "}", "(" to "(", ")" to ")",
            "=" to "=", "." to ".", "\"" to "\"", "->" to "->", ":" to ":"
        )
        items.forEach { (label, insertText) ->
            val btn = Button(this).apply {
                text = label
                textSize = 11f
                setPadding(18, 6, 18, 6)
                setOnClickListener {
                    when (label) {
                        "Undo" -> editor.undo()
                        "Redo" -> editor.redo()
                        else -> if (insertText != null) {
                            val c = editor.cursor
                            editor.text.insert(c.leftLine, c.leftColumn, insertText)
                        }
                    }
                }
            }
            bar.addView(btn)
        }
    }

    private fun reloadFiles(preferName: String? = null) {
        files = ProjectManager.listEditableFiles(projectDir)
        if (files.isNotEmpty()) {
            val target = files.firstOrNull { it.name == preferName } ?: files.first()
            openFile(target)
        } else {
            currentFile = null
            btnChooseFile.text = "No Files"
            editor.setText("")
        }
    }

    private fun saveCurrentFile() {
        currentFile?.let { file ->
            file.writeText(editor.text.toString())
            Toast.makeText(this, "Saved ${file.name}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showFilePicker() {
        if (files.isEmpty()) return
        val labels = files.map { it.relativeTo(projectDir).path }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Project Files (${files.size})")
            .setItems(labels) { _, which -> openFile(files[which]) }
            .show()
    }

    private fun showNewFileDialog() {
        val input = EditText(this).apply { setText("app/src/main/java/com/luna/autoedit/NewClass.kt") }
        AlertDialog.Builder(this)
            .setTitle("Create New File")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val rel = input.text.toString().trim().trimStart('/')
                if (rel.isNotEmpty()) {
                    val f = File(projectDir, rel)
                    f.parentFile?.mkdirs()
                    if (!f.exists()) f.writeText("// $rel\n")
                    reloadFiles(f.name)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMoreActions() {
        val options = arrayOf(
            "Import Asset (PNG / MP3 / JSON)",
            "Push Project to GitHub & Build APK",
            "Copy Current File",
            "Delete Current File",
            "Copy Termux Build Cmd"
        )
        AlertDialog.Builder(this)
            .setTitle("IDE Tools")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> importAssetLauncher.launch(arrayOf("*/*"))
                    1 -> showPushDialog()
                    2 -> copyCurrentFile()
                    3 -> deleteCurrentFile()
                    4 -> copyTermuxCommand()
                }
            }
            .show()
    }

    private fun showPushDialog() {
        saveCurrentFile()
        val prefs = getSharedPreferences("adie_prefs", MODE_PRIVATE)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val etRepo = EditText(this).apply {
            hint = "owner/video-editor-repo"
            setText(prefs.getString("push_repo", "lunageralddlsjbc-prog/LunaAutoEdit"))
        }
        val etToken = EditText(this).apply {
            hint = "GitHub Token (Contents + Actions)"
            setText(prefs.getString("token", ""))
        }
        layout.addView(etRepo)
        layout.addView(etToken)

        AlertDialog.Builder(this)
            .setTitle("Push & Auto-Build APK")
            .setView(layout)
            .setPositiveButton("Push Now") { _, _ ->
                val repo = etRepo.text.toString().trim()
                val token = etToken.text.toString().trim()
                prefs.edit().putString("push_repo", repo).putString("token", token).apply()
                if (repo.isEmpty() || token.isEmpty()) {
                    Toast.makeText(this, "Repo and Token required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                Toast.makeText(this, "Pushing ${projectDir.name}...", Toast.LENGTH_SHORT).show()
                Thread {
                    try {
                        GitHubPushManager.pushProject(projectDir, repo, token) { msg ->
                            runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            AlertDialog.Builder(this)
                                .setTitle("Push Failed")
                                .setMessage(e.message)
                                .setPositiveButton("OK", null)
                                .show()
                        }
                    }
                }.start()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun copyCurrentFile() {
        val file = currentFile ?: return
        val base = file.nameWithoutExtension
        val ext = if (file.extension.isNotEmpty()) ".${file.extension}" else ""
        var copy = File(file.parentFile, "${base}_copy$ext")
        var idx = 2
        while (copy.exists()) {
            copy = File(file.parentFile, "${base}_copy_$idx$ext")
            idx++
        }
        file.copyTo(copy)
        reloadFiles(copy.name)
    }

    private fun deleteCurrentFile() {
        val file = currentFile ?: return
        AlertDialog.Builder(this)
            .setTitle("Delete ${file.name}?")
            .setPositiveButton("Delete") { _, _ ->
                file.delete()
                reloadFiles()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun copyTermuxCommand() {
        val cmd = "unzip -o /sdcard/Download/AdieProjects/${projectDir.name}.zip && cd ${projectDir.name} && git add . && git commit -m \"update\" && git push"
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Termux Build", cmd))
        Toast.makeText(this, "Copied Termux command!", Toast.LENGTH_SHORT).show()
    }

    private fun queryFileName(uri: Uri): String? {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) return cursor.getString(idx)
        }
        return null
    }

    private fun openFile(file: File) {
        currentFile = file
        btnChooseFile.text = file.name
        val isText = file.extension.lowercase() in listOf("kt", "kts", "xml", "yml", "yaml", "json", "properties", "txt", "md")
        editor.setText(if (isText) file.readText() else "// Binary asset file: ${file.name} (${file.length()} bytes)")
    }
}
