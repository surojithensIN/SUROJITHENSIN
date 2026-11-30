package com.esfilemanager.app

import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.esfilemanager.app.databinding.ActivityListGenericBinding
import java.io.File

class VaultActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.title = "Locked Vault"

        val vault = FileUtils.VAULT_DIR
        val files = vault.listFiles()?.filter { it.name.endsWith(".eslock") } ?: emptyList()
        binding.tvSummary.text = "${files.size} locked item(s) (Tap to Unlock with PIN)"

        lateinit var adapter: FileAdapter
        adapter = FileAdapter(files, { file ->
            val input = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                hint = "Enter Vault PIN"
            }
            AlertDialog.Builder(this)
                .setTitle("Unlock ${file.name.removeSuffix(".eslock")}")
                .setView(input)
                .setPositiveButton("Unlock") { _, _ ->
                    val pin = input.text.toString().trim()
                    if (FileUtils.unlockFromVault(file, pin)) {
                        Toast.makeText(this, "Unlocked & Restored!", Toast.LENGTH_SHORT).show()
                        adapter.updateData(vault.listFiles()?.filter { it.name.endsWith(".eslock") } ?: emptyList())
                    } else {
                        Toast.makeText(this, "Wrong PIN or failed to unlock", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancel", null).show()
        }, {})
        binding.recyclerGeneric.layoutManager = LinearLayoutManager(this)
        binding.recyclerGeneric.adapter = adapter
    }
}
