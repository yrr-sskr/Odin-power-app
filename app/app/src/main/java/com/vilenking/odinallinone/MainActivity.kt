package com.vilenking.odinallinone

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

data class OdinTool(
    val title: String,
    val badge: String,
    val category: String,
    val description: String,
    val url: String
)

class MainActivity : AppCompatActivity() {

    private val allTools = listOf(
        // Windows Official & Patched
        OdinTool("Odin v3.14.4", "LATEST", "Windows", "Android 10–16+ / One UI stable official Windows build", "https://odindownload.com/"),
        OdinTool("Odin v3.14.1", "STABLE", "Windows", "One UI 2.0+ aur Galaxy S20 / Note 20 series", "https://odindownload.com/"),
        OdinTool("Odin v3.13.3", "LZ4", "Windows", "Android Pie (9.0) aur LZ4 compression support", "https://odindownload.com/"),
        OdinTool("Odin v3.13.1_3B Patched", "PATCHED", "Windows", "SHA256 bypass — Cross-region aur custom ROM flashing", "https://xdaforums.com/t/patched-odin-3-13-1.3762572/"),
        OdinTool("Odin v3.12.7 / v3.12.5", "LEGACY", "Windows", "Galaxy S7, S8, Note 8 devices ke liye", "https://odindownload.com/"),
        OdinTool("Odin v3.11.1 / v3.10.7", "LEGACY", "Windows", "Android 5.0–6.0 (S5, S6, Note 4, Note 5)", "https://odindownload.com/"),
        OdinTool("Odin v3.09 / v3.07", "OLD", "Windows", "Android KitKat / JellyBean (S3, S4, Note 2/3)", "https://odindownload.com/"),
        OdinTool("Odin v1.85 / v1.83", "CLASSIC", "Windows", "Classic Galaxy S1 / S2 TouchWiz era build", "https://odindownload.com/"),

        // Linux, CLI & Cross-Platform Open Source
        OdinTool("Samsung Odin4 (Linux Official)", "CLI", "Linux/CLI", "GitHub: Adrilaw/OdinV4 — Official Linux binary guide", "https://github.com/Adrilaw/OdinV4"),
        OdinTool("Llucs/odin4 (Modern C++)", "OPEN-SRC", "Linux/CLI", "Native ARM64/x86_64 Thor protocol + PIT check", "https://github.com/Llucs/odin4"),
        OdinTool("Heimdall", "MULTI-OS", "Linux/CLI", "Windows / Linux / macOS open-source flasher", "https://github.com/Benjamin-Dobell/Heimdall"),
        OdinTool("Thor (.NET / C#)", "MODERN", "Linux/CLI", "GitHub: Samsung-Loki/Thor — Cross-platform flasher", "https://github.com/Samsung-Loki/Thor"),

        // Web, Android APK & Firmware Downloaders
        OdinTool("OdinWeb (WebUSB)", "NO-INSTALL", "Web/APK", "Browser (Chrome/Edge) se direct flash (odin.pm)", "https://odin.pm/"),
        OdinTool("Bifrost / SamloaderKotlin", "APK", "Web/APK", "Direct Samsung FUS server se latest firmware download", "https://github.com/zacharee/SamloaderKotlin"),
        OdinTool("FirmPulse (Android)", "BETA", "Web/APK", "Samsung test aur beta firmware tracker app", "https://github.com/haroon-ai1/FirmPulse"),

        // Essential Drivers & Official Links
        OdinTool("Samsung USB Driver", "REQUIRED", "Drivers", "Official Windows USB driver (COM port detect karne ke liye)", "https://developer.samsung.com/android-usb-driver")
    )

    private lateinit var listContainer: LinearLayout
    private var currentCategory = "All"
    private var currentQuery = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D1117"))
            setPadding(36, 48, 36, 24)
        }

        // Top Header + Branding
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val title = TextView(this).apply {
            text = "⚡ Odin Hub Pro"
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }

        val subtitle = TextView(this).apply {
            text = "All Versions • Open-Source • by SuperUser (King)"
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
        }

        titleCol.addView(title)
        titleCol.addView(subtitle)

        val shareBtn = Button(this).apply {
            text = "Share"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = roundedBg("#238636", 16f)
            setOnClickListener { shareApp() }
        }

        headerRow.addView(titleCol)
        headerRow.addView(shareBtn)
        root.addView(headerRow)

        // Pro Tools Bar (Binary Checker + Error Fixer)
        val proBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 28, 0, 16)
        }

        val bitBtn = Button(this).apply {
            text = "🔍 Bit/SWREV Checker"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = roundedBg("#1F6FEB", 16f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 12
            }
            setOnClickListener { showBinaryCheckerDialog() }
        }

        val errorBtn = Button(this).apply {
            text = "🛠 Odin Error Fixer"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = roundedBg("#8957E5", 16f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showErrorFixerDialog() }
        }

        proBar.addView(bitBtn)
        proBar.addView(errorBtn)
        root.addView(proBar)

        // Search Bar
        val searchBox = EditText(this).apply {
            hint = "Search Odin v3.14, Linux, Heimdall, Patched..."
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(28, 22, 28, 22)
            background = roundedBg("#161B22", 16f, "#30363D")
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    currentQuery = s?.toString()?.trim()?.lowercase() ?: ""
                    renderTools()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        root.addView(searchBox, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 20 })

        // Category Filter Chips
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 16)
        }
        val categories = listOf("All", "Windows", "Linux/CLI", "Web/APK", "Drivers")
        for (cat in categories) {
            val chip = Button(this).apply {
                text = cat
                textSize = 11f
                setTextColor(Color.WHITE)
                background = roundedBg(if (cat == currentCategory) "#1F6FEB" else "#21262D", 20f)
                setOnClickListener {
                    currentCategory = cat
                    for (i in 0 until chipRow.childCount) {
                        val b = chipRow.getChildAt(i) as Button
                        b.background = roundedBg(if (b.text == currentCategory) "#1F6FEB" else "#21262D", 20f)
                    }
                    renderTools()
                }
            }
            chipRow.addView(chip, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, 96
            ).apply { marginEnd = 12 })
        }
        chipScroll.addView(chipRow)
        root.addView(chipScroll)

        // Scrollable Tool Cards
        val scroll = ScrollView(this)
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 40)
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        setContentView(root)
        renderTools()
    }

    private fun renderTools() {
        listContainer.removeAllViews()
        val filtered = allTools.filter { tool ->
            val matchCat = currentCategory == "All" || tool.category == currentCategory
            val matchQuery = currentQuery.isEmpty() ||
                tool.title.lowercase().contains(currentQuery) ||
                tool.description.lowercase().contains(currentQuery) ||
                tool.badge.lowercase().contains(currentQuery)
            matchCat && matchQuery
        }

        if (filtered.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Koi tool nahi mila. Doosra keyword try karein."
                setTextColor(Color.parseColor("#8B949E"))
                gravity = Gravity.CENTER
                setPadding(0, 60, 0, 0)
            }
            listContainer.addView(empty)
            return
        }

        for (tool in filtered) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(32, 26, 32, 26)
                background = roundedBg("#161B22", 20f, "#30363D")
                setOnClickListener {
                    Toast.makeText(this@MainActivity, "Opening ${tool.title}...", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tool.url)))
                }
            }

            val topLine = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val titleTv = TextView(this).apply {
                text = tool.title
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#58A6FF"))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val badgeTv = TextView(this).apply {
                text = tool.badge
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(16, 6, 16, 6)
                background = roundedBg("#238636", 12f)
            }

            topLine.addView(titleTv)
            topLine.addView(badgeTv)

            val descTv = TextView(this).apply {
                text = tool.description
                textSize = 13f
                setTextColor(Color.parseColor("#C9D1D9"))
                setPadding(0, 10, 0, 0)
            }

            card.addView(topLine)
            card.addView(descTv)

            listContainer.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 })
        }
    }

    private fun showBinaryCheckerDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }
        val phoneBitInput = EditText(this).apply {
            hint = "Phone RP SWREV number (e.g. 5 for B5/K5/S5)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        val fwBitInput = EditText(this).apply {
            hint = "Firmware Binary number (e.g. 5 for U5/S5)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        layout.addView(phoneBitInput)
        layout.addView(fwBitInput)

        AlertDialog.Builder(this)
            .setTitle("RP SWREV / Binary Safety Check")
            .setMessage("Download Mode mein B/K/S ke aage wala number aur Firmware ka U/S bit number daalein:")
            .setView(layout)
            .setPositiveButton("Check") { _, _ ->
                val p = phoneBitInput.text.toString().toIntOrNull()
                val f = fwBitInput.text.toString().toIntOrNull()
                val msg = when {
                    p == null || f == null -> "Dono fields mein sahi number daalein."
                    f >= p -> "✅ SAFE: Firmware (Bit $f) phone (Bit $p) par flash ho jayega!"
                    else -> "❌ BLOCKED: Downgrade mana hai! Odin 'SW REV. CHECK FAIL' dega. Kam se kam Bit $p ya usse upar ka firmware use karein."
                }
                AlertDialog.Builder(this).setTitle("Result").setMessage(msg).setPositiveButton("OK", null).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showErrorFixerDialog() {
        val errors = """
• SW REV. CHECK FAIL (Fused/Device):
  Aap purane Binary/Bit ka firmware flash kar rahe ho. Phone ke Download Mode mein RP SWREV (jaise B5) dekhein aur U5/S5 ya usse bada firmware download karein.

• FAIL! (Auth) / SHA256 is invalid:
  Cross-region ya modified firmware hai. Odin v3.13.1_3B Patched use karein.

• SetupConnection stuck:
  USB cable/port change karein (PC ke back USB port use karein) aur Samsung USB Drivers reinstall karein.

• Complete(Write) operation failed:
  Battery low hai, file corrupt hai, ya PIT partition mismatch hai. Dobara fresh firmware download karein.

• KG STATUS: PRENORMAL (00):
  Custom ROM/TWRP flash block hoga. Pehle official stock firmware flash karke Wi-Fi se connect karein taaki KG NORMAL ho jaye.
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("🛠 Odin Error Code Doctor")
            .setMessage(errors)
            .setPositiveButton("Got it", null)
            .show()
    }

    private fun shareApp() {
        val shareText = "⚡ Odin Hub Pro (All Samsung Odin Versions + Linux Odin4 + Heimdall + Bit Checker + Error Fixer) — by SuperUser (King)\nGitHub: https://github.com/vilenking38-star/OdinAllInOne-APK"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, "Share Odin Hub Pro"))
    }

    private fun roundedBg(hex: String, radius: Float, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(hex))
            cornerRadius = radius
            if (strokeHex != null) setStroke(2, Color.parseColor(strokeHex))
        }
    }
}
