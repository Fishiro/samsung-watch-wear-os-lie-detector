package dev.wearpolygraph.watch.ui

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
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
    var number by rememberSaveable { mutableIntStateOf(prefs.getInt(KEY_LAST_PARTICIPANT, 0) + 1) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }
    val error by graph.recording.lastError.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val code = String.format(Locale.US, "P%03d", number)
    val listState = rememberScalingLazyListState()

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ScreenTitle("Phiên mới", subtitle = "Mã người tham gia") }
            item {
                BentoRow {
                    BentoTile("Giảm mã", AppIcons.Remove, { if (number > 1) number-- }, Modifier.weight(1f), enabled = number > 1, iconOnly = true)
                    Text(
                        code,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1.2f),
                    )
                    BentoTile("Tăng mã", AppIcons.Add, { if (number < 999) number++ }, Modifier.weight(1f), enabled = number < 999, iconOnly = true)
                }
            }
            item {
                BentoTile(
                    if (consent) "Đã đồng ý" else "Chưa đồng ý", if (consent) AppIcons.CheckCircle else AppIcons.Circle, { consent = !consent },
                    Modifier.fillMaxWidth(), wide = true,
                    style = if (consent) TileStyle.Selected else TileStyle.Neutral,
                    secondary = "Tự nguyện",
                )
            }
            item {
                BentoTile(
                    if (starting) "Đang kết nối" else "Bắt đầu", AppIcons.Play,
                    {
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
                    Modifier.fillMaxWidth(), style = TileStyle.Primary, wide = true,
                    enabled = consent && permissionsOk && !starting,
                    secondary = "Mở đầu bằng baseline nghỉ",
                )
            }
            if (!permissionsOk) item { CenterText("Cần cấp quyền ở màn hình chính", color = MaterialTheme.colorScheme.error, small = true) }
            error?.let { item { CenterText(it, color = MaterialTheme.colorScheme.error, small = true) } }
        }
    }
}
