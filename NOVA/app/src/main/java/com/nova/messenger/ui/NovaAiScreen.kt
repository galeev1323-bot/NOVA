package com.nova.messenger.ui

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class LocalModel(val id:String,val title:String,val description:String,val size:String,val url:String,val fileName:String)
private val localModels=listOf(
 LocalModel("qwen05","Qwen 2.5 · 0.5B · Q4_K_M","Компактная модель для простых запросов.","~400 МБ","https://huggingface.co/bartowski/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct-Q4_K_M.gguf","Qwen2.5-0.5B-Instruct-Q4_K_M.gguf"),
 LocalModel("qwen15","Qwen 2.5 · 1.5B · Q4_K_M","Более крупная модель, требующая больше памяти.","~1 ГБ","https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/Qwen2.5-1.5B-Instruct-Q4_K_M.gguf","Qwen2.5-1.5B-Instruct-Q4_K_M.gguf"),
 LocalModel("qwen3","Qwen 2.5 · 3B · Q4_K_M","Для устройств с достаточной свободной RAM.","~2 ГБ","https://huggingface.co/bartowski/Qwen2.5-3B-Instruct-GGUF/resolve/main/Qwen2.5-3B-Instruct-Q4_K_M.gguf","Qwen2.5-3B-Instruct-Q4_K_M.gguf")
)

@Composable
fun NovaAiScreen(onBack:()->Unit){
 val context=LocalContext.current
 val dm=remember(context){context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager}
 val scope=rememberCoroutineScope()
 var prompt by remember{mutableStateOf("")}
 var history by remember{mutableStateOf(listOf<Pair<String,String>>())}
 var tab by remember{mutableIntStateOf(0)}
 var message by remember{mutableStateOf("")}
 var refresh by remember{mutableIntStateOf(0)}
 var chosen by remember{mutableStateOf("")}
 var generating by remember{mutableStateOf(false)}
 var modelMenu by remember{mutableStateOf(false)}
 var clearDialog by remember{mutableStateOf(false)}
 val dir=remember(context){File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"NOVA/models").apply{mkdirs()}}
 val files=remember(refresh,dir){dir.listFiles()?.filter{it.isFile&&it.name.endsWith(".gguf")}?:emptyList()}
 LaunchedEffect(files,chosen){if(chosen.isBlank()||files.none{it.name==chosen})chosen=files.firstOrNull()?.name?:""}
 Column(Modifier.fillMaxSize().padding(horizontal=14.dp,vertical=10.dp)){
  Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
   Header("NOVA AI",onBack=onBack);Spacer(Modifier.weight(1f))
   IconButton(onClick={clearDialog=true},enabled=history.isNotEmpty()){Icon(Icons.Rounded.DeleteOutline,"Очистить чат")}
  }
  TabRow(selectedTabIndex=tab){Tab(tab==0,{tab=0},text={Text("Чат")});Tab(tab==1,{tab=1},text={Text("Модели")})}
  if(tab==0){
   if(files.isNotEmpty()) Box(Modifier.padding(top=10.dp)){
    OutlinedButton(onClick={modelMenu=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp)){Text("Модель · "+chosen.substringBefore(".gguf").replace("-"," "))}
    DropdownMenu(modelMenu,{modelMenu=false}){files.forEach{f->DropdownMenuItem(text={Text(f.name)},onClick={chosen=f.name;modelMenu=false})}}
   }else Card(Modifier.fillMaxWidth().padding(top=10.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){Text("Сначала скачай модель во вкладке «Модели».",modifier=Modifier.padding(14.dp))}
   LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    if(history.isEmpty())item{Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){Text("NOVA AI",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Spacer(Modifier.height(6.dp));Text("Локальный чат",color=MaterialTheme.colorScheme.onSurfaceVariant);Text("Ответы формируются на устройстве",color=MaterialTheme.colorScheme.onSurfaceVariant)}}
    items(history){(q,a)->
     Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.End){Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),shape=RoundedCornerShape(20.dp,20.dp,6.dp,20.dp),modifier=Modifier.widthIn(max=560.dp)){Text(q,Modifier.padding(14.dp))}}
     Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.Start){Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant),shape=RoundedCornerShape(20.dp,20.dp,20.dp,6.dp),modifier=Modifier.widthIn(max=600.dp)){Text(a,Modifier.padding(14.dp))}}
    }
   }
   Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surfaceVariant){
    Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
     OutlinedTextField(prompt,{prompt=it},Modifier.weight(1f),placeholder={Text("Написать NOVA AI…")},minLines=1,maxLines=4,enabled=!generating,shape=RoundedCornerShape(20.dp),colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=MaterialTheme.colorScheme.surfaceVariant))
     Spacer(Modifier.width(6.dp))
     IconButton(onClick={
      val userText=prompt.trim();val file=File(dir,chosen);prompt="";generating=true;history=history+(userText to "Думаю…")
      scope.launch{try{val answer=withContext(Dispatchers.IO){if(!file.exists()||file.length()<100_000_000L)throw IllegalStateException("Файл модели отсутствует или слишком мал. Удали и скачай модель заново.");val loaded=Llama.loadModel(modelPath=file.absolutePath,config=LlamaConfig(contextSize=2048,threads=2));try{val recent=history.dropLast(1).takeLast(3).joinToString("\\n"){(q,a)->"<|im_start|>user\\n$q<|im_end|>\\n<|im_start|>assistant\\n$a<|im_end|>"};val full="<|im_start|>system\\nТы локальный помощник NOVA. Отвечай по-русски, ясно, дружелюбно и по существу. Не выдумывай факты.<|im_end|>\\n"+(if(recent.isBlank())"" else recent+"\\n")+"<|im_start|>user\\n$userText<|im_end|>\\n<|im_start|>assistant\\n";Llama.complete(loaded,prompt=full,maxTokens=192).text}finally{Llama.releaseModel(loaded)}};val clean=answer.trim();val letters=clean.count{it.isLetter()};if(clean.length>20&&letters.toDouble()/clean.length<0.25)throw IllegalStateException("Модель выдала некорректный текст. Проверь файл GGUF и шаблон модели.");history=history.dropLast(1)+(userText to clean)}catch(e:Exception){history=history.dropLast(1)+(userText to "Ошибка запуска модели: ${e.message?: "неизвестная ошибка"}")}finally{generating=false}}
     },enabled=!generating&&prompt.isNotBlank()&&chosen.isNotBlank()){Icon(Icons.Rounded.Send,"Отправить",tint=MaterialTheme.colorScheme.primary)}
    }
   }
   if(generating)LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=4.dp))
  }else{
   Text("Модели для офлайн-работы",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=12.dp))
   Text("Выбери модель с учётом свободной памяти устройства.",color=MaterialTheme.colorScheme.onSurfaceVariant)
   if(message.isNotBlank())Text(message,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(vertical=8.dp))
   LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(vertical=10.dp)){
    items(localModels,key={it.id}){m->Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp)){Column(Modifier.padding(16.dp)){
     Text(m.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold);Text(m.size,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge);Spacer(Modifier.height(8.dp));Text(m.description,color=MaterialTheme.colorScheme.onSurfaceVariant)
     Spacer(Modifier.height(12.dp));val existing=File(dir,m.fileName)
     if(existing.exists()&&existing.length()>100_000_000L){Text("Файл найден · ${existing.length()/1024/1024} МБ",color=MaterialTheme.colorScheme.primary);OutlinedButton(onClick={existing.delete();refresh++}){Icon(Icons.Rounded.DeleteOutline,null);Spacer(Modifier.width(8.dp));Text("Удалить модель")}}
     else Button(onClick={try{if(existing.exists())existing.delete();val req=DownloadManager.Request(Uri.parse(m.url)).setTitle("NOVA AI · ${m.title}").setDescription("Загрузка GGUF").setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setAllowedOverMetered(true).setAllowedOverRoaming(false).setDestinationInExternalFilesDir(context,Environment.DIRECTORY_DOWNLOADS,"NOVA/models/${m.fileName}");dm.enqueue(req);message="Загрузка началась. После завершения обнови экран."}catch(e:Exception){message="Ошибка загрузки: ${e.localizedMessage?: "ошибка"}"}}){Icon(Icons.Rounded.Download,null);Spacer(Modifier.width(8.dp));Text("Скачать")}}
    }}
    item{Text("Загруженные модели",style=MaterialTheme.typography.titleMedium);if(files.isEmpty())Text("Пока ни одной модели.")else files.forEach{Text("• ${it.name} · ${it.length()/1024/1024} МБ")};OutlinedButton(onClick={refresh++}){Icon(Icons.Rounded.Refresh,null);Spacer(Modifier.width(8.dp));Text("Обновить список")}}
   }
  }
 }
 if(clearDialog)AlertDialog(onDismissRequest={clearDialog=false},title={Text("Очистить чат?")},text={Text("Удалить все сообщения в текущем чате?")},confirmButton={TextButton(onClick={history=emptyList();clearDialog=false}){Text("Удалить")}},dismissButton={TextButton(onClick={clearDialog=false}){Text("Отмена")}})
}