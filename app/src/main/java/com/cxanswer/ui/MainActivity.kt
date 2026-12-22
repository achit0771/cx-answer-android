package com.cxanswer.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    var tkToken by remember { mutableStateOf(AppSettings.getTkToken(context)) }
    var tkTokenUrl by remember { mutableStateOf(AppSettings.getTkTokenUrl(context)) }
    var apiKey by remember { mutableStateOf(AppSettings.getApiKey(context)) }
    var auto by remember { mutableStateOf(AppSettings.getAutoAnswer(context)) }
    var showOverlay by remember { mutableStateOf(AppSettings.getShowOverlay(context)) }

    fun openAccessibilitySettings() {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    Scaffold(topBar = { TopAppBar(title = { Text("识屏刷题") }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("步骤：1) 配置题库  2) 开启无障碍服务", style = MaterialTheme.typography.bodyMedium)

            Text("题库 Token（留空则自动从下发 URL 拉取）", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = tkToken,
                onValueChange = { tkToken = it },
                label = { Text("题库 Token（可选）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = tkTokenUrl,
                onValueChange = { tkTokenUrl = it },
                label = { Text("Token 下发 URL（留空用内置默认）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Button(onClick = {
                AppSettings.setTkToken(context, tkToken.trim())
                AppSettings.setTkTokenUrl(context, tkTokenUrl.trim())
            }, modifier = Modifier.fillMaxWidth()) {
                Text("保存题库配置")
            }

            HorizontalDivider()

            Text("DeepSeek Key（可选：题库不命中时兜底）", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("DeepSeek API Key（可选）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Button(onClick = {
                AppSettings.setApiKey(context, apiKey.trim())
            }, modifier = Modifier.fillMaxWidth()) {
                Text("保存 DeepSeek Key")
            }

            HorizontalDivider()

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

            HorizontalDivider()

            Button(onClick = { openAccessibilitySettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("开启无障碍服务")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
