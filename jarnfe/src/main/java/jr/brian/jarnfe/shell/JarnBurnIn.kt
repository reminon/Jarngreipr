package jr.brian.jarnfe.shell

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How long without input before the launcher dims, and how much black goes over it. */
private const val IDLE_DIM_AFTER_MS = 2 * 60_000L
internal const val IDLE_DIM_ALPHA = 0.7f

private const val ORBIT_STEP_MS = 60_000L
private const val ORBIT_GLIDE_MILLIS = 2_000
private const val ORBIT_REACH_DP = 4

/** A slow walk around a square centred on rest, so hard edges don't sit on the same pixels. */
private val OrbitSteps = listOf(0 to 0, 4 to 0, 4 to 4, 0 to 4, -4 to 4, -4 to 0, -4 to -4, 0 to -4, 4 to -4)

/** When the player last did anything, on either screen. */
internal object JarnIdle {
    var lastInputAt by mutableLongStateOf(SystemClock.uptimeMillis())
        private set

    fun onInput() {
        lastInputAt = SystemClock.uptimeMillis()
    }
}

/** 1 once the launcher has sat untouched; any input brings it back to 0. */
@Composable
internal fun rememberJarnIdleDim(enabled: Boolean): State<Float> {
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { JarnIdle.lastInputAt }.collectLatest { last ->
            idle = false
            delay(last + IDLE_DIM_AFTER_MS - SystemClock.uptimeMillis())
            idle = true
        }
    }
    return rememberJarnScreenDim(if (idle && enabled) 1f else 0f)
}

private fun orbitStepNow(): Int = ((SystemClock.uptimeMillis() / ORBIT_STEP_MS) % OrbitSteps.size).toInt()

/** Shifts the content by a few dp once a minute, scaled up just enough that no edge shows. */
@Composable
internal fun Modifier.jarnBurnInOrbit(): Modifier {
    var step by remember { mutableIntStateOf(orbitStepNow()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(ORBIT_STEP_MS - SystemClock.uptimeMillis() % ORBIT_STEP_MS)
            step = orbitStepNow()
        }
    }
    val (x, y) = OrbitSteps[step]
    val glide = tween<Float>(ORBIT_GLIDE_MILLIS, easing = LinearEasing)
    val dx by animateFloatAsState(x.toFloat(), glide, label = "orbitX")
    val dy by animateFloatAsState(y.toFloat(), glide, label = "orbitY")
    return clipToBounds().graphicsLayer {
        val shortSide = size.minDimension
        val scale = if (shortSide > 0f) 1f + 2f * ORBIT_REACH_DP.dp.toPx() / shortSide else 1f
        scaleX = scale
        scaleY = scale
        translationX = dx.dp.toPx()
        translationY = dy.dp.toPx()
    }
}
