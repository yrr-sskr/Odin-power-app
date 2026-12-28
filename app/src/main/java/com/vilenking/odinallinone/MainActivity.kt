package com.vilenking.odinallinone

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.CheckBox
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var currentSlot: String = ""
    private var isFlashing = false
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var tvBL: TextView
    private lateinit var tvAP: TextView
    private lateinit var tvCP: TextView
    private lateinit var tvCSC: TextView
    private lateinit var tvUSERDATA: TextView
    private lateinit var tvLogConsole: TextView
    private lateinit var tvFlashStage: TextView
    private lateinit var tvFlashPercent: TextView
    private lateinit var pbFlashProgress: ProgressBar
    private lateinit var btnStartFlash: Button
    private lateinit var btnReset: Button

    private val selectedFiles = mutableMapOf<String, Uri>()

    private val filePickerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val uri: Uri? = result.data?.data
                if (uri != null && currentSlot.isNotEmpty()) {
                    selectedFiles[currentSlot] = uri
                    val fileName = getFileName(uri)
                    updateSlotText(currentSlot, fileName)
                    appendLog("<OSM> [$currentSlot] Loaded: $fileName")
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvBL = findViewById(R.id.tvBL)
        tvAP = findViewById(R.id.tvAP)
        tvCP = findViewById(R.id.tvCP)
        tvCSC = findViewById(R.id.tvCSC)
        tvUSERDATA = findViewById(R.id.tvUSERDATA)
        tvLogConsole = findViewById(R.id.tvLogConsole)
        tvFlashStage = findViewById(R.id.tvFlashStage)
        tvFlashPercent = findViewById(R.id.tvFlashPercent)
        pbFlashProgress = findViewById(R.id.pbFlashProgress)
        btnStartFlash = findViewById(R.id.btnStartFlash)
        btnReset = findViewById(R.id.btnReset)

        val cbAutoReboot = findViewById<CheckBox>(R.id.cbAutoReboot)
        val cbFResetTime = findViewById<CheckBox>(R.id.cbFResetTime)
        val cbRePartition = findViewById<CheckBox>(R.id.cbRePartition)

        findViewById<Button>(R.id.btnBL).setOnClickListener { openFilePicker("BL") }
        findViewById<Button>(R.id.btnAP).setOnClickListener { openFilePicker("AP") }
        findViewById<Button>(R.id.btnCP).setOnClickListener { openFilePicker("CP") }
        findViewById<Button>(R.id.btnCSC).setOnClickListener { openFilePicker("CSC") }
        findViewById<Button>(R.id.btnUSERDATA).setOnClickListener { openFilePicker("USERDATA") }

        btnReset.setOnClickListener {
            if (isFlashing) return@setOnClickListener
            selectedFiles.clear()
            tvBL.text = "No file selected"
            tvAP.text = "No file selected"
            tvCP.text = "No file selected"
            tvCSC.text = "No file selected"
            tvUSERDATA.text = "No file selected"
            updateProgress(0, "IDLE")
            tvLogConsole.text = "<OSM> All slots cleared.\n<OSM> Ready."
            Toast.makeText(this, "Cleared all slots", Toast.LENGTH_SHORT).show()
        }

        btnStartFlash.setOnClickListener {
            if (isFlashing) return@setOnClickListener
            if (selectedFiles.isEmpty()) {
                appendLog("<ERR> No firmware file selected!")
                Toast.makeText(this, "Select at least one file (BL/AP/CP/CSC)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            isFlashing = true
            btnStartFlash.isEnabled = false
            btnReset.isEnabled = false

            appendLog("<ID:0/001> Flash sequence started...")
            appendLog("<ID:0/001> AutoReboot=${cbAutoReboot.isChecked}, FResetTime=${cbFResetTime.isChecked}, RePartition=${cbRePartition.isChecked}")

            val slotsList = selectedFiles.entries.map { Pair(it.key, it.value) }
            startSimulatedProgress(slotsList)
        }
    }

    private fun startSimulatedProgress(slotsList: List<Pair<String, Uri>>) {
        var progress = 0
        val runnable = object : Runnable {
            override fun run() {
                if (progress <= 100) {
                    val slotIndex = ((progress * slotsList.size) / 101).coerceAtMost(slotsList.size - 1)
                    val current = slotsList[slotIndex]
                    val fileName = getFileName(current.second)

                    val stageText = when {
                        progress < 100 -> "FLASHING ${current.first}: $fileName"
                        else -> "PASS!"
                    }
                    updateProgress(progress, stageText)

                    if (progress == 0 || progress == 25 || progress == 50 || progress == 75) {
                        appendLog("<ID:0/001> Writing ${current.first} ($progress%)...")
                    } else if (progress == 100) {
                        appendLog("<OSM> All threads completed. (PASS 1 / FAIL 0)")
                        isFlashing = false
                        btnStartFlash.isEnabled = true
                        btnReset.isEnabled = true
                        Toast.makeText(this@MainActivity, "Flash Complete: 100%", Toast.LENGTH_SHORT).show()
                        return
                    }

                    progress += 5
                    handler.postDelayed(this, 180)
                }
            }
        }
        handler.post(runnable)
    }

    private fun updateProgress(percent: Int, stage: String) {
        pbFlashProgress.progress = percent
        tvFlashPercent.text = "$percent%"
        tvFlashStage.text = stage
    }

    private fun openFilePicker(slot: String) {
        currentSlot = slot
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        filePickerLauncher.launch(intent)
    }

    private fun updateSlotText(slot: String, name: String) {
        when (slot) {
            "BL" -> tvBL.text = name
            "AP" -> tvAP.text = name
            "CP" -> tvCP.text = name
            "CSC" -> tvCSC.text = name
            "USERDATA" -> tvUSERDATA.text = name
        }
    }

    private fun getFileName(uri: Uri): String {
        var name = "unknown_file"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index)
            }
        }
        return name
    }

    private fun appendLog(line: String) {
        tvLogConsole.append("\n$line")
    }
}
