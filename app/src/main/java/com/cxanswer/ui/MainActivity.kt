package com.cxanswer.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cxanswer.db.AnswerCacheEntity
import com.cxanswer.db.AppDatabase
import com.cxanswer.model.AnswerResult
import com.cxanswer.model.AnswerSource
import com.cxanswer.model.Preview
import com.cxanswer.model.Question
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme(
                primary = Color(0xFF74E0C6), background = Color(0xFF101B20),
                surface = Color(0xFF1A2A30), secondaryContainer = Color(0xFF214D48)
            ) else lightColorScheme(
                primary = Color(0xFF006959), background = Color(0xFFF2F6F5),
                surface = Color.White, secondaryContainer = Color(0xFFC6F1E5),
                onSecondaryContainer = Color(0xFF063C33)
            )
            MaterialTheme(colorScheme = colors) { MainScreen() }
        }
    }
}

internal val gap = Arrangement.spacedBy(14.dp)

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun Heading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
internal fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MainScreen() {
    val context = LocalContext.current
    val dao = remember { AppDatabase.get(context).answerDao() }
    val rows by remember { dao.records() }.collectAsState(initial = emptyList())
    val session by AppSettings.session.collectAsState()
    val connected by AppSettings.connected.collectAsState()
    val preview by AppSettings.preview.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val labels = listOf("练习", "题库", "设置")
    val icons = listOf(Icons.Default.Home, Icons.AutoMirrored.Filled.List, Icons.Default.Settings)
    fun notify(message: String) {
        scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(message) }
    }
    fun mutate(message: String, action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
                AppSettings.apply(AppSettings.session.value.changed())
                notify(message)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notify("未能修改本地题库，请重试") }
        }
    }
    fun confirm(q: Question, i: Int, origin: String, old: String?) {
        mutate("已确认答案 " + ('A' + i)) {
            dao.confirm(q, i, origin, old)
            if (AppSettings.preview.value?.question == q) {
                AppSettings.preview.value = Preview(q, AnswerResult(i, AnswerSource.USER))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                labels.forEachIndexed { i, text ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icons[i], null) }, label = { Text(text) })
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(listOf("识屏刷题", "我的题库", "练习设置")[tab],
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(if (session.online) "已配置在线来源" else "仅本地",
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
            when (tab) {
                0 -> Home(connected, session, rows.count { it.confirmed }, preview, ::confirm, { tab = 2 }) {
                    if (runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }.isFailure)
                        notify("请在系统设置中打开无障碍服务")
                }
                1 -> Library(rows, ::confirm,
                    remove = { record -> mutate("已删除记录") {
                        dao.delete(record.questionHash)
                        if (AppSettings.preview.value?.question == record.question()) AppSettings.preview.value = null
                    } },
                    clear = { mutate("已清空本地题库") { dao.clear(); AppSettings.preview.value = null } })
                2 -> SettingsScreen(session, ::notify)
            }
        }
    }
}

@Composable
private fun Home(
    connected: Boolean, session: Session, count: Int, preview: Preview?,
    confirm: (Question, Int, String, String?) -> Unit,
    settings: () -> Unit, openService: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = gap) {
        val active = connected && session.enabled
        Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF103936), contentColor = Color.White) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = gap) {
                Text(if (connected) "●  无障碍已连接" else "○  无障碍未连接", color = Color(0xFF9FEADB))
                Text(when { active -> "正在练习"; connected -> "准备就绪"; else -> "连接学习通" },
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(when {
                    !connected -> "在系统设置中开启「识屏刷题 · 练习助手」，再返回这里开始练习。"
                    active -> "打开学习通的单选练习页。暂停后会清除本次在线凭据。"
                    else -> "开始后只读取学习通练习页的题干与选项。请勿用于考试。"
                }, color = Color(0xFFE0F3EF))
                Button(
                    onClick = {
                        when {
                            !connected -> openService()
                            active -> AppSettings.pause()
                            else -> AppSettings.apply(session.changed(enabled = true))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9CEBD4), contentColor = Color(0xFF093930)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(when { !connected -> "打开无障碍设置"; active -> "暂停练习"; else -> "开始练习" }) }
            }
        }
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Heading("已确认 $count 题")
                Text(if (session.auto) "仅点击已确认答案" else "手动选择", color = MaterialTheme.colorScheme.primary)
            }
            Note(if (session.online) "已启用的在线来源仅本次进程有效。"
                else "默认离线。记录确认过的答案，下次遇到同一道题就能直接查看。")
            OutlinedButton(onClick = settings) { Text("管理来源与悬浮窗") }
        }
        if (preview == null) Panel {
            Heading("最近一题")
            Note("识别到完整单选题后，你可以回到这里检查题目、确认答案或纠错。")
        } else Panel {
            Heading("最近一题")
            Text(preview.result.display(), color = MaterialTheme.colorScheme.primary)
            AnswerEditor(preview.question, preview.result.optionIndex) { index ->
                val origin = if (preview.result.optionIndex == index && preview.result.source != AnswerSource.USER)
                    preview.result.source.label else "手动记录"
                confirm(preview.question, index, origin, null)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
