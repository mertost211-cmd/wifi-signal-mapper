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
