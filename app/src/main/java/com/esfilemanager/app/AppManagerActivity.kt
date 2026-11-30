package com.esfilemanager.app

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.esfilemanager.app.databinding.ActivityListGenericBinding
import java.io.File

class AppManagerActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.title = "App Manager"

        val apps = packageManager.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
        val apkFiles = apps.map { File(it.sourceDir) }
        binding.tvSummary.text = "${apps.size} User Apps Installed (Tap to Backup APK or Uninstall)"

        val adapter = FileAdapter(apkFiles, { file ->
            val appInfo = apps.firstOrNull { it.sourceDir == file.absolutePath } ?: return@FileAdapter
            val label = packageManager.getApplicationLabel(appInfo).toString()
            AlertDialog.Builder(this)
                .setTitle(label)
                .setItems(arrayOf("Backup APK to Downloads/AppBackups", "Uninstall")) { _, which ->
                    if (which == 0) {
                        val outDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AppBackups")
                        outDir.mkdirs()
                        file.copyTo(File(outDir, "$label.apk"), overwrite = true)
                        Toast.makeText(this, "Backed up $label.apk", Toast.LENGTH_SHORT).show()
                    } else {
                        startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${appInfo.packageName}")))
                    }
                }.show()
        }, {})
        binding.recyclerGeneric.layoutManager = LinearLayoutManager(this)
        binding.recyclerGeneric.adapter = adapter
    }
}
