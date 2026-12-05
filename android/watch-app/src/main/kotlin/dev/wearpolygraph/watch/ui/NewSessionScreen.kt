package dev.wearpolygraph.watch.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.watch.AppGraph
import dev.wearpolygraph.watch.service.NewSessionParams
import kotlinx.coroutines.launch
import java.util.Locale

private const val PREFS = "new_session"
private const val KEY_LAST_PARTICIPANT = "last_participant"

/**
 * Tạo phiên mới: mã người tham gia (ẩn danh, dạng P001) và xác nhận đồng ý.
 * Các yếu tố gây nhiễu (caffeine, giấc ngủ...) sẽ được nhập trên điện thoại ở M2.
 */
@Composable
fun NewSessionScreen(graph: AppGraph, permissionsOk: Boolean, onStarted: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var number by remember { mutableIntStateOf(prefs.getInt(KEY_LAST_PARTICIPANT, 0) + 1) }
    var consent by remember { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }
    val error by graph.recording.lastError.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val code = String.format(Locale.US, "P%03d", number)
    val listState = rememberScalingLazyListState()

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ListHeader { Text("Phiên mới") } }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactButton(onClick = { if (number > 1) number-- }, label = { Text("−") })
                    Text(code, style = MaterialTheme.typography.titleMedium)
                    CompactButton(onClick = { if (number < 999) number++ }, label = { Text("+") })
                }
            }
            item {
                SwitchButton(
                    checked = consent,
                    onCheckedChange = { consent = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Đã có đồng ý") },
                    secondaryLabel = { Text("Tự nguyện, dừng bất kỳ lúc nào") },
                )
            }
            item {
                WideButton(
                    label = if (starting) "Đang kết nối..." else "Bắt đầu",
                    enabled = consent && permissionsOk && !starting,
                    secondary = "Bắt đầu bằng baseline nghỉ",
                    onClick = {
                        starting = true
                        scope.launch {
                            val r = graph.recording.start(NewSessionParams(participantCode = code, consent = consent))
                            starting = false
                            if (r.isSuccess) {
                                prefs.edit().putInt(KEY_LAST_PARTICIPANT, number).apply()
                                onStarted()
                            }
                        }
                    },
                )
            }
            if (!permissionsOk) item { CenterText("Cần cấp quyền ở màn hình chính", color = MaterialTheme.colorScheme.error, small = true) }
            error?.let { item { CenterText(it, color = MaterialTheme.colorScheme.error, small = true) } }
        }
    }
}
