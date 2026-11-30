package com.esfilemanager.app

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.esfilemanager.app.databinding.ActivityListGenericBinding
import java.io.File

class RecycleBinActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.title = "Recycle Bin"

        val bin = FileUtils.RECYCLE_BIN_DIR
        val files = bin.listFiles()?.filter { !it.name.endsWith(".meta") } ?: emptyList()
        binding.tvSummary.text = "${files.size} item(s) in Recycle Bin (Tap to Restore or Delete)"

        lateinit var adapter: FileAdapter
        adapter = FileAdapter(files, { file ->
            AlertDialog.Builder(this)
                .setTitle(file.name)
                .setItems(arrayOf("Restore", "Delete Permanently")) { _, w ->
                    val meta = File(bin, "${file.name}.meta")
                    if (w == 0 && meta.exists()) {
                        val orig = File(meta.readText())
                        orig.parentFile?.mkdirs()
                        file.renameTo(orig)
                        meta.delete()
                        Toast.makeText(this, "Restored!", Toast.LENGTH_SHORT).show()
                    } else {
                        FileUtils.deleteRecursively(file)
                        meta.delete()
                    }
                    adapter.updateData(bin.listFiles()?.filter { !it.name.endsWith(".meta") } ?: emptyList())
                }.show()
        }, {})
        binding.recyclerGeneric.layoutManager = LinearLayoutManager(this)
        binding.recyclerGeneric.adapter = adapter
    }
}
