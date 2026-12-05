package dev.wearpolygraph.watch.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.MaterialTheme
import dev.wearpolygraph.watch.AppGraph
import dev.wearpolygraph.watch.BuildConfig

@Composable
fun HomeScreen(
    graph: AppGraph,
    missingPermissions: List<String>,
    onRequestPermissions: () -> Unit,
    navigate: (String) -> Unit,
) {
    val session by graph.recording.session.collectAsStateWithLifecycle()
    val sessionState = session?.state?.collectAsStateWithLifecycle()?.value
    val active = sessionState != null && !sessionState.isTerminal
    val fake = BuildConfig.SENSOR_BACKEND != "samsung"

    CenteredScreen {
        // Không có tiêu đề: giờ hệ thống đã chiếm phần trên, để khối bento nằm giữa màn tròn.
        if (fake) CenterText("Dữ liệu GIẢ (backend fake)", color = MaterialTheme.colorScheme.error, small = true)
        if (missingPermissions.isNotEmpty()) {
            BentoTile(
                "Cấp quyền", AppIcons.Lock, onRequestPermissions,
                Modifier.fillMaxWidth(), style = TileStyle.Danger, wide = true,
                secondary = "Thiếu ${missingPermissions.size} quyền",
            )
        }
        if (active) {
            BentoTile(
                "Đang ghi", AppIcons.Heart, { navigate(Routes.SESSION) },
                Modifier.fillMaxWidth(), style = TileStyle.Primary, wide = true,
                secondary = "${session?.metadata?.participantCode ?: ""} · ${sessionState?.label}",
            )
        } else {
            BentoTile(
                "Phiên mới", AppIcons.Play, { navigate(Routes.NEW_SESSION) },
                Modifier.fillMaxWidth(), style = TileStyle.Primary, wide = true,
                enabled = missingPermissions.isEmpty(),
            )
        }
        BentoRow(inset = 0.dp) {
            BentoTile("Kiểm tra", AppIcons.Build, { navigate(Routes.DIAGNOSTICS) }, Modifier.weight(1f))
            BentoTile("Lịch sử", AppIcons.History, { navigate(Routes.HISTORY) }, Modifier.weight(1f))
        }
        CenterText("Không phát hiện nói dối", small = true)
    }
}
