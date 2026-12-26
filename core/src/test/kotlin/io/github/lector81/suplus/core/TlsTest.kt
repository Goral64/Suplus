package io.github.lector81.suplus.core

import java.io.IOException
import java.net.ServerSocket
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class TlsTest {
    private val pins = HashMap<String, String>()
    private val store = object : PinStore {
        override fun get(host: String) = pins[host]
        override fun set(host: String, pin: String) { pins[host] = pin }
    }

    /** Serwer z certyfikatem wlasnym (a.p12 / b.p12), odsyla to, co dostal. */
    private fun server(cert: String): ServerSocket {
        val ks = KeyStore.getInstance("PKCS12").apply { load(TlsTest::class.java.getResourceAsStream("/$cert.p12"), "tajne123".toCharArray()) }
        val km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, "tajne123".toCharArray()) }
        val s = SSLContext.getInstance("TLS").apply { init(km.keyManagers, null, null) }.serverSocketFactory.createServerSocket(0)
        thread(isDaemon = true) {
            while (true) {
                val c = try { s.accept() } catch (_: IOException) { break }
                thread(isDaemon = true) { runCatching { c.getOutputStream().write(c.getInputStream().read() + 1) } }
            }
        }
        return s
    }

    private fun talk(s: ServerSocket): Int = TlsConnector(store, s.localPort).open("localhost").use {
        it.output.write(41)
        it.output.flush()
        it.input.read()
    }

    @Test
    fun zapamietujeKluczIWykrywaZmiane() {
        assertNull(pins["localhost"])
        val a = server("a")
        assertEquals(42, talk(a))
        val pin = pins["localhost"]
        assertEquals(64, pin!!.length)
        assertEquals(42, talk(a))
        assertFailsWith<CertificateChangedException> { talk(server("b")) }
        assertEquals(pin, pins["localhost"])
    }

    @Test
    fun zwyklyBlad() {
        val free = ServerSocket(0).use { it.localPort }
        val e = assertFailsWith<IOException> { TlsConnector(store, free).open("localhost") }
        assertEquals("nie można połączyć z localhost", e.message)
        assertNull(pins["localhost"])
    }
}
