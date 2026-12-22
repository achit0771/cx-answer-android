package com.cxanswer.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    var apiKey by remember { mutableStateOf(AppSettings.getApiKey(context)) }
    var auto by remember { mutableStateOf(AppSettings.getAutoAnswer(context)) }
    var showOverlay by remember { mutableStateOf(AppSettings.getShowOverlay(context)) }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        context.startActivity(intent)
    }

    Scaffold(topBar = { TopAppBar(title = { Text("识屏刷题") }) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("步骤：1) 填 DeepSeek API Key  2) 开启无障碍服务（悬浮窗随服务自动显示）", style = MaterialTheme.typography.bodyMedium)

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("DeepSeek API Key") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Button(onClick = {
                AppSettings.setApiKey(context, apiKey.trim())
            }, modifier = Modifier.fillMaxWidth()) {
                Text("保存 API Key")
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = auto, onCheckedChange = { auto = it })
                Text("自动点击选项（低置信度不自动提交）")
            }
            Button(onClick = {
                AppSettings.setAutoAnswer(context, auto)
            }, modifier = Modifier.fillMaxWidth()) {
                Text("保存自动作答开关")
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showOverlay, onCheckedChange = { showOverlay = it })
                Text("显示悬浮窗")
            }
            Button(onClick = {
                AppSettings.setShowOverlay(context, showOverlay)
            }, modifier = Modifier.fillMaxWidth()) {
                Text("保存悬浮窗开关")
            }

            Button(onClick = { openAccessibilitySettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("开启无障碍服务")
            }
        }
    }
}
