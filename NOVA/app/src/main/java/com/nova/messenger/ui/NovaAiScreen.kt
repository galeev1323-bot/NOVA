package com.nova.messenger.ui

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

private data class LocalModel(
    val id: String,
    val title: String,
    val description: String,
    val size: String,
    val url: String,
    val fileName: String
)

private val localModels = listOf(
    LocalModel(
        "qwen05", "Qwen 2.5 · 0.5B · Q4_K_M",
        "Компактная модель для простых запросов и экспериментов.",
        "~400 МБ",
        "https://huggingface.co/bartowski/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct-Q4_K_M.gguf",
        "Qwen2.5-0.5B-Instruct-Q4_K_M.gguf"
    ),
    LocalModel(
        "qwen15", "Qwen 2.5 · 1.5B · Q4_K_M",
        "Более крупная модель; потребует больше памяти и ресурсов.",
        "~1 ГБ",
        "https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/Qwen2.5-1.5B-Instruct-Q4_K_M.gguf",
        "Qwen2.5-1.5B-Instruct-Q4_K_M.gguf"
    ),
    LocalModel(
        "qwen3", "Qwen 2.5 · 3B · Q4_K_M",
        "Экспериментальный вариант для устройств с достаточной памятью.",
        "~2 ГБ",
        "https://huggingface.co/bartowski/Qwen2.5-3B-Instruct-GGUF/resolve/main/Qwen2.5-3B-Instruct-Q4_K_M.gguf",
        "Qwen2.5-3B-Instruct-Q4_K_M.gguf"
    )
)

@Composable
fun NovaAiScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val downloadManager = remember { context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }
    var prompt by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(listOf<Pair<String,String>>()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var downloadMessage by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    val modelsDir = remember(context) {
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "NOVA/models").apply { mkdirs() }
    }
    val files = remember(refresh, modelsDir) { modelsDir.listFiles()?.filter { it.isFile } ?: emptyList() }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Header("NOVA AI", onBack=onBack)
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selectedTab == 0, { selectedTab = 0 }, text = { Text("Чат") })
            Tab(selectedTab == 1, { selectedTab = 1 }, text = { Text("Модели") })
        }
        if (selectedTab == 0) {
            Text("AI-чат пока не подключён к движку инференса. Загруженные файлы моделей пока нельзя запускать.", color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(history) { (q,a) ->
                    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                        Text("Запрос",fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(q)
                        HorizontalDivider(Modifier.padding(vertical=8.dp))
                        Text(a)
                    } }
                }
            }
            OutlinedTextField(prompt,{prompt=it},modifier=Modifier.fillMaxWidth(),label={Text("Напиши запрос")},minLines=2)
            Button(onClick={
                if(prompt.isNotBlank()) {
                    history=history+(prompt.trim() to "Движок локальной модели ещё не подключён. Этот экран пока не генерирует ответы.")
                    prompt=""
                }
            }, modifier=Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Send,null); Spacer(Modifier.width(8.dp)); Text("Отправить") }
        } else {
            Text("Файлы скачиваются в память приложения. Для запуска моделей потребуется совместимый движок и свободная RAM.", color=MaterialTheme.colorScheme.onSurfaceVariant)
            if (downloadMessage.isNotBlank()) Text(downloadMessage, color=MaterialTheme.colorScheme.primary)
            LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(localModels, key={it.id}) { model ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(model.title, style=MaterialTheme.typography.titleMedium)
                            Text(model.size, style=MaterialTheme.typography.labelMedium, color=MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Text(model.description)
                            Spacer(Modifier.height(8.dp))
                            val existing = File(modelsDir, model.fileName)
                            if (existing.exists()) {
                                Text("Файл скачан: ${existing.length()/1024/1024} МБ")
                                OutlinedButton(onClick={ existing.delete(); refresh++ }) {
                                    Icon(Icons.Rounded.DeleteOutline, null); Spacer(Modifier.width(6.dp)); Text("Удалить файл")
                                }
                            } else {
                                Button(onClick={
                                    try {
                                        val request = DownloadManager.Request(Uri.parse(model.url))
                                            .setTitle("NOVA AI · ${model.title}")
                                            .setDescription("Загрузка модели GGUF")
                                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                            .setAllowedOverMetered(true)
                                            .setAllowedOverRoaming(false)
                                            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "NOVA/models/${model.fileName}")
                                        downloadManager.enqueue(request)
                                        downloadMessage = "Загрузка начата. Статус отображается в уведомлениях Android."
                                    } catch (e: Exception) {
                                        downloadMessage = "Не удалось начать загрузку: ${e.localizedMessage ?: "ошибка"}"
                                    }
                                }) {
                                    Icon(Icons.Rounded.Download, null); Spacer(Modifier.width(6.dp)); Text("Скачать")
                                }
                            }
                        }
                    }
                }
                item {
                    Text("Загруженные файлы", style=MaterialTheme.typography.titleMedium)
                    if(files.isEmpty()) Text("Пока нет сохранённых моделей.")
                    files.forEach { f -> Text("• ${f.name} · ${f.length()/1024/1024} МБ") }
                }
            }
        }
    }
}
