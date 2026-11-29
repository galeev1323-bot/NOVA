package com.nova.messenger.ui

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    LocalModel("qwen05", "Qwen 2.5 · 0.5B · Q4_K_M", "Компактная модель для простых запросов.", "~400 МБ",
        "https://huggingface.co/bartowski/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct-Q4_K_M.gguf", "Qwen2.5-0.5B-Instruct-Q4_K_M.gguf"),
    LocalModel("qwen15", "Qwen 2.5 · 1.5B · Q4_K_M", "Более крупная модель, требующая больше памяти.", "~1 ГБ",
        "https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/Qwen2.5-1.5B-Instruct-Q4_K_M.gguf", "Qwen2.5-1.5B-Instruct-Q4_K_M.gguf"),
    LocalModel("qwen3", "Qwen 2.5 · 3B · Q4_K_M", "Для устройств с достаточной свободной RAM.", "~2 ГБ",
        "https://huggingface.co/bartowski/Qwen2.5-3B-Instruct-GGUF/resolve/main/Qwen2.5-3B-Instruct-Q4_K_M.gguf", "Qwen2.5-3B-Instruct-Q4_K_M.gguf")
)

@Composable
fun NovaAiScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val downloadManager = remember { context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(listOf<Pair<String,String>>()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var downloadMessage by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var chosenFile by remember { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }\n    var showClearDialog by remember { mutableStateOf(false) }

    val modelsDir = remember(context) {
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "NOVA/models").apply { mkdirs() }
    }
    val files = remember(refresh, modelsDir) { modelsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".gguf") } ?: emptyList() }
    LaunchedEffect(files, chosenFile) { if (chosenFile.isBlank() || files.none { it.name == chosenFile }) chosenFile = files.firstOrNull()?.name ?: "" }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Header("NOVA AI", onBack=onBack)
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selectedTab == 0, { selectedTab = 0 }, text = { Text("Чат") })
            Tab(selectedTab == 1, { selectedTab = 1 }, text = { Text("Модели") })
        }
        if (selectedTab == 0) {
            if (files.isEmpty()) {
                Text("Сначала скачай GGUF-модель во вкладке «Модели».", color=MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Box {
                    OutlinedButton(onClick={ modelMenu=true }, modifier=Modifier.fillMaxWidth()) { Text("Модель: $chosenFile") }
                    DropdownMenu(expanded=modelMenu,onDismissRequest={modelMenu=false}) {
                        files.forEach { f -> DropdownMenuItem(text={Text(f.name)},onClick={chosenFile=f.name;modelMenu=false}) }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(history) { (q,a) ->
                    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                        Text(q, fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                        HorizontalDivider(Modifier.padding(vertical=8.dp))
                        Text(a)
                    } }
                }
            }
            OutlinedTextField(prompt,{prompt=it},modifier=Modifier.fillMaxWidth(),label={Text("Сообщение")},minLines=1,maxLines=4,enabled=!generating, shape=RoundedCornerShape(24.dp))
            Button(enabled=!generating && prompt.isNotBlank() && chosenFile.isNotBlank(),onClick={
                val userPrompt=prompt.trim()
                val modelFile=File(modelsDir,chosenFile)
                prompt=""
                generating=true
                history=history+(userPrompt to "Загрузка модели и генерация…")
                scope.launch {
                    var model: Any? = null
                    try {
                        val response=withContext(Dispatchers.IO) {
                            val loaded=Llama.loadModel(modelPath=modelFile.absolutePath,config=LlamaConfig(contextSize=2048,threads=2))
                            try {
                                // Pass the user's actual message as the prompt. The library applies
                                // the model's chat template; don't nest pseudo role labels inside it.
                                Llama.complete(
                                    loaded,
                                    prompt=userPrompt,
                                    systemPrompt="Ты локальный помощник NOVA. Отвечай по-русски, понятно и по существу. Не повторяй запрос. Если не знаешь ответ, честно скажи.",
                                    maxTokens=192
                                ).text
                            } finally { Llama.releaseModel(loaded) }
                        }
                        history=history.dropLast(1)+(userPrompt to response.trim())
                    } catch (e: Exception) {
                        history=history.dropLast(1)+(userPrompt to "Ошибка локального запуска: ${e.message ?: "неизвестная ошибка"}. Попробуй модель меньшего размера.")
                    } finally { generating=false }
                }
            },modifier=Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Send,null); Spacer(Modifier.width(8.dp)); Text(if(generating) "Генерация…" else "Отправить")
            }
            if(generating) LinearProgressIndicator(Modifier.fillMaxWidth())\n            if(showClearDialog) AlertDialog(onDismissRequest={showClearDialog=false}, title={Text("Очистить чат?")}, text={Text("Все сообщения в этом окне будут удалены.")}, confirmButton={TextButton(onClick={history=emptyList();showClearDialog=false}){Text("Очистить")}}, dismissButton={TextButton(onClick={showClearDialog=false}){Text("Отмена")}})
        } else {
            Text("Модели запускаются прямо на устройстве. Для работы нужен запас RAM; начинай с 0.5B.", color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(downloadMessage.isNotBlank()) Text(downloadMessage,color=MaterialTheme.colorScheme.primary)
            LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(localModels,key={it.id}) { model ->
                    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) {
                        Text(model.title,style=MaterialTheme.typography.titleMedium)
                        Text(model.size,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp)); Text(model.description); Spacer(Modifier.height(8.dp))
                        val existing=File(modelsDir,model.fileName)
                        if(existing.exists()) {
                            Text("Файл скачан: ${existing.length()/1024/1024} МБ")
                            OutlinedButton(onClick={existing.delete();refresh++}) { Icon(Icons.Rounded.DeleteOutline,null);Spacer(Modifier.width(6.dp));Text("Удалить") }
                        } else {
                            Button(onClick={
                                try {
                                    val request=DownloadManager.Request(Uri.parse(model.url)).setTitle("NOVA AI · ${model.title}")
                                        .setDescription("Загрузка модели GGUF").setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        .setAllowedOverMetered(true).setAllowedOverRoaming(false)
                                        .setDestinationInExternalFilesDir(context,Environment.DIRECTORY_DOWNLOADS,"NOVA/models/${model.fileName}")
                                    downloadManager.enqueue(request);downloadMessage="Загрузка началась. После завершения вернись сюда."
                                } catch(e:Exception) { downloadMessage="Не удалось начать загрузку: ${e.localizedMessage ?: "ошибка"}" }
                            }) { Icon(Icons.Rounded.Download,null);Spacer(Modifier.width(6.dp));Text("Скачать") }
                        }
                    } }
                }
                item { Text("Файлы модели:"); if(files.isEmpty()) Text("Пока нет скачанных моделей.") else files.forEach { Text("• ${it.name} · ${it.length()/1024/1024} МБ") } }
            }
        }
    }
}
