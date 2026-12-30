package app.houseremote.tvapps

import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.NANOSECONDS
import java.util.concurrent.TimeUnit.SECONDS
import okio.Buffer
import okio.sink

/** Held while an answer is made: one at a time, because each list needs tens of megabytes for a moment. */
private val making = Any()

/**
 * Sends what [makeAnswer] returns to the first client that connects, and closes the port. Clients can connect while the
 * answer is still being made. Gives up at [end], a time of [System.nanoTime].
 */
fun ServerSocket.serveOnce(end: Long, makeAnswer: () -> ByteArray) {
    fun remaining(unit: TimeUnit) = unit.convert(end - System.nanoTime(), NANOSECONDS).toInt()
    val answer = Buffer()
    val remote = use {
        synchronized(making) {
            // It may have waited here, or for its job to start.
            if (remaining(MILLISECONDS) <= 0) return
            answer.write(makeAnswer())
        }
        // 0 would be forever.
        soTimeout = remaining(MILLISECONDS).coerceAtLeast(1)
        accept()
    }
    remote.use {
        val sink = remote.sink()
        sink.timeout().deadlineNanoTime(end)
        sink.write(answer, answer.size)
        // close() waits until the remote has everything, because from Android 15 on the network is gone soon after the
        // job that calls this. 0 would not wait at all.
        remote.setSoLinger(true, remaining(SECONDS).coerceAtLeast(1))
    }
}
