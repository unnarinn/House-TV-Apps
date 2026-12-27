package app.houseremote.tvapps

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import java.io.IOException
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.NANOSECONDS
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.concurrent.thread
import kotlin.random.Random
import okio.Buffer
import okio.ByteString.Companion.decodeHex
import okio.sink

private const val PORT = "port"
private const val KEY = "key"
private const val END = "end"

/** For everything together, from the link until the remote has the list. */
private const val SECONDS_FOR_ANSWER = 10L

/** Sends the list from a job, because while the TV is off Android does not let the app start a service. */
fun Context.scheduleList(request: ListApps) {
    // A random id, because a job with the id of another one replaces it.
    val job = JobInfo.Builder(Random.nextInt(), ComponentName(this, ListService::class.java))
    // Run it right away.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) job.setExpedited(true) else job.setOverrideDeadline(0)
    val extras = PersistableBundle()
    extras.putInt(PORT, request.port)
    extras.putString(KEY, request.key.hex())
    extras.putLong(END, System.nanoTime() + SECONDS.toNanos(SECONDS_FOR_ANSWER))
    try {
        getSystemService(JobScheduler::class.java).schedule(job.setExtras(extras).build())
    } catch (_: IllegalStateException) {
        // Android lets only so many jobs wait, and somebody has sent that many links.
    }
}

/** Sends the list of apps to the first client that connects. */
class ListService : JobService() {

    override fun onStartJob(job: JobParameters): Boolean {
        val request = ListApps(job.extras.getInt(PORT), job.extras.getString(KEY)!!.decodeHex())
        thread {
            try {
                send(request, job.extras.getLong(END))
            } catch (_: IOException) {
                // The port is taken, nobody came, or the remote left halfway. It asks again when it wants the list.
            }
            jobFinished(job, false)
        }
        return true
    }

    /** Opens the port first, so that the remote can connect while the list is being made. */
    private fun send(request: ListApps, end: Long) {
        fun remaining(unit: TimeUnit) = unit.convert(end - System.nanoTime(), NANOSECONDS).toInt()
        val answer = Buffer()
        val remote =
            ServerSocket(request.port).use { server ->
                // One list at a time, because each needs tens of megabytes for a moment.
                synchronized(this) {
                    // It may have waited here, or for Android to start the job.
                    if (remaining(MILLISECONDS) <= 0) return
                    answer.write(request.answer(appsOnTv()))
                }
                // 0 would be forever.
                server.soTimeout = remaining(MILLISECONDS).coerceAtLeast(1)
                server.accept()
            }
        remote.use {
            val sink = remote.sink()
            sink.timeout().deadlineNanoTime(end)
            sink.write(answer, answer.size)
            // close() waits until the remote has everything, because from Android 15 on the network is gone soon after
            // the job. 0 would not wait at all.
            remote.setSoLinger(true, remaining(SECONDS).coerceAtLeast(1))
        }
    }

    /** Not again: a remote that still wants the list sends a new link. */
    override fun onStopJob(job: JobParameters) = false
}
