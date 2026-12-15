package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WeatherApiCancellationTest {
    @Test
    fun cancellingRequestDisconnectsTheUnderlyingHttpConnection() = runBlocking {
        val server = ServerSocket(0)
        val requestReceived = CountDownLatch(1)
        val clientDisconnected = CountDownLatch(1)
        val serverThread = Thread {
            try {
                server.accept().use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    requestReceived.countDown()
                    if (reader.read() == -1) clientDisconnected.countDown()
                }
            } catch (_: Exception) {
                // Closing the server during test cleanup is expected.
            }
        }.apply {
            isDaemon = true
            start()
        }

        val request = async(Dispatchers.IO) {
            WeatherApi.requestJsonCancellable(
                "http://127.0.0.1:${server.localPort}/wait",
                connectTimeoutMs = 3_000,
                readTimeoutMs = 10_000
            )
        }

        try {
            assertTrue("The test server did not receive the HTTP request", requestReceived.await(3, TimeUnit.SECONDS))
            request.cancelAndJoin()
            assertTrue(
                "Cancelling the coroutine did not close the active HTTP connection",
                clientDisconnected.await(3, TimeUnit.SECONDS)
            )
        } finally {
            request.cancel()
            server.close()
            serverThread.join(2_000)
        }
    }
}
