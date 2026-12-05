package dev.wearpolygraph.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.wearpolygraph.core.model.SessionMetadata

/**
 * Khung sườn app điện thoại. Kế hoạch M2:
 * - Đồng bộ thư mục phiên từ đồng hồ (Wear Data Layer / ChannelClient).
 * - Kịch bản câu hỏi + gắn marker từ điện thoại (source = PHONE).
 * - Nhập yếu tố gây nhiễu (caffeine, giấc ngủ, thuốc...) vào session.json.
 * - Timeline và đồ thị tín hiệu; export CSV/JSON.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Scaffold { padding ->
                    Column(
                        modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Polygraph Companion", style = MaterialTheme.typography.headlineSmall)
                        Text("Schema dữ liệu: ${SessionMetadata.SCHEMA_VERSION}")
                        Text("Đồng bộ dữ liệu từ đồng hồ, kịch bản câu hỏi và dashboard sẽ có ở milestone M2.")
                        Text("Hiện tại: lấy dữ liệu bằng tools/pull_sessions.sh và phân tích bằng thư mục analysis/.")
                    }
                }
            }
        }
    }
}
