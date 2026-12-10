package com.paperscreen.browser

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DigestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        val sender = prefs.getString(MainActivity.KEY_SMTP_USER, "")?.trim() ?: ""
        val appPass = prefs.getString(MainActivity.KEY_SMTP_PASS, "")?.trim() ?: ""
        val childName = prefs.getString(MainActivity.KEY_CHILD_NAME, "")?.trim() ?: ""
        val recipientsRaw = prefs.getString(MainActivity.KEY_RECIPIENTS, MainActivity.DEFAULT_RECIPIENTS) ?: MainActivity.DEFAULT_RECIPIENTS
        val recipients = recipientsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }

        if (sender.isEmpty() || appPass.isEmpty() || recipients.isEmpty()) return

        val historyArr = JSONArray(prefs.getString(MainActivity.KEY_HISTORY, "[]") ?: "[]")
        val searchArr = JSONArray(prefs.getString(MainActivity.KEY_SEARCHES, "[]") ?: "[]")
        if (historyArr.length() == 0 && searchArr.length() == 0) return

        val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(Date())
        val nameTag = if (childName.isNotEmpty()) "$childName - " else ""
        val subject = "PaperScreen Gün Sonu Raporu - ${nameTag}$dateStr"
        val body = MainActivity.buildSmartReport(dateStr, childName, historyArr, searchArr)

        val pendingResult = goAsync()
        Thread {
            try {
                val res = SmtpSender.sendGmailSsl(
                    senderEmail = sender,
                    appPassword = appPass,
                    recipients = recipients,
                    subject = subject,
                    body = body
                )
                if (res.isSuccess) {
                    prefs.edit()
                        .putString(MainActivity.KEY_HISTORY, "[]")
                        .putString(MainActivity.KEY_SEARCHES, "[]")
                        .apply()
                }
            } finally {
                MainActivity.scheduleDailyDigest(context)
                pendingResult.finish()
            }
        }.start()
    }
}
