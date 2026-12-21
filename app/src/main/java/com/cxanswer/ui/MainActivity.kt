package com.cxanswer.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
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
import com.cxanswer.overlay.FloatingWindowService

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

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        context.startActivity(intent)
    }

    fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + context.packageName)
            )
            context.startActivity(intent)
        } else {
            context.startService(Intent(context, FloatingWindowService::class.java))
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("识屏刷题") }) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("步骤：1) 填入 DeepSeek API Key  2) 开启无障碍服务  3) 开启悬浮窗", style = MaterialTheme.typography.bodyMedium)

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

            Button(onClick = { openAccessibilitySettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("开启无障碍服务")
            }
            Button(onClick = { requestOverlayPermission() }, modifier = Modifier.fillMaxWidth()) {
                Text("开启悬浮窗")
            }
        }
    }
}
