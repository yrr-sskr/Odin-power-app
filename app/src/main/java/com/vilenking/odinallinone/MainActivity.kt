package com.vilenking.odinallinone

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.CheckBox
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val ACTION_USB_PERMISSION = "com.vilenking.odinallinone.USB_PERMISSION"
    private val SAMSUNG_VENDOR_ID = 0x04E8 // 1256

    private var currentSlot: String = ""
    private var isFlashing = false
    private var connectedDevice: UsbDevice? = null

    private lateinit var usbManager: UsbManager
    private lateinit var tvDeviceStatus: TextView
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

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    if (granted && device != null) {
                        connectedDevice = device
                        tvDeviceStatus.text = "Status: ADDED! (Samsung ${device.productId})"
                        appendLog("<ID:0/001> Added!! (VID:${device.vendorId} PID:${device.productId})")
                    } else {
                        appendLog("<ERR> USB permission denied.")
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    scanUsbDevices()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    connectedDevice = null
                    tvDeviceStatus.text = "Status: Waiting for Download Mode (OTG)..."
                    appendLog("<ID:0/001> Removed!!")
                }
            }
        }
    }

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

        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager

        tvDeviceStatus = findViewById(R.id.tvDeviceStatus)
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
            scanUsbDevices()
        }

        btnStartFlash.setOnClickListener {
            if (isFlashing) return@setOnClickListener
            if (selectedFiles.isEmpty()) {
                appendLog("<ERR> No firmware file selected!")
                Toast.makeText(this, "Select at least one file (BL/AP/CP/CSC)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (connectedDevice == null) {
                scanUsbDevices()
                appendLog("<ERR> No Samsung device detected on OTG!")
                Toast.makeText(this, "Connect Samsung phone in Download Mode via OTG", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            startRealFlash(cbAutoReboot.isChecked)
        }

        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(usbReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(usbReceiver, filter)
        }

        scanUsbDevices()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {}
    }

    private fun scanUsbDevices() {
        val deviceList = usbManager.deviceList
        val samsungDevice = deviceList.values.firstOrNull { it.vendorId == SAMSUNG_VENDOR_ID }
        if (samsungDevice != null) {
            if (usbManager.hasPermission(samsungDevice)) {
                connectedDevice = samsungDevice
                tvDeviceStatus.text = "Status: ADDED! (Samsung PID:${samsungDevice.productId})"
                appendLog("<ID:0/001> Added!! (Samsung Download Mode Ready)")
            } else {
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val permissionIntent = PendingIntent.getBroadcast(this, 0, Intent(ACTION_USB_PERMISSION), flags)
                usbManager.requestPermission(samsungDevice, permissionIntent)
                appendLog("<OSM> Requesting USB OTG permission...")
            }
        } else {
            connectedDevice = null
            tvDeviceStatus.text = "Status: Waiting for Download Mode (OTG)..."
        }
    }

    private fun startRealFlash(autoReboot: Boolean) {
        isFlashing = true
        btnStartFlash.isEnabled = false
        btnReset.isEnabled = false
        updateProgress(5, "CHECKING HEIMDALL ENGINE...")
        appendLog("<ID:0/001> Checking heimdall / root bridge...")

        thread {
            try {
                // Check if heimdall exists in system/termux/su environment
                val checkCmd = arrayOf("su", "-c", "which heimdall || [ -f /data/data/com.termux/files/usr/bin/heimdall ] && echo FOUND")
                val checkProc = Runtime.getRuntime().exec(checkCmd)
                val checkOut = BufferedReader(InputStreamReader(checkProc.inputStream)).readText().trim()
                checkProc.waitFor()

                if (checkOut.isEmpty()) {
                    runOnUiThread {
                        appendLog("<ERR> 'heimdall' binary not found!")
                        appendLog("<OSM> Fix: Termux mein 'pkg install heimdall' chalao ya binary ko app mein bundle karo.")
                        updateProgress(0, "MISSING BINARY")
                        isFlashing = false
                        btnStartFlash.isEnabled = true
                        btnReset.isEnabled = true
                    }
                    return@thread
                }

                runOnUiThread {
                    updateProgress(15, "HEIMDALL DETECTED")
                    appendLog("<ID:0/001> Heimdall found! Checking target device...")
                }

                // Real Heimdall handshake (detect)
                val detectCmd = arrayOf("su", "-c", "heimdall detect")
                val detectProc = Runtime.getRuntime().exec(detectCmd)
                val detectOut = BufferedReader(InputStreamReader(detectProc.inputStream)).readText().trim()
                val detectErr = BufferedReader(InputStreamReader(detectProc.errorStream)).readText().trim()
                val exitCode = detectProc.waitFor()

                runOnUiThread {
                    if (exitCode == 0) {
                        updateProgress(30, "DEVICE HANDSHAKE OK")
                        appendLog("<ID:0/001> $detectOut")
                        appendLog("<OSM> Handshake successful! AutoReboot=$autoReboot")
                        appendLog("<OSM> Ab .tar.md5 extract karke exact partition (.img) command ready hai.")
                    } else {
                        updateProgress(0, "HANDSHAKE FAILED")
                        appendLog("<ERR> heimdall detect failed: $detectErr $detectOut")
                    }
                    isFlashing = false
                    btnStartFlash.isEnabled = true
                    btnReset.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    appendLog("<ERR> Execution error: ${e.message}")
                    updateProgress(0, "ERROR")
                    isFlashing = false
                    btnStartFlash.isEnabled = true
                    btnReset.isEnabled = true
                }
            }
        }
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
