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
import java.io.File
import java.io.FileOutputStream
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
                        tvDeviceStatus.text = "Status: ADDED! (Samsung PID:${device.productId})"
                        appendLog("<ID:0/001> Added!! (VID:${device.vendorId} PID:${device.productId})")
                    } else {
                        appendLog("<ERR> USB permission denied.")
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> scanUsbDevices()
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
        updateProgress(5, "PREPARING WORKSPACE...")
        appendLog("<ID:0/001> Initializing real flash engine...")

        thread {
            val workDir = File(cacheDir, "odin_flash")
            try {
                if (workDir.exists()) workDir.deleteRecursively()
                workDir.mkdirs()

                // 1. Locate heimdall binary
                val findBinCmd = arrayOf("su", "-c", "command -v heimdall || ls /data/data/com.termux/files/usr/bin/heimdall 2>/dev/null")
                val binProc = Runtime.getRuntime().exec(findBinCmd)
                val heimdallPath = BufferedReader(InputStreamReader(binProc.inputStream)).readText().trim().lines().firstOrNull().orEmpty()
                binProc.waitFor()

                if (heimdallPath.isEmpty()) {
                    failFlash("<ERR> 'heimdall' not found! Run: pkg install heimdall in Termux.")
                    return@thread
                }

                // 2. Copy and extract selected files
                val partitionArgs = mutableListOf<String>()
                var idx = 0
                val total = selectedFiles.size
                for ((slot, uri) in selectedFiles) {
                    idx++
                    val fileName = getFileName(uri)
                    runOnUiThread {
                        updateProgress(10 + (idx * 25 / total), "EXTRACTING $slot...")
                        appendLog("<OSM> [$slot] Copying $fileName...")
                    }

                    val targetFile = File(workDir, fileName)
                    contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(targetFile).use { output ->
                            input.copyTo(output)
                        }
                    }

                    if (fileName.endsWith(".tar", true) || fileName.endsWith(".tar.md5", true)) {
                        val extractDir = File(workDir, slot)
                        extractDir.mkdirs()
                        val tarCmd = arrayOf("su", "-c", "tar -xf \"${targetFile.absolutePath}\" -C \"${extractDir.absolutePath}\"")
                        val tarProc = Runtime.getRuntime().exec(tarCmd)
                        tarProc.waitFor()

                        extractDir.listFiles()?.forEach { extracted ->
                            val extName = extracted.name.lowercase()
                            if (extName.endsWith(".img") || extName.endsWith(".bin")) {
                                val partName = mapFileToPartition(extracted.name)
                                if (partName != null) {
                                    partitionArgs.add("--$partName")
                                    partitionArgs.add("\"${extracted.absolutePath}\"")
                                    runOnUiThread { appendLog("<OSM> Mapped ${extracted.name} -> $partName") }
                                }
                            }
                        }
                    } else if (fileName.endsWith(".img", true) || fileName.endsWith(".bin", true)) {
                        val partName = mapFileToPartition(fileName)
                        if (partName != null) {
                            partitionArgs.add("--$partName")
                            partitionArgs.add("\"${targetFile.absolutePath}\"")
                        }
                    }
                }

                if (partitionArgs.isEmpty()) {
                    failFlash("<ERR> No flashable .img/.bin partitions found in selected files.")
                    return@thread
                }

                // 3. Build and execute real heimdall flash command
                val noRebootFlag = if (autoReboot) "" else "--no-reboot"
                val flashCmdStr = "$heimdallPath flash ${partitionArgs.joinToString(" ")} $noRebootFlag".trim()

                runOnUiThread {
                    updateProgress(45, "FLASHING VIA HEIMDALL...")
                    appendLog("<ID:0/001> Running: $flashCmdStr")
                }

                val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", flashCmdStr))
                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                val errReader = BufferedReader(InputStreamReader(proc.errorStream))

                var currentPercent = 45
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val outLine = line ?: continue
                    val match = Regex("(\\d{1,3})%").find(outLine)
                    if (match != null) {
                        val pct = match.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: currentPercent
                        currentPercent = pct
                    } else if (currentPercent < 95) {
                        currentPercent += 2
                    }
                    runOnUiThread {
                        updateProgress(currentPercent, "FLASHING...")
                        appendLog("<ID:0/001> $outLine")
                    }
                }

                var errLine: String?
                while (errReader.readLine().also { errLine = it } != null) {
                    val eOut = errLine ?: continue
                    runOnUiThread { appendLog("<ERR> $eOut") }
                }

                val exitCode = proc.waitFor()
                workDir.deleteRecursively()

                runOnUiThread {
                    if (exitCode == 0) {
                        updateProgress(100, "PASS!")
                        appendLog("<OSM> All threads completed. (PASS 1 / FAIL 0)")
                        Toast.makeText(this@MainActivity, "Flash PASS (100%)", Toast.LENGTH_LONG).show()
                    } else {
                        updateProgress(0, "FAIL (code $exitCode)")
                        appendLog("<OSM> All threads completed. (PASS 0 / FAIL 1)")
                    }
                    isFlashing = false
                    btnStartFlash.isEnabled = true
                    btnReset.isEnabled = true
                }
            } catch (e: Exception) {
                workDir.deleteRecursively()
                failFlash("<ERR> Flash exception: ${e.message}")
            }
        }
    }

    private fun mapFileToPartition(fileName: String): String? {
        val clean = fileName.lowercase()
            .removeSuffix(".lz4")
            .removeSuffix(".img")
            .removeSuffix(".bin")
        return when {
            clean == "boot" -> "BOOT"
            clean == "recovery" -> "RECOVERY"
            clean == "system" -> "SYSTEM"
            clean == "super" -> "SUPER"
            clean == "vendor" -> "VENDOR"
            clean == "userdata" -> "USERDATA"
            clean == "cache" -> "CACHE"
            clean == "dtbo" -> "DTBO"
            clean == "vbmeta" -> "VBMETA"
            clean == "modem" -> "RADIO"
            clean == "sboot" -> "BOOTLOADER"
            clean == "param" -> "PARAM"
            else -> null
        }
    }

    private fun failFlash(message: String) {
        runOnUiThread {
            appendLog(message)
            updateProgress(0, "FAILED")
            isFlashing = false
            btnStartFlash.isEnabled = true
            btnReset.isEnabled = true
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
