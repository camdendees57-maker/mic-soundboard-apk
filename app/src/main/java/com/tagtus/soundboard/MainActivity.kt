package com.tagtus.soundboard

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Environment
import android.widget.Button
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File

class MainActivity : AppCompatActivity() {
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: SoundAdapter
    private lateinit var refreshButton: Button
    private lateinit var volumeSeekBar: SeekBar
    private var mediaPlayer: MediaPlayer? = null
    private var currentVolume = 1.0f
    private val soundFiles = mutableListOf<File>()

    companion object {
        private const val PERMISSION_REQUEST = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerView = findViewById(R.id.recyclerView)
        refreshButton = findViewById(R.id.refreshButton)
        volumeSeekBar = findViewById(R.id.volumeSeekBar)

        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = SoundAdapter(soundFiles) { file -> playSound(file) }
        recyclerView.adapter = adapter

        volumeSeekBar.max = 100
        volumeSeekBar.progress = 100
        volumeSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentVolume = progress / 100f
                mediaPlayer?.setVolume(currentVolume, currentVolume)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        refreshButton.setOnClickListener { loadSounds() }

        checkPermissions()
    }

    private fun checkPermissions() {
        val permissions = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.RECORD_AUDIO
        )
        val needed = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), PERMISSION_REQUEST)
        } else {
            loadSounds()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            loadSounds()
        } else {
            Toast.makeText(this, "Permissions needed to scan sounds", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadSounds() {
        soundFiles.clear()
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val soundboardDir = File(downloads, "Soundboard")
        if (!soundboardDir.exists()) soundboardDir.mkdirs()

        soundboardDir.listFiles()?.filter { it.extension.equals("mp3", true) || it.extension.equals("wav", true) || it.extension.equals("ogg", true) }?.let {
            soundFiles.addAll(it.sortedBy { f -> f.name })
        }

        // Also check root downloads
        downloads.listFiles()?.filter { it.isFile && (it.extension.equals("mp3", true) || it.extension.equals("wav", true)) }?.let {
            soundFiles.addAll(it.sortedBy { f -> f.name })
        }

        adapter.notifyDataSetChanged()
        Toast.makeText(this, "Loaded ${soundFiles.size} sounds", Toast.LENGTH_SHORT).show()
    }

    private fun playSound(file: File) {
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            try {
                setDataSource(file.absolutePath)
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                setAudioAttributes(attributes)
                setVolume(currentVolume, currentVolume)
                prepare()
                start()
                // Try to force through mic path
                val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                audioManager.isSpeakerphoneOn = false
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Play failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        mediaPlayer?.release()
        super.onDestroy()
    }
}
