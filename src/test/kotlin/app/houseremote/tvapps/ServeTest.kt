package app.houseremote.tvapps

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.NANOSECONDS
import kotlin.concurrent.thread
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout

class ServeTest {

    /** For a fault that would wait forever. */
    @get:Rule val limit: Timeout = Timeout.seconds(10)

    private val port = openPort()
    private val answer = byteArrayOf(1, 2, 3)

    private fun openPort() = ServerSocket(0, 50, InetAddress.getLoopbackAddress())

    private fun connect(to: ServerSocket = port) = Socket(to.inetAddress, to.localPort)

    private fun after(ms: Long) = System.nanoTime() + MILLISECONDS.toNanos(ms)

    /** With less than a second left, which is 0 in whole seconds. */
    @Test
    fun `who connects while the answer is being made gets all of it`() {
        lateinit var remote: Socket
        port.serveOnce(after(ms = 900)) {
            remote = connect()
            answer
        }
        assertArrayEquals(answer, remote.use { it.getInputStream().readBytes() })
    }

    @Test
    fun `no answer is made when the time is up`() {
        port.serveOnce(after(ms = 0)) { error("It was made") }
        assertTrue(port.isClosed)
    }

    @Test
    fun `answers for two ports are made one after the other`() {
        val steps = ConcurrentLinkedQueue<String>()
        val slow = {
            steps += "start"
            Thread.sleep(100)
            steps += "end"
            answer
        }
        val ports = listOf(port, openPort())
        val remotes = ports.map { connect(it) }
        ports.map { thread { it.serveOnce(after(ms = 5000), slow) } }.forEach { it.join() }
        remotes.forEach { it.close() }
        assertEquals(listOf("start", "end", "start", "end"), steps.toList())
    }

    @Test
    fun `the port stays open until the end when nobody comes`() {
        val end = after(ms = 300)
        assertThrows(SocketTimeoutException::class.java) { port.serveOnce(end) { answer } }
        val early = NANOSECONDS.toMillis(end - System.nanoTime())
        assertTrue("$early ms early", early < 50)
        assertTrue(port.isClosed)
    }

    @Test
    fun `the port closes at once when the answer is ready after the end`() {
        val late = {
            Thread.sleep(400)
            answer
        }
        assertThrows(SocketTimeoutException::class.java) { port.serveOnce(after(ms = 300), late) }
        assertTrue(port.isClosed)
    }

    /** The answer is more than the two sockets hold between them, so the write has to wait. */
    @Test
    fun `a remote that reads nothing is not waited for after the end`() {
        connect().use {
            assertThrows(IOException::class.java) { port.serveOnce(after(ms = 300)) { ByteArray(32 shl 20) } }
        }
    }
}
