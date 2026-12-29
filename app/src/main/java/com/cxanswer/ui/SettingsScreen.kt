package com.cxanswer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
private fun Toggle(title: String, hint: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) { Heading(title); Note(hint) }
        Switch(checked = checked, onCheckedChange = change)
    }
}

@Composable
private fun Credential(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
}

@Composable
internal fun SettingsScreen(session: Session, notify: (String) -> Unit) {
    val context = LocalContext.current
    var token by remember(session.bank) { mutableStateOf(session.bank) }
    var key by remember(session.apiKey) { mutableStateOf(session.apiKey) }
    var model by remember(session.model) { mutableStateOf(session.model) }
    var confirmAuto by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()), verticalArrangement = gap) {
        Panel {
            Toggle("悬浮提示", "拖动文字调整位置，可随时重试或暂停。", session.overlay) {
                AppSettings.overlay(context, it)
            }
            HorizontalDivider()
            Toggle("点击已确认答案", "仅在本次练习中有效。题库与 AI 建议需自行选择。", session.auto) {
                if (it) confirmAuto = true else AppSettings.apply(session.changed(auto = false))
            }
        }
        Panel {
            Heading("在线来源 · 可选")
            Note("仅本地未命中时发送题干和选项。填写凭据并启用后，先查言溪题库，再按需咨询 DeepSeek。留空的服务不会收到请求。")
            Credential("言溪题库 Token", token) { token = it }
            Note("题库接口按其协议通过 HTTPS 查询参数接收题目和 Token。")
            Credential("DeepSeek API Key", key) { key = it }
            if (key.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("deepseek-flash" to "Flash", "deepseek-v4-pro" to "V4 Pro").forEach { (id, label) ->
                        FilterChip(model == id, { model = id }, { Text(label) })
                    }
                }
                Note("模型请求可能产生费用。题库异常时不会改用 AI。")
            }
            Note("凭据只在当前进程中使用。暂停练习、手动清除或进程结束后，需重新输入。")
            Button(onClick = {
                if (listOf(token.trim(), key.trim()).any { s -> s.any { it.code !in 33..126 } || s.length > 512 }) {
                    notify("凭据格式异常，请检查空格或换行")
                } else {
                    AppSettings.apply(session.changed(bank = token, apiKey = key, model = model))
                    notify("已启用填写的在线来源")
                }
            }, enabled = token.isNotBlank() || key.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text("本次启用在线查询")
            }
            OutlinedButton(onClick = {
                token = ""; key = ""
                AppSettings.apply(session.changed(bank = "", apiKey = ""))
                notify("已清除在线凭据，切换到仅本地")
            }, modifier = Modifier.fillMaxWidth(), enabled = session.online || token.isNotEmpty() || key.isNotEmpty()) {
                Text("清除凭据并离线")
            }
        }
        Note("CxAnswer  0.3.0   ·   仅用于个人练习")
        Spacer(Modifier.height(10.dp))
    }
    if (confirmAuto) AlertDialog(
        onDismissRequest = { confirmAuto = false },
        title = { Text("允许点击已确认的选项？") },
        text = { Text("只对题干、选项和顺序完全一致的已确认单选题执行。不会自动交卷。仅用于个人练习。") },
        confirmButton = { TextButton(onClick = {
            AppSettings.apply(session.changed(auto = true)); confirmAuto = false
        }) { Text("本次允许") } },
        dismissButton = { TextButton(onClick = { confirmAuto = false }) { Text("保持手动") } }
    )
}
