package com.puzzlebench.healthtracker.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** Milliseconds since [running] became true, updated every 100 ms; back to 0 when it stops. */
@Composable
fun rememberElapsedMillis(running: Boolean): State<Long> = produceState(0L, running) {
    value = 0L
    if (running) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            value = SystemClock.elapsedRealtime() - start
            delay(100.milliseconds)
        }
    }
}
