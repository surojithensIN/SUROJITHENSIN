package com.esfilemanager.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.io.File

class FileAdapter(
    private var files: List<File>,
    private val onItemClick: (File) -> Unit,
    private val onItemLongClick: (File) -> Unit
) : RecyclerView.Adapter<FileAdapter.ViewHolder>() {

    val selectedFiles = mutableSetOf<File>()
    var selectionMode = false

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivIcon)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvDetails: TextView = view.findViewById(R.id.tvDetails)
        val cbSelect: CheckBox = view.findViewById(R.id.cbSelect)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_file, parent, false)
        return ViewHolder(v)
    }

    override fun getItemCount() = files.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val file = files[position]
        holder.tvName.text = if (file.name.startsWith(".")) "${file.name} (Hidden)" else file.name
        holder.tvDetails.text = if (file.isDirectory) {
            val count = file.listFiles()?.size ?: 0
            "$count items • ${FileUtils.formatDate(file.lastModified())}"
        } else {
            "${FileUtils.formatSize(file.length())} • ${FileUtils.formatDate(file.lastModified())}"
        }

        val ext = file.extension.lowercase()
        val iconRes = when {
            file.isDirectory -> android.R.drawable.ic_menu_agenda
            ext in listOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> android.R.drawable.ic_menu_gallery
            ext in listOf("mp4", "mkv", "avi", "mov", "3gp", "webm") -> android.R.drawable.ic_media_play
            ext in listOf("mp3", "wav", "m4a", "flac", "aac", "ogg") -> android.R.drawable.ic_lock_silent_mode_off
            ext == "pdf" -> android.R.drawable.ic_menu_info_details
            else -> android.R.drawable.ic_menu_edit
        }
        holder.ivIcon.setImageResource(iconRes)

        holder.cbSelect.visibility = if (selectionMode) View.VISIBLE else View.GONE
        holder.cbSelect.isChecked = selectedFiles.contains(file)

        holder.itemView.setOnClickListener {
            if (selectionMode) toggleSelection(file) else onItemClick(file)
        }
        holder.itemView.setOnLongClickListener {
            if (!selectionMode) {
                selectionMode = true
                toggleSelection(file)
                onItemLongClick(file)
            }
            true
        }
        holder.cbSelect.setOnClickListener { toggleSelection(file) }
    }

    private fun toggleSelection(file: File) {
        if (selectedFiles.contains(file)) selectedFiles.remove(file) else selectedFiles.add(file)
        notifyDataSetChanged()
    }

    fun updateData(newFiles: List<File>) {
        files = newFiles
        notifyDataSetChanged()
    }
}
