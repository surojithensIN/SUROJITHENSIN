package com.esfilemanager.app

import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.MediaController
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import com.esfilemanager.app.databinding.ActivityMediaPlayerBinding
import java.io.File

class MediaPlayerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMediaPlayerBinding
    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMediaPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val file = File(intent.getStringExtra("path") ?: return finish())
        binding.toolbar.title = file.name
        val ext = file.extension.lowercase()

        if (ext in listOf("mp3", "wav", "m4a", "flac", "aac", "ogg")) {
            binding.videoView.visibility = View.GONE
            binding.audioPanel.visibility = View.VISIBLE
            binding.tvAudioTitle.text = file.name

            mediaPlayer = MediaPlayer.create(this, Uri.fromFile(file)).apply {
                start()
            }
            binding.seekBarAudio.max = mediaPlayer?.duration ?: 0
            binding.btnPlayPause.setOnClickListener {
                val mp = mediaPlayer ?: return@setOnClickListener
                if (mp.isPlaying) {
                    mp.pause()
                    binding.btnPlayPause.text = "Play"
                } else {
                    mp.start()
                    binding.btnPlayPause.text = "Pause"
                }
            }
            binding.seekBarAudio.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) mediaPlayer?.seekTo(progress)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
            val updateRunnable = object : Runnable {
                override fun run() {
                    mediaPlayer?.let {
                        binding.seekBarAudio.progress = it.currentPosition
                        handler.postDelayed(this, 500)
                    }
                }
            }
            handler.post(updateRunnable)
        } else {
            val controller = MediaController(this)
            controller.setAnchorView(binding.videoView)
            binding.videoView.setMediaController(controller)
            binding.videoView.setVideoURI(Uri.fromFile(file))
            binding.videoView.start()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        mediaPlayer?.release()
        super.onDestroy()
    }
}
