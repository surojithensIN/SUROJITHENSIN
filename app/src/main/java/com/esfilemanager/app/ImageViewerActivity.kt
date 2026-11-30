package com.esfilemanager.app

import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.esfilemanager.app.databinding.ActivityImageViewerBinding
import java.io.File

class ImageViewerActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityImageViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val file = File(intent.getStringExtra("path") ?: return finish())
        binding.toolbar.title = file.name
        binding.ivPreview.setImageURI(Uri.fromFile(file))
    }
}
