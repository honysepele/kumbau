package net.hybridyaksa.kumbau

import android.os.Looper
import android.util.Log
import com.tegufy.blackbox.BlackBoxCore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs the blocking BlackBox create phase away from the application main thread.
 * Callers that use BlackBox APIs must wait from a worker thread via [awaitReady].
 */
object BlackBoxStartup {
    private const val TAG = "BlackBoxStartup"
    private const val READY_TIMEOUT_SECONDS = 30L

    private val started = AtomicBoolean(false)
    private val ready = CountDownLatch(1)

    @Volatile
    private var startupFailure: Throwable? = null

    fun start() {
        if (!started.compareAndSet(false, true)) return

        Thread({
            try {
                BlackBoxCore.get().doCreate()
                Log.i(TAG, "BlackBox create phase finished")
            } catch (error: Throwable) {
                startupFailure = error
                Log.e(TAG, "BlackBox create phase failed", error)
            } finally {
                ready.countDown()
            }
        }, "Kumbau-BlackBoxInit").apply {
            isDaemon = true
            start()
        }
    }

    fun awaitReady() {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "BlackBox initialization must be awaited from a worker thread"
        }
        check(started.get()) { "BlackBox initialization has not been started" }

        val completed = ready.await(READY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        check(completed) { "BlackBox initialization timed out after $READY_TIMEOUT_SECONDS seconds" }
        startupFailure?.let { throw IllegalStateException("BlackBox initialization failed", it) }
    }
}
