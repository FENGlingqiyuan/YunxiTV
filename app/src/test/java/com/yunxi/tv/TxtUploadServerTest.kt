package com.yunxi.tv

import com.yunxi.tv.util.TxtUploadServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TxtUploadServerTest {
    @Test
    fun servesMobilePageAndReceivesUtf8Text() {
        var received: String? = null
        val latch = CountDownLatch(1)
        val server = TxtUploadServer {
            received = it
            latch.countDown()
        }
        val port = server.start()
        try {
            val page = URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection
            page.connectTimeout = 3000
            page.readTimeout = 5000
            val html = page.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            assertTrue(html.contains("type=\"file\""))
            assertTrue(html.contains("/upload"))
            assertTrue(html.contains("网页传 TXT"))
            page.disconnect()

            val body = "CCTV1综合 http://example.com/1.m3u8\r\n新闻网页 https://example.com/news"
            val post = URL("http://127.0.0.1:$port/upload").openConnection() as HttpURLConnection
            post.connectTimeout = 3000
            post.readTimeout = 5000
            post.requestMethod = "POST"
            post.doOutput = true
            post.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            post.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            assertEquals(200, post.responseCode)
            val reply = post.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            assertTrue(reply.contains("已收到"))
            post.disconnect()

            assertTrue(latch.await(3, TimeUnit.SECONDS))
            assertEquals(body, received)
        } finally {
            server.stop()
        }
    }

    @Test
    fun emptyUploadIsRejectedAndNotDelivered() {
        var delivered = false
        val server = TxtUploadServer { delivered = true }
        val port = server.start()
        try {
            val post = URL("http://127.0.0.1:$port/upload").openConnection() as HttpURLConnection
            post.connectTimeout = 3000
            post.readTimeout = 5000
            post.requestMethod = "POST"
            post.doOutput = true
            post.outputStream.use { it.write("   ".toByteArray(Charsets.UTF_8)) }
            assertEquals(400, post.responseCode)
            post.errorStream?.close()
            post.disconnect()
            Thread.sleep(150)
            assertTrue(!delivered)
        } finally {
            server.stop()
        }
    }
}
