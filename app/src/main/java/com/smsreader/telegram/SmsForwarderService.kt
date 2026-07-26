package com.smsreader.telegram

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import okhttp3.*
import org.json.JSONArray
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class SmsForwarderService : Service() {

    companion object {
        const val TAG = "SmsForwarderService"
        const val CHANNEL_ID = "sms_forwarder_channel"
        const val NOTIFICATION_ID = 2001
    }

    private val client = OkHttpClient()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification("SMS forwarder running...")
        startForeground(NOTIFICATION_ID, notification)

        intent?.let {
            val sender = it.getStringExtra(SmsReceiver.EXTRA_SENDER) ?: "Unknown"
            val message = it.getStringExtra(SmsReceiver.EXTRA_MESSAGE) ?: ""
            forwardToTelegram(sender, message)
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun forwardToTelegram(sender: String, message: String) {
        val prefs = getSharedPreferences("sms_bot_prefs", Context.MODE_PRIVATE)
        val botToken = prefs.getString("bot_token", "8282452395:AAGbsMj_bi07u337iE2ACd6-QQbDM65lfbo") ?: "8282452395:AAGbsMj_bi07u337iE2ACd6-QQbDM65lfbo"
        val chatId = prefs.getString("chat_id", "1882918444") ?: "1882918444"

        if (botToken.isBlank() || chatId.isBlank()) {
            Log.w(TAG, "Bot token or chat ID not configured")
            addDebugLog("❌ Config missing — Bot Token/Chat ID not set")
            updateNotification("❌ Not configured — open app and set Bot Token & Chat ID")
            stopSelf()
            return
        }

        val text = buildString {
            appendLine("📩 *New SMS*")
            appendLine()
            appendLine("📱 *From:* `$sender`")
            appendLine()
            appendLine("💬 *Message:*")
            appendLine(message)
        }

        addDebugLog("🚀 Sending to Telegram bot...")

        val url = "https://api.telegram.org/bot$botToken/sendMessage"
        val requestBody = FormBody.Builder()
            .add("chat_id", chatId)
            .add("text", text)
            .add("parse_mode", "Markdown")
            .build()

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "Telegram API call failed: ${e.message}")
                addDebugLog("❌ Network FAIL: ${e.message?.take(50)}")
                updateNotification("❌ Failed: ${e.message?.take(40)}")
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                Log.d(TAG, "Telegram response: $body")

                if (response.isSuccessful) {
                    addDebugLog("✅ Forwarded to Telegram OK!")
                    updateNotification("✅ Forwarded: $sender — ${message.take(40)}...")
                } else {
                    addDebugLog("❌ Telegram HTTP ${response.code}: ${body.take(50)}")
                    Log.e(TAG, "Telegram error: ${response.code} — $body")
                    updateNotification("❌ Error ${response.code}: ${body.take(60)}")
                }
                response.close()
            }
        })
    }

    private fun addDebugLog(message: String) {
        val prefs = getSharedPreferences("sms_bot_prefs", Context.MODE_PRIVATE)
        val logsJson = prefs.getString("debug_logs", "[]") ?: "[]"
        val arr = JSONArray(logsJson)

        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val entry = JSONArray().apply {
            put(sdf.format(Date()))
            put(message)
        }
        arr.put(entry)
        while (arr.length() > 50) arr.remove(0)
        prefs.edit().putString("debug_logs", arr.toString()).apply()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SMS Forwarder",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "SMS to Telegram forwarding service"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("📩 SMS → Telegram")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val notif = buildNotification(text)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notif)
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
