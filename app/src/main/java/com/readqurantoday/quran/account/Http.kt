package com.readqurantoday.quran.account

import java.net.HttpURLConnection
import java.net.URL

/** A reply: its status, and its body as text (empty when the server sent none or could not be reached). */
data class Reply(val status: Int, val body: String) {
    val ok get() = status in 200..299
}

/** One request, on the calling thread; a network failure is status 0. */
fun request(url: String, method: String = "GET", body: String? = null, headers: Map<String, String> = emptyMap()): Reply {
    val c = URL(url).openConnection() as HttpURLConnection
    return try {
        c.requestMethod = method
        c.connectTimeout = 15_000
        c.readTimeout = 15_000
        c.setRequestProperty("Accept", "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val status = c.responseCode
        val stream = if (status in 200..299) c.inputStream else c.errorStream
        Reply(status, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
    } catch (_: Exception) {
        Reply(0, "")
    } finally {
        c.disconnect()
    }
}
