package com.example.smsforwarder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import android.util.Log

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val prefs = context.getSharedPreferences("sms_forward_prefs", Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("enabled", false)
        if (!isEnabled) return

        val sourceNumbers = parseItems(prefs.getString("source_numbers", "") ?: "")
            .map { normalizeNumber(it) }
            .filter { it.isNotEmpty() }

        val keywords = parseItems(prefs.getString("keywords", "") ?: "")

        val targetNumbers = parseItems(prefs.getString("target_numbers", "") ?: "")
            .map { normalizeNumber(it) }
            .filter { it.isNotEmpty() }

        if (targetNumbers.isEmpty() || (sourceNumbers.isEmpty() && keywords.isEmpty())) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val groupedBodies = mutableMapOf<String, StringBuilder>()
        for (sms in messages) {
            val sender = normalizeNumber(sms.displayOriginatingAddress ?: "")
            val body = sms.messageBody ?: ""
            groupedBodies.getOrPut(sender) { StringBuilder() }.append(body)
        }

        for ((sender, bodyBuilder) in groupedBodies) {
            val bodyText = bodyBuilder.toString()

            val numberMatched = sourceNumbers.isEmpty() || sourceNumbers.contains(sender)
            val keywordMatched = keywords.isEmpty() || keywords.any { keyword ->
                bodyText.contains(keyword, ignoreCase = true)
            }

            if (numberMatched && keywordMatched) {
                val forwardText = "[자동전달: $sender]\n$bodyText"
                for (target in targetNumbers) {
                    if (target != sender) {
                        sendSms(context, target, forwardText)
                    }
                }
            }
        }
    }

    private fun sendSms(context: Context, destination: String, text: String) {
        try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            } ?: return

            val parts = smsManager.divideMessage(text)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(destination, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(destination, null, text, null, null)
            }
        } catch (e: Exception) {
            Log.e("SmsReceiver", "문자 전달 실패", e)
        }
    }

    private fun parseItems(raw: String): List<String> {
        return raw.split(",", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun normalizeNumber(number: String): String {
        val digits = number.replace(Regex("[^0-9]"), "")
        return when {
            digits.startsWith("820") -> digits.removePrefix("82")
            digits.startsWith("82") && digits.length >= 10 -> "0" + digits.removePrefix("82")
            else -> digits
        }
    }
}
