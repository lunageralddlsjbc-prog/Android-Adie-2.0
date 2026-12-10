package com.luna.adie

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var rvProjects: RecyclerView
    private var projects: List<File> = emptyList()

    private val pickApkLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ApkInstaller.installFromUri(this, uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rvProjects = findViewById(R.id.rvProjects)
        rvProjects.layoutManager = LinearLayoutManager(this)

        findViewById<Button>(R.id.btnNewVideoProject).setOnClickListener {
            showCreateDialog()
        }

        findViewById<Button>(R.id.btnCloudBuild).setOnClickListener {
            startActivity(Intent(this, GitHubBuildActivity::class.java))
        }

        findViewById<Button>(R.id.btnInstallApk).setOnClickListener {
            pickApkLauncher.launch(arrayOf("application/vnd.android.package-archive"))
        }

        refreshProjects()
    }

    override fun onResume() {
        super.onResume()
        refreshProjects()
    }

    private fun refreshProjects() {
        projects = ProjectManager.listProjects(this)
        rvProjects.adapter = ProjectAdapter(projects)
    }

    private fun showCreateDialog() {
        val input = EditText(this).apply {
            hint = "LunaAutoEdit"
            setText("LunaAutoEdit")
        }
        AlertDialog.Builder(this)
            .setTitle("New AI Video Editor Project")
            .setMessage("Creates a complete Media3 + ML Kit video editor project.")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val created = ProjectManager.createFromVideoTemplate(this, input.text.toString())
                Toast.makeText(this, "Created ${created.name}", Toast.LENGTH_SHORT).show()
                refreshProjects()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    inner class ProjectAdapter(private val items: List<File>) :
        RecyclerView.Adapter<ProjectAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val tvName: TextView = view.findViewById(R.id.tvProjectName)
            val tvInfo: TextView = view.findViewById(R.id.tvProjectInfo)
            val btnOpen: Button = view.findViewById(R.id.btnOpen)
            val btnCopy: Button = view.findViewById(R.id.btnCopy)
            val btnZip: Button = view.findViewById(R.id.btnZip)
            val btnDelete: Button = view.findViewById(R.id.btnDelete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_project, parent, false)
            return VH(v)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val dir = items[position]
            val count = ProjectManager.listEditableFiles(dir).size
            holder.tvName.text = dir.name
            holder.tvInfo.text = "$count files • Media3 + ML Kit AI Editor"

            holder.btnOpen.setOnClickListener {
                startActivity(Intent(this@MainActivity, EditorActivity::class.java).apply {
                    putExtra("project_path", dir.absolutePath)
                })
            }

            holder.btnCopy.setOnClickListener {
                val copied = ProjectManager.copyProject(this@MainActivity, dir)
                Toast.makeText(this@MainActivity, "Copied to ${copied.name}", Toast.LENGTH_SHORT).show()
                refreshProjects()
            }

            holder.btnZip.setOnClickListener {
                val zip = ProjectManager.exportProjectZip(this@MainActivity, dir)
                val savedPath = ProjectManager.saveZipToDownloads(this@MainActivity, zip)
                if (savedPath != null) {
                    Toast.makeText(this@MainActivity, "Saved to $savedPath", Toast.LENGTH_LONG).show()
                } else {
                    val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.provider", zip)
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(share, "Export ${dir.name}.zip"))
                }
            }

            holder.btnDelete.setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Delete ${dir.name}?")
                    .setPositiveButton("Delete") { _, _ ->
                        ProjectManager.deleteProject(dir)
                        refreshProjects()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
    }
}
