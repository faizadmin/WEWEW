package com.smsreader.telegram

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.smsreader.telegram.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val allGranted = permissions.values.all { it }
            if (allGranted) {
                Toast.makeText(this, "✅ All permissions granted!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "⚠️ SMS / Internet permissions needed", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = getSharedPreferences("sms_bot_prefs", Context.MODE_PRIVATE)
        val savedToken = prefs.getString("bot_token", "8282452395:AAGbsMj_bi07u337iE2ACd6-QQbDM65lfbo") ?: "8282452395:AAGbsMj_bi07u337iE2ACd6-QQbDM65lfbo"
        val savedChatId = prefs.getString("chat_id", "1882918444") ?: "1882918444"

        binding.etBotToken.setText(savedToken)
        binding.etChatId.setText(savedChatId)
        updateStatus(savedToken, savedChatId)
        loadDebugLogs()

        // ---- Save Button ----
        binding.btnSave.setOnClickListener {
            val token = binding.etBotToken.text.toString().trim()
            val chatId = binding.etChatId.text.toString().trim()

            if (token.isBlank() || chatId.isBlank()) {
                Toast.makeText(this, "Bot Token aur Chat ID dono daalo!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.edit().putString("bot_token", token).putString("chat_id", chatId).apply()
            updateStatus(token, chatId)
            Toast.makeText(this, "✅ Saved! Incoming SMS Telegram pe forward honge.", Toast.LENGTH_SHORT).show()
            requestPermissions()
        }

        // ---- Test Button ----
        binding.btnTest.setOnClickListener {
            val testIntent = Intent(this, SmsForwarderService::class.java).apply {
                putExtra(SmsReceiver.EXTRA_SENDER, "TEST")
                putExtra(SmsReceiver.EXTRA_MESSAGE, "Test message from SMS → Telegram app")
                putExtra("is_test", true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(testIntent)
            } else {
                startService(testIntent)
            }
            Toast.makeText(this, "🧪 Test message send kar rahe hain... Bot check karo!", Toast.LENGTH_LONG).show()

            // Refresh logs after 2 seconds
            binding.root.postDelayed({ loadDebugLogs() }, 2500)
        }

        // ---- Refresh Logs Button ----
        binding.btnRefreshLogs.setOnClickListener {
            loadDebugLogs()
            Toast.makeText(this, "🔄 Logs refreshed", Toast.LENGTH_SHORT).show()
        }

        if (savedToken.isNotBlank() && savedChatId.isNotBlank()) {
            requestPermissions()
        }
    }

    override fun onResume() {
        super.onResume()
        loadDebugLogs()
    }

    private fun loadDebugLogs() {
        val logPrefs = getSharedPreferences("sms_log_prefs", Context.MODE_PRIVATE)
        val raw = logPrefs.getString("debug_logs", "[]") ?: "[]"

        val logs = raw
            .removePrefix("[")
            .removeSuffix("]")
            .split("|||")
            .filter { it.isNotBlank() }

        if (logs.isEmpty()) {
            binding.tvDebugLogs.text = "No logs yet. Send yourself an SMS or tap 'Test Forward' below."
        } else {
            binding.tvDebugLogs.text = logs.joinToString("\n")
        }
    }

    private fun updateStatus(token: String, chatId: String) {
        binding.tvStatus.text = if (token.isNotBlank() && chatId.isNotBlank()) {
            "🟢 ACTIVE — SMS Telegram pe forward ho rahe hain"
        } else {
            "🔴 SETUP REQUIRED — Bot Token aur Chat ID daalo"
        }
    }

    private fun requestPermissions() {
        val perms = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) perms.add(Manifest.permission.RECEIVE_SMS)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) perms.add(Manifest.permission.READ_SMS)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (perms.isNotEmpty()) {
            requestPermissionLauncher.launch(perms.toTypedArray())
        }
    }
}
