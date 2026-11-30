package com.esfilemanager.app

import android.os.Bundle
import android.os.Environment
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.esfilemanager.app.databinding.ActivityListGenericBinding
import java.io.File

class StorageAnalyzerActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.title = "Storage Analyzer"

        val allFiles = mutableListOf<File>()
        fun scan(dir: File, depth: Int) {
            if (depth > 5) return
            dir.listFiles()?.forEach { f ->
                if (!f.name.startsWith(".")) {
                    if (f.isDirectory) scan(f, depth + 1) else allFiles.add(f)
                }
            }
        }
        scan(Environment.getExternalStorageDirectory(), 0)
        val largest = allFiles.sortedByDescending { it.length() }.take(50)
        val (used, total) = FileUtils.getStorageStats()
        binding.tvSummary.text = "Used: ${FileUtils.formatSize(used)} / ${FileUtils.formatSize(total)} • Top 50 Largest Files"

        val adapter = FileAdapter(largest, { FileUtils.openFileExternal(this, it) }, {})
        binding.recyclerGeneric.layoutManager = LinearLayoutManager(this)
        binding.recyclerGeneric.adapter = adapter
    }
}
