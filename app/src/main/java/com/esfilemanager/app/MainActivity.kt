package com.esfilemanager.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.InputType
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.esfilemanager.app.databinding.ActivityMainBinding
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: FileAdapter
    private var currentDir: File = Environment.getExternalStorageDirectory()
    private var showHidden = false
    private var isGridView = false
    private var sortMode = 0
    private var searchQuery = ""

    private val clipboardFiles = mutableListOf<File>()
    private var isCutMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        setupRecyclerView()
        setupListeners()
        checkPermissionsAndLoad()
    }

    private fun setupRecyclerView() {
        adapter = FileAdapter(
            files = emptyList(),
            onItemClick = { file -> handleFileClick(file) },
            onItemLongClick = { updateSelectionUI() }
        )
        binding.recyclerFiles.layoutManager = LinearLayoutManager(this)
        binding.recyclerFiles.adapter = adapter
    }

    private fun setupListeners() {
        binding.swipeRefresh.setOnRefreshListener {
            loadDirectory(currentDir)
            binding.swipeRefresh.isRefreshing = false
        }

        binding.btnUp.setOnClickListener { currentDir.parentFile?.let { loadDirectory(it) } }
        binding.fabAdd.setOnClickListener { showCreateDialog() }

        binding.chipHome.setOnClickListener { loadDirectory(Environment.getExternalStorageDirectory()) }
        binding.chipDownloads.setOnClickListener { loadDirectory(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)) }
        binding.chipImages.setOnClickListener { filterByExtensions(listOf("jpg", "jpeg", "png", "webp", "gif", "bmp")) }
        binding.chipVideos.setOnClickListener { filterByExtensions(listOf("mp4", "mkv", "avi", "mov", "3gp", "webm")) }
        binding.chipAudio.setOnClickListener { filterByExtensions(listOf("mp3", "wav", "m4a", "flac", "aac", "ogg")) }
        binding.chipDocs.setOnClickListener { filterByExtensions(listOf("pdf", "txt", "doc", "docx", "xls", "xlsx", "ppt", "csv", "json", "xml")) }
        binding.chipZip.setOnClickListener { filterByExtensions(listOf("zip")) }
        binding.chipVault.setOnClickListener { startActivity(Intent(this, VaultActivity::class.java)) }
        binding.chipBin.setOnClickListener { startActivity(Intent(this, RecycleBinActivity::class.java)) }

        binding.btnCopy.setOnClickListener { prepareClipboard(false) }
        binding.btnCut.setOnClickListener { prepareClipboard(true) }
        binding.btnDelete.setOnClickListener { deleteSelected() }
        binding.btnZip.setOnClickListener { zipSelected() }
        binding.btnHide.setOnClickListener { hideSelected() }
        binding.btnLock.setOnClickListener { lockSelected() }
        binding.btnSelectAll.setOnClickListener {
            val all = getVisibleFiles(currentDir)
            if (adapter.selectedFiles.size == all.size) adapter.selectedFiles.clear()
            else adapter.selectedFiles.addAll(all)
            adapter.notifyDataSetChanged()
            updateSelectionUI()
        }

        binding.btnPaste.setOnClickListener { performPaste() }
        binding.btnCancelPaste.setOnClickListener {
            clipboardFiles.clear()
            binding.pasteBar.visibility = View.GONE
        }
    }

    private fun checkPermissionsAndLoad() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                Toast.makeText(this, "Please grant All Files Access", Toast.LENGTH_LONG).show()
            } else {
                loadDirectory(currentDir)
                updateStorageBar()
            }
        } else {
            val perm = Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(perm, Manifest.permission.READ_EXTERNAL_STORAGE), 101)
            } else {
                loadDirectory(currentDir)
                updateStorageBar()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()) {
            loadDirectory(currentDir)
            updateStorageBar()
        }
    }

    private fun updateStorageBar() {
        val (used, total) = FileUtils.getStorageStats()
        val pct = if (total > 0) ((used * 100) / total).toInt() else 0
        binding.tvStorageInfo.text = "Internal Storage: ${FileUtils.formatSize(used)} / ${FileUtils.formatSize(total)} ($pct%)"
        binding.progressStorage.progress = pct
    }

    private fun getVisibleFiles(dir: File): List<File> {
        val list = dir.listFiles()?.toList() ?: emptyList()
        return list.filter { f ->
            (showHidden || !f.name.startsWith(".")) &&
            (searchQuery.isEmpty() || f.name.contains(searchQuery, ignoreCase = true))
        }.sortedWith(compareBy<File> { !it.isDirectory }.thenComparator { a, b ->
            when (sortMode) {
                1 -> b.length().compareTo(a.length())
                2 -> b.lastModified().compareTo(a.lastModified())
                3 -> a.extension.compareTo(b.extension, ignoreCase = true)
                else -> a.name.compareTo(b.name, ignoreCase = true)
            }
        })
    }

    private fun loadDirectory(dir: File) {
        currentDir = dir
        binding.tvCurrentPath.text = dir.absolutePath
        adapter.selectionMode = false
        adapter.selectedFiles.clear()
        updateSelectionUI()
        adapter.updateData(getVisibleFiles(dir))
    }

    private fun filterByExtensions(exts: List<String>) {
        val results = mutableListOf<File>()
        fun scan(dir: File, depth: Int) {
            if (depth > 4) return
            dir.listFiles()?.forEach { f ->
                if (!f.name.startsWith(".")) {
                    if (f.isDirectory) scan(f, depth + 1)
                    else if (f.extension.lowercase() in exts) results.add(f)
                }
            }
        }
        scan(Environment.getExternalStorageDirectory(), 0)
        binding.tvCurrentPath.text = "Category: ${exts.joinToString(", ")}"
        adapter.updateData(results)
    }

    private fun handleFileClick(file: File) {
        if (file.isDirectory) {
            loadDirectory(file)
            return
        }
        val ext = file.extension.lowercase()
        when {
            ext == "pdf" -> {
                startActivity(Intent(this, PdfViewerActivity::class.java).putExtra("path", file.absolutePath))
            }
            ext in listOf("txt", "json", "xml", "md", "log", "csv", "kt", "java", "py", "html", "css", "js", "ini", "conf") -> {
                startActivity(Intent(this, TextViewerActivity::class.java).putExtra("path", file.absolutePath))
            }
            ext in listOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> {
                startActivity(Intent(this, ImageViewerActivity::class.java).putExtra("path", file.absolutePath))
            }
            ext in listOf("mp4", "mkv", "avi", "mov", "3gp", "webm", "mp3", "wav", "m4a", "flac", "aac", "ogg") -> {
                startActivity(Intent(this, MediaPlayerActivity::class.java).putExtra("path", file.absolutePath))
            }
            ext == "zip" -> {
                AlertDialog.Builder(this)
                    .setTitle(file.name)
                    .setItems(arrayOf("Extract (Unzip) Here", "Open With", "Hide / Unhide", "Lock in Vault", "Properties")) { _, which ->
                        when (which) {
                            0 -> {
                                FileUtils.unzipFile(file, File(currentDir, file.nameWithoutExtension))
                                loadDirectory(currentDir)
                                Toast.makeText(this, "Extracted!", Toast.LENGTH_SHORT).show()
                            }
                            1 -> FileUtils.openFileExternal(this, file)
                            2 -> { FileUtils.toggleHide(file); loadDirectory(currentDir) }
                            3 -> promptPinAndLock(listOf(file))
                            4 -> showProperties(file)
                        }
                    }.show()
            }
            else -> showFileOptionsDialog(file)
        }
    }

    private fun showFileOptionsDialog(file: File) {
        AlertDialog.Builder(this)
            .setTitle(file.name)
            .setItems(arrayOf("Open With", "View as Text", "Rename", "Hide / Unhide", "Lock in Vault", "Properties", "Move to Recycle Bin")) { _, which ->
                when (which) {
                    0 -> FileUtils.openFileExternal(this, file)
                    1 -> startActivity(Intent(this, TextViewerActivity::class.java).putExtra("path", file.absolutePath))
                    2 -> showRenameDialog(file)
                    3 -> { FileUtils.toggleHide(file); loadDirectory(currentDir) }
                    4 -> promptPinAndLock(listOf(file))
                    5 -> showProperties(file)
                    6 -> { FileUtils.moveToRecycleBin(file); loadDirectory(currentDir) }
                }
            }.show()
    }

    private fun showProperties(file: File) {
        val info = "Name: ${file.name}\nPath: ${file.absolutePath}\nSize: ${FileUtils.formatSize(file.length())}\nModified: ${FileUtils.formatDate(file.lastModified())}\nMD5: ${FileUtils.md5(file)}"
        AlertDialog.Builder(this).setTitle("Properties").setMessage(info).setPositiveButton("OK", null).show()
    }

    private fun showRenameDialog(file: File) {
        val input = EditText(this).apply { setText(file.name) }
        AlertDialog.Builder(this)
            .setTitle("Rename")
            .setView(input)
            .setPositiveButton("Rename") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    file.renameTo(File(file.parentFile, newName))
                    loadDirectory(currentDir)
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showCreateDialog() {
        AlertDialog.Builder(this)
            .setTitle("Create New")
            .setItems(arrayOf("New Folder", "New Text File")) { _, which ->
                val input = EditText(this).apply { hint = if (which == 0) "Folder name" else "File name.txt" }
                AlertDialog.Builder(this)
                    .setTitle(if (which == 0) "New Folder" else "New File")
                    .setView(input)
                    .setPositiveButton("Create") { _, _ ->
                        val name = input.text.toString().trim()
                        if (name.isNotEmpty()) {
                            val target = File(currentDir, name)
                            if (which == 0) target.mkdirs() else target.createNewFile()
                            loadDirectory(currentDir)
                        }
                    }.setNegativeButton("Cancel", null).show()
            }.show()
    }

    private fun updateSelectionUI() {
        binding.actionBarScroll.visibility = if (adapter.selectionMode) View.VISIBLE else View.GONE
    }

    private fun prepareClipboard(cut: Boolean) {
        clipboardFiles.clear()
        clipboardFiles.addAll(adapter.selectedFiles)
        isCutMode = cut
        adapter.selectionMode = false
        adapter.selectedFiles.clear()
        updateSelectionUI()
        if (clipboardFiles.isNotEmpty()) {
            binding.pasteBar.visibility = View.VISIBLE
            binding.tvClipboardInfo.text = "${clipboardFiles.size} item(s) ready to ${if (cut) "move" else "copy"}"
        }
    }

    private fun performPaste() {
        clipboardFiles.forEach { src ->
            FileUtils.copyFileOrDir(src, currentDir)
            if (isCutMode) FileUtils.deleteRecursively(src)
        }
        clipboardFiles.clear()
        binding.pasteBar.visibility = View.GONE
        loadDirectory(currentDir)
        Toast.makeText(this, "Done!", Toast.LENGTH_SHORT).show()
    }

    private fun deleteSelected() {
        val count = adapter.selectedFiles.size
        if (count == 0) return
        AlertDialog.Builder(this)
            .setTitle("Delete $count item(s)?")
            .setPositiveButton("Move to Recycle Bin") { _, _ ->
                adapter.selectedFiles.forEach { FileUtils.moveToRecycleBin(it) }
                loadDirectory(currentDir)
            }
            .setNeutralButton("Permanent Delete") { _, _ ->
                adapter.selectedFiles.forEach { FileUtils.deleteRecursively(it) }
                loadDirectory(currentDir)
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun hideSelected() {
        adapter.selectedFiles.forEach { FileUtils.toggleHide(it) }
        loadDirectory(currentDir)
        Toast.makeText(this, "Updated hidden status!", Toast.LENGTH_SHORT).show()
    }

    private fun lockSelected() {
        val list = adapter.selectedFiles.toList()
        if (list.isNotEmpty()) promptPinAndLock(list)
    }

    private fun promptPinAndLock(files: List<File>) {
        val prefs = getSharedPreferences("es_vault", MODE_PRIVATE)
        val savedPin = prefs.getString("pin", null)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = if (savedPin == null) "Set 4+ digit Vault PIN" else "Enter Vault PIN"
        }
        AlertDialog.Builder(this)
            .setTitle(if (savedPin == null) "Set Vault PIN & Lock" else "Lock in Vault")
            .setView(input)
            .setPositiveButton("Lock") { _, _ ->
                val pin = input.text.toString().trim()
                if (pin.length < 4) {
                    Toast.makeText(this, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (savedPin == null) prefs.edit().putString("pin", pin).apply()
                else if (pin != savedPin) {
                    Toast.makeText(this, "Wrong PIN!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                files.forEach { FileUtils.lockToVault(it, pin) }
                loadDirectory(currentDir)
                Toast.makeText(this, "Locked in Vault!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun zipSelected() {
        val selected = adapter.selectedFiles.toList()
        if (selected.isEmpty()) return
        val input = EditText(this).apply { setText("archive.zip") }
        AlertDialog.Builder(this)
            .setTitle("Compress to ZIP")
            .setView(input)
            .setPositiveButton("Compress") { _, _ ->
                val name = input.text.toString().trim().ifEmpty { "archive.zip" }
                FileUtils.zipFiles(selected, File(currentDir, name))
                loadDirectory(currentDir)
                Toast.makeText(this, "Created $name", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancel", null).show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        val searchItem = menu.findItem(R.id.action_search)
        val searchView = searchItem.actionView as SearchView
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(q: String?): Boolean = false
            override fun onQueryTextChange(q: String?): Boolean {
                searchQuery = q ?: ""
                adapter.updateData(getVisibleFiles(currentDir))
                return true
            }
        })
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_view_toggle -> {
                isGridView = !isGridView
                binding.recyclerFiles.layoutManager = if (isGridView) GridLayoutManager(this, 2) else LinearLayoutManager(this)
                true
            }
            R.id.action_sort -> {
                AlertDialog.Builder(this)
                    .setTitle("Sort By")
                    .setItems(arrayOf("Name", "Size", "Date Modified", "Type")) { _, w ->
                        sortMode = w
                        adapter.updateData(getVisibleFiles(currentDir))
                    }.show()
                true
            }
            R.id.action_hidden -> {
                showHidden = !showHidden
                item.isChecked = showHidden
                adapter.updateData(getVisibleFiles(currentDir))
                true
            }
            R.id.action_new_folder, R.id.action_new_file -> { showCreateDialog(); true }
            R.id.action_vault -> { startActivity(Intent(this, VaultActivity::class.java)); true }
            R.id.action_recycle_bin -> { startActivity(Intent(this, RecycleBinActivity::class.java)); true }
            R.id.action_app_manager -> { startActivity(Intent(this, AppManagerActivity::class.java)); true }
            R.id.action_analyzer -> { startActivity(Intent(this, StorageAnalyzerActivity::class.java)); true }
            R.id.action_ftp -> { startActivity(Intent(this, FtpServerActivity::class.java)); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            adapter.selectionMode -> {
                adapter.selectionMode = false
                adapter.selectedFiles.clear()
                updateSelectionUI()
                adapter.notifyDataSetChanged()
            }
            currentDir != Environment.getExternalStorageDirectory() && currentDir.parentFile != null -> {
                loadDirectory(currentDir.parentFile!!)
            }
            else -> super.onBackPressed()
        }
    }
}
