package com.luna.adie

import android.os.Bundle
import android.widget.Button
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

        val path = intent.getStringExtra("project_path") ?: return finish()
        projectDir = File(path)
        files = ProjectManager.listEditableFiles(projectDir)

        editor = findViewById(R.id.codeEditor)
        editor.colorScheme = SchemeDarcula()
        editor.setTextSize(13f)

        btnChooseFile = findViewById(R.id.btnChooseFile)
        btnChooseFile.setOnClickListener { showFilePicker() }

        findViewById<Button>(R.id.btnSaveFile).setOnClickListener {
            currentFile?.let { file ->
                file.writeText(editor.text.toString())
                Toast.makeText(this, "Saved ${file.name}", Toast.LENGTH_SHORT).show()
            }
        }

        if (files.isNotEmpty()) {
            val defaultFile = files.firstOrNull { it.name == "AutoEditEngine.kt" } ?: files.first()
            openFile(defaultFile)
        }
    }

    private fun showFilePicker() {
        val labels = files.map { it.relativeTo(projectDir).path }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Open File")
            .setItems(labels) { _, which -> openFile(files[which]) }
            .show()
    }

    private fun openFile(file: File) {
        currentFile = file
        btnChooseFile.text = file.name
        editor.setText(file.readText())
    }
}
