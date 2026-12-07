package com.flux.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flux.app.data.UiSettings
import com.flux.app.ui.components.glass
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.rob
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val LocalSettings = staticCompositionLocalOf { UiSettings() }

@Composable
fun tr(key: String): String = L10n.t(key, LocalSettings.current.language)

@Stable
class ToastState {
    var message by mutableStateOf<String?>(null)
        private set
    private var serial = 0
    var token by mutableStateOf(0)
        private set

    fun show(text: String) {
        message = text
        serial += 1
        token = serial
    }

    fun clear() { message = null }
}

val LocalToast = staticCompositionLocalOf { ToastState() }

@Composable
fun ToastHost(state: ToastState) {
    val p = LocalPalette.current
    LaunchedEffect(state.token) {
        if (state.message != null) {
            delay(2200)
            state.clear()
        }
    }
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = state.message != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            Text(
                state.message ?: "",
                style = rob(14f, FontWeight.Medium),
                color = p.text,
                modifier = Modifier.glass(CircleShape, elevation = 8.dp).padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

private fun sameDay(a: Calendar, b: Calendar) =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

fun chatListStamp(ms: Long, lang: String): String {
    val now = Calendar.getInstance()
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    val loc = Locale(lang)
    return when {
        sameDay(now, c) -> SimpleDateFormat("HH:mm", loc).format(Date(ms))
        System.currentTimeMillis() - ms < 6L * 24 * 3600 * 1000 -> SimpleDateFormat("EEE", loc).format(Date(ms))
        else -> SimpleDateFormat("dd.MM.yy", loc).format(Date(ms))
    }
}

fun clock(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

fun dayTitle(ms: Long, lang: String, today: String, yesterday: String): String {
    val now = Calendar.getInstance()
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    val y = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        sameDay(now, c) -> today
        sameDay(y, c) -> yesterday
        now.get(Calendar.YEAR) == c.get(Calendar.YEAR) -> SimpleDateFormat("d MMMM", Locale(lang)).format(Date(ms))
        else -> SimpleDateFormat("d MMMM yyyy", Locale(lang)).format(Date(ms))
    }
}

fun startOfDay(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis
