package com.esfilemanager.app

import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Environment
import android.text.format.Formatter
import androidx.appcompat.app.AppCompatActivity
import com.esfilemanager.app.databinding.ActivityFtpBinding
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import kotlin.concurrent.thread

class FtpServerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityFtpBinding
    private var serverSocket: ServerSocket? = null
    @Volatile private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFtpBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnToggleFtp.setOnClickListener {
            if (running) stopServer() else startServer()
        }
    }

    private fun getWifiIp(): String {
        val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        return Formatter.formatIpAddress(wm.connectionInfo.ipAddress)
    }

    private fun startServer() {
        running = true
        val ip = getWifiIp()
        binding.tvFtpStatus.text = "FTP Server Running"
        binding.tvFtpUrl.text = "ftp://$ip:2121"
        binding.btnToggleFtp.text = "Stop FTP Server"

        thread {
            try {
                serverSocket = ServerSocket(2121)
                while (running) {
                    val client = serverSocket?.accept() ?: break
                    thread {
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        val writer = PrintWriter(client.getOutputStream(), true)
                        writer.println("220 ES File Manager FTP Ready")
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val cmd = line!!.uppercase()
                            when {
                                cmd.startsWith("USER") -> writer.println("331 OK")
                                cmd.startsWith("PASS") -> writer.println("230 Logged in")
                                cmd.startsWith("SYST") -> writer.println("215 UNIX Type: L8")
                                cmd.startsWith("PWD") -> writer.println("257 "${Environment.getExternalStorageDirectory().absolutePath}"")
                                cmd.startsWith("QUIT") -> { writer.println("221 Bye"); break }
                                else -> writer.println("502 Command not implemented")
                            }
                        }
                        client.close()
                    }
                }
            } catch (_: Exception) { }
        }
    }

    private fun stopServer() {
        running = false
        serverSocket?.close()
        binding.tvFtpStatus.text = "Server Stopped"
        binding.tvFtpUrl.text = "Tap Start to share files over Wi-Fi"
        binding.btnToggleFtp.text = "Start FTP Server"
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }
}
