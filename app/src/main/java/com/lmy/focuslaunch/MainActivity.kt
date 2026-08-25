package com.lmy.focuslaunch

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    private lateinit var serviceStatus: TextView
    private lateinit var accessibilityButton: Button
    private lateinit var debugLogStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        serviceStatus = findViewById(R.id.serviceStatus)
        accessibilityButton = findViewById(R.id.accessibilityButton)
        accessibilityButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        debugLogStatus = findViewById(R.id.debugLogStatus)
        findViewById<Button>(R.id.copyDebugLogButton).setOnClickListener {
            copyDebugLog()
        }
        findViewById<Button>(R.id.clearDebugLogButton).setOnClickListener {
            DebugLogStore.clear(this)
            refreshDebugLogStatus()
            Toast.makeText(this, R.string.debug_log_cleared, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshServiceStatus()
        refreshDebugLogStatus()
    }

    private fun copyDebugLog() {
        val logs = DebugLogStore.read(this)
        if (logs.isBlank()) {
            Toast.makeText(this, R.string.debug_log_empty, Toast.LENGTH_SHORT).show()
            return
        }

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("FocusLaunch V0.7 调试日志", logs))
        Toast.makeText(this, R.string.debug_log_copied, Toast.LENGTH_SHORT).show()
    }

    private fun refreshDebugLogStatus() {
        val lineCount = DebugLogStore.read(this)
            .lineSequence()
            .count { line -> line.isNotBlank() }
        debugLogStatus.text = getString(R.string.debug_log_line_count, lineCount)
    }

    private fun refreshServiceStatus() {
        val enabled = isAccessibilityServiceEnabled()
        serviceStatus.text = getString(
            if (enabled) R.string.service_status_enabled else R.string.service_status_disabled,
        )
        serviceStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (enabled) R.color.status_enabled else R.color.status_disabled,
            ),
        )
        accessibilityButton.text = getString(
            if (enabled) R.string.manage_accessibility else R.string.open_accessibility_settings,
        )
        accessibilityButton.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(this, R.color.brand_blue),
        )
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = ComponentName(
            this,
            FocusAccessibilityService::class.java,
        ).flattenToString()
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false

        return enabledServices.split(':').any { component ->
            ComponentName.unflattenFromString(component)
                ?.flattenToString()
                ?.equals(expectedComponent, ignoreCase = true) == true
        }
    }
}
