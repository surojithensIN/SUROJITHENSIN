package com.esfilemanager.app

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.esfilemanager.app.databinding.ActivityTextViewerBinding
import java.io.File

class TextViewerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTextViewerBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTextViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val file = File(intent.getStringExtra("path") ?: return finish())
        binding.toolbar.title = file.name
        binding.etContent.setText(file.readText())
        binding.btnSave.setOnClickListener {
            file.writeText(binding.etContent.text.toString())
            Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()
        }
    }
}
