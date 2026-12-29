package com.cxanswer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cxanswer.db.AnswerCacheEntity
import com.cxanswer.model.Question

@Composable
internal fun AnswerEditor(question: Question, initial: Int, save: (Int) -> Unit) {
    var selected by remember(question, initial) { mutableIntStateOf(initial) }
    Text(question.stem)
    question.options.forEachIndexed { index, text ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected == index, role = Role.RadioButton, onClick = { selected = index }),
            verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected == index, onClick = null)
            Text(text, Modifier.padding(start = 12.dp))
        }
    }
    Button(onClick = { save(selected) }, enabled = selected in question.options.indices) {
        Text("确认并存入题库")
    }
}

@Composable
internal fun Library(
    rows: List<AnswerCacheEntity>,
    confirm: (Question, Int, String, String?) -> Unit,
    remove: (AnswerCacheEntity) -> Unit,
    clear: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var clearDialog by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val matches = remember(search, rows) { rows.filter { it.stem.contains(search.trim(), ignoreCase = true) } }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = gap, contentPadding = PaddingValues(bottom = 22.dp)) {
        item {
            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("搜索题干") }, singleLine = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Note("共 ${rows.size} 题  ·  ${rows.count { !it.confirmed }} 题待确认")
                TextButton(onClick = { clearDialog = true }, enabled = rows.isNotEmpty()) { Text("清空") }
            }
        }
        if (matches.isEmpty()) item {
            Panel { Note(if (rows.isEmpty()) "暂无记录。在练习页确认答案后，它会保存在这里。" else "未找到匹配的题目。") }
        }
        items(matches, key = { it.questionHash }) { record ->
            val q = remember(record) { record.question() }
            val open = expanded == record.questionHash
            val answer = q?.options?.getOrNull(record.answerIndex)
            Panel {
                Column(Modifier.fillMaxWidth().clickable { expanded = if (open) null else record.questionHash },
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(record.stem, maxLines = if (open) 12 else 2, overflow = TextOverflow.Ellipsis)
                    Note((if (record.confirmed) "已确认" else "待确认") + "  ·  " + record.origin)
                    if (!open && answer != null) Text(answer, color = MaterialTheme.colorScheme.primary)
                }
                if (open && q != null) {
                    AnswerEditor(q, record.answerIndex) { i ->
                        confirm(q, i, if (record.answerIndex == i) record.origin else "手动纠错", record.questionHash)
                        expanded = null
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (q != null) TextButton(onClick = { expanded = if (open) null else record.questionHash }) {
                        Text(if (open) "收起" else "查看与纠错")
                    }
                    TextButton(onClick = { remove(record) }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    if (clearDialog) AlertDialog(
        onDismissRequest = { clearDialog = false },
        title = { Text("清空本地题库？") },
        text = { Text("将删除全部 ${rows.size} 条记录，此操作无法撤销。") },
        confirmButton = { TextButton(onClick = { clearDialog = false; clear() }) { Text("确认清空") } },
        dismissButton = { TextButton(onClick = { clearDialog = false }) { Text("取消") } }
    )
}
