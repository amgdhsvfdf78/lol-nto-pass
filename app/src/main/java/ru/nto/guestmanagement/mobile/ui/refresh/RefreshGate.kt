package ru.nto.guestmanagement.mobile.ui.refresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class RefreshGate {

    private var current: Job? = null

    @Synchronized
    fun launch(
        scope: CoroutineScope,
        block: suspend () -> Unit
    ): Job? {
        if (current?.isActive == true) return null

        val job = scope.launch {
            block()
        }

        current = job

        job.invokeOnCompletion {
            synchronized(this) {
                if (current === job) {
                    current = null
                }
            }
        }

        return job
    }

    @Synchronized
    fun cancel() {
        current?.cancel()
        current = null
    }
}
