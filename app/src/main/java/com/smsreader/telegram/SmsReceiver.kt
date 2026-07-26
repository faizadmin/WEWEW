package com.smsreader.telegram

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsMessage
import android.util.Log
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.*

class SmsReceiver : BroadcastReceiver() {

    companion object {
        const val TAG = "SmsReceiver"
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_MESSAGE = "extra_message"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages: Array<SmsMessage> = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        val sms = messages[0]
        val sender = sms.displayOriginatingAddress ?: "Unknown"
        val messageBody = sms.displayMessageBody ?: ""

        Log.d(TAG, "SMS received from: $sender — ${messageBody.take(50)}")

        // --- Debug log ---
        addDebugLog(context, "📩 SMS from $sender: ${messageBody.take(40)}...")

        val forwardIntent = Intent(context, SmsForwarderService::class.java).apply {
            putExtra(EXTRA_SENDER, sender)
            putExtra(EXTRA_MESSAGE, messageBody)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(forwardIntent)
        } else {
            context.startService(forwardIntent)
        }
    }

    private fun addDebugLog(context: Context, message: String) {
        val prefs = context.getSharedPreferences("sms_bot_prefs", Context.MODE_PRIVATE)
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
}
