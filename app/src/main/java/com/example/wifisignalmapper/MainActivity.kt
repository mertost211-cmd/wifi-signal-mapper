package com.example.wifisignalmapper

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.File

data class Reading(
    val room: String,
    val ssid: String,
    val rssi: Int,
    val timestamp: Long
)

class MainActivity : AppCompatActivity() {

    private lateinit var roomInput: EditText
    private lateinit var statusText: TextView
    private lateinit var resultsList: ListView

    private val readings = mutableListOf<Reading>()
    private lateinit var dataFile: File

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            performMeasurement()
        } else {
            Toast.makeText(
                this,
                "Sinyal gücünü ölçmek için konum izni gerekiyor.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        roomInput = findViewById(R.id.room_input)
        statusText = findViewById(R.id.status_text)
        resultsList = findViewById(R.id.results_list)

        val btnMeasure: Button = findViewById(R.id.btn_measure)
        val btnReset: Button = findViewById(R.id.btn_reset)

        dataFile = File(filesDir, "wifi_data.csv")
        loadReadings()
        refreshList()

        btnMeasure.setOnClickListener {
            val room = roomInput.text.toString().trim()
            if (room.isEmpty()) {
                Toast.makeText(this, "Önce bir oda adı yaz.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            requestPermissionAndMeasure()
        }

        btnReset.setOnClickListener {
            readings.clear()
            if (dataFile.exists()) dataFile.delete()
            statusText.text = "Veriler sıfırlandı."
            refreshList()
        }
    }

    private fun requestPermissionAndMeasure() {
        val hasPermission = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            performMeasurement()
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun performMeasurement() {
        val room = roomInput.text.toString().trim()
        if (room.isEmpty()) return

        val wifiManager =
            applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val info = wifiManager.connectionInfo

        if (info == null || info.networkId == -1) {
            statusText.text = "WiFi'a bağlı değilsin gibi görünüyor."
            return
        }

        val rssi = info.rssi
        val ssid = info.ssid?.replace("\"", "") ?: "Bilinmiyor"
        val reading = Reading(room, ssid, rssi, System.currentTimeMillis())

        readings.add(reading)
        appendReadingToFile(reading)

        statusText.text = "[$room] $ssid: $rssi dBm — kaydedildi (${describeStrength(rssi)})"
        refreshList()
    }

    private fun describeStrength(rssi: Int): String {
        return when {
            rssi >= -50 -> "mükemmel"
            rssi >= -67 -> "iyi"
            rssi >= -80 -> "zayıf"
            else -> "çok zayıf"
        }
    }

    private fun appendReadingToFile(r: Reading) {
        dataFile.appendText("${r.timestamp},${r.room},${r.ssid},${r.rssi}\n")
    }

    private fun loadReadings() {
        readings.clear()
        if (!dataFile.exists()) return
        dataFile.readLines().forEach { line ->
            val parts = line.split(",")
            if (parts.size == 4) {
                val ts = parts[0].toLongOrNull() ?: return@forEach
                val rssi = parts[3].toIntOrNull() ?: return@forEach
                readings.add(Reading(parts[1], parts[2], rssi, ts))
            }
        }
    }

    private fun refreshList() {
        val averages = readings
            .groupBy { it.room }
            .map { (room, list) ->
                val avg = list.map { it.rssi }.average()
                Triple(room, avg, list.size)
            }
            .sortedByDescending { it.second }

        val lines = averages.map { (room, avg, count) ->
            val label = describeStrength(avg.toInt())
            "%.0f dBm  —  %s  (%d ölçüm, %s)".format(avg, room, count, label)
        }

        resultsList.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            lines
        )
    }
}
