package com.luna.adie

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.SchemeDarcula
import java.io.File

class EditorActivity : AppCompatActivity() {

    private lateinit var editor: CodeEditor
    private lateinit var btnChooseFile: Button
    private var files: List<File> = emptyList()
    private var currentFile: File? = null
    private lateinit var projectDir: File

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

        reloadFiles(preferName = "AutoEditEngine.kt")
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
            .setTitle("Project Files")
            .setItems(labels) { _, which -> openFile(files[which]) }
            .show()
    }

    private fun showNewFileDialog() {
        val defaultPath = "app/src/main/java/com/luna/autoedit/NewClass.kt"
        val input = EditText(this).apply { setText(defaultPath) }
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
        val options = arrayOf("Copy Current File", "Delete Current File", "Copy Termux Build Cmd")
        AlertDialog.Builder(this)
            .setTitle("File & Build Actions")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> copyCurrentFile()
                    1 -> deleteCurrentFile()
                    2 -> copyTermuxCommand()
                }
            }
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
        Toast.makeText(this, "Copied to ${copy.name}", Toast.LENGTH_SHORT).show()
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

    private fun openFile(file: File) {
        currentFile = file
        btnChooseFile.text = file.name
        editor.setText(file.readText())
    }
}
