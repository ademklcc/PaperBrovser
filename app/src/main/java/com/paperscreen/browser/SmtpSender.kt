package com.paperscreen.browser

import android.util.Base64
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

object SmtpSender {
    fun sendGmailSsl(
        senderEmail: String,
        appPassword: String,
        recipients: List<String>,
        subject: String,
        body: String
    ): Result<Unit> {
        return try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val socket = factory.createSocket("smtp.gmail.com", 465) as SSLSocket
            socket.soTimeout = 15000
            socket.use { s ->
                val reader = BufferedReader(InputStreamReader(s.inputStream, StandardCharsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(s.outputStream, StandardCharsets.UTF_8))

                fun readResp(): String {
                    var line: String?
                    val sb = StringBuilder()
                    while (reader.readLine().also { line = it } != null) {
                        sb.append(line).append("\n")
                        if (line!!.length >= 4 && line!![3] == ' ') break
                    }
                    return sb.toString()
                }

                fun sendCmd(cmd: String): String {
                    writer.write(cmd + "\r\n")
                    writer.flush()
                    return readResp()
                }

                readResp() // 220 greeting
                sendCmd("EHLO paperscreen.local")
                val authResp = sendCmd("AUTH LOGIN")
                if (!authResp.startsWith("334")) throw Exception("AUTH failed: $authResp")

                val userB64 = Base64.encodeToString(senderEmail.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                val passB64 = Base64.encodeToString(appPassword.replace(" ", "").toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)

                val uResp = sendCmd(userB64)
                if (!uResp.startsWith("334")) throw Exception("User rejected: $uResp")
                val pResp = sendCmd(passB64)
                if (!pResp.startsWith("235")) throw Exception("Password rejected: $pResp")

                sendCmd("MAIL FROM:<$senderEmail>")
                recipients.forEach { rcpt ->
                    if (rcpt.isNotBlank()) sendCmd("RCPT TO:<${rcpt.trim()}>")
                }
                val dataResp = sendCmd("DATA")
                if (!dataResp.startsWith("354")) throw Exception("DATA rejected: $dataResp")

                val encodedSubj = "=?UTF-8?B?" + Base64.encodeToString(subject.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP) + "?="
                val msg = buildString {
                    append("From: PaperScreen Browser <$senderEmail>\r\n")
                    append("To: ${recipients.joinToString(", ")}\r\n")
                    append("Subject: $encodedSubj\r\n")
                    append("MIME-Version: 1.0\r\n")
                    append("Content-Type: text/plain; charset=UTF-8\r\n")
                    append("\r\n")
                    append(body.replace("\n", "\r\n"))
                    append("\r\n.")
                }
                val endResp = sendCmd(msg)
                if (!endResp.startsWith("250")) throw Exception("Send failed: $endResp")
                sendCmd("QUIT")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
