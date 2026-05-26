package dev.torchforce.bypass

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Process-wide torch state shared across hooks in the same process.
 * CameraManager hooks run in app processes; framework hooks run in system_server.
 * Each process tracks its own torch state, which is sufficient because battery
 * checks run in the same process that queries capacity (usually system_server / SystemUI).
 */
object TorchState {
    private val active = AtomicBoolean(false)
    private val referenceCount = AtomicInteger(0)

    @JvmStatic
    fun isTorchActive(): Boolean = active.get()

    @JvmStatic
    fun onTorchEnabled() {
        referenceCount.incrementAndGet()
        active.set(true)
    }

    @JvmStatic
    fun onTorchDisabled() {
        val remaining = referenceCount.updateAndGet { current ->
            if (current <= 0) 0 else current - 1
        }
        if (remaining == 0) {
            active.set(false)
        }
    }

    @JvmStatic
    fun forceInactive() {
        referenceCount.set(0)
        active.set(false)
    }
}
