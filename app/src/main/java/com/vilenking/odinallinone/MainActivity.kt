package com.vilenking.odinallinone

import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Find buttons
        val btnStartLesson = findViewById<Button>(R.id.btnStartLesson)
        val btnPauseLesson = findViewById<Button>(R.id.btnPauseLesson)
        val btnRunDiagnostics = findViewById<Button>(R.id.btnRunDiagnostics)
        val btnSyncData = findViewById<Button>(R.id.btnSyncData)

        // Set listeners
        btnStartLesson.setOnClickListener {
            showToast("Lesson Session Active")
            // Add lesson start logic here
        }

        btnPauseLesson.setOnClickListener {
            showToast("Session Paused")
            // Add session pause logic here
        }

        btnRunDiagnostics.setOnClickListener {
            showToast("Scanning Odin Hub Diagnostics...")
            // Diagnostic logic
        }

        btnSyncData.setOnClickListener {
            showToast("Preferences Synced")
            // Sync logic
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
