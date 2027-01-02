package com.nova.messenger.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.nova.messenger.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class ChatsViewModel : ViewModel() {
    val chats = Graph.db.dao().chats().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    var query by mutableStateOf(""); var searching by mutableStateOf(false)
    var results by mutableStateOf<List<Message>>(emptyList())
    private var job: Job? = null
    init { refresh() }
    fun refresh() { viewModelScope.launch { runCatching { Graph.chats.refreshChats() } } }
    fun onQuery(q: String) {
        query = q; job?.cancel()
        if (q.length < 2) { results = emptyList(); return }
        job = viewModelScope.launch { delay(300); results = runCatching { Graph.chats.searchMessages(q) }.getOrDefault(emptyList()) }
    }
}

@Composable
fun ChatsTab(nav: NavHostController) {
    val vm: ChatsViewModel = viewModel()
    val chats by vm.chats.collectAsState()
    var filter by remember { mutableIntStateOf(0) }
    val shown = chats.filter { chat ->
        (vm.query.isBlank() || (chat.title ?: "").contains(vm.query, true)) &&
        (filter == 0 || (filter == 1 && !chat.isGroup) || (filter == 2 && chat.isGroup))
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start=20.dp,end=14.dp,top=14.dp,bottom=10.dp),
            verticalAlignment=Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("NOVA", fontSize=27.sp, fontWeight=FontWeight.Bold, letterSpacing=(-0.6).sp)
                Text("Мессенджер · на связи", fontSize=12.sp, color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                shape=CircleShape,
                color=MaterialTheme.colorScheme.surface.copy(alpha=.62f),
                modifier=Modifier.size(42.dp).border(1.dp, Color.White.copy(alpha=.16f), CircleShape)
            ) {
                IconButton({ vm.searching = !vm.searching; if (!vm.searching) vm.onQuery("") }) {
                    Icon(if(vm.searching) Icons.Rounded.Close else Icons.Rounded.Search, "Поиск")
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape=CircleShape,
                color=MaterialTheme.colorScheme.surface.copy(alpha=.62f),
                modifier=Modifier.size(42.dp).border(1.dp, Color.White.copy(alpha=.16f), CircleShape)
            ) { IconButton({ nav.navigate("settings/privacy") }) { Icon(Icons.Rounded.MoreVert, "Меню") } }
        }
        Surface(
            Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp)
                .border(1.dp, Color.White.copy(alpha=.18f), RoundedCornerShape(16.dp)),
            shape=RoundedCornerShape(16.dp),
            color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.48f),
            shadowElevation=8.dp
        ) {
            Row(Modifier.padding(horizontal=12.dp), verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint=MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                androidx.compose.material3.TextField(
                    value=vm.query, onValueChange=vm::onQuery,
                    placeholder={ Text("Поиск чатов и сообщений") },
                    modifier=Modifier.weight(1f),
                    singleLine=true,
                    colors=TextFieldDefaults.colors(
                        focusedContainerColor=Color.Transparent, unfocusedContainerColor=Color.Transparent,
                        disabledContainerColor=Color.Transparent, focusedIndicatorColor=Color.Transparent,
                        unfocusedIndicatorColor=Color.Transparent, cursorColor=MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("Все","Личные","Группы").forEachIndexed { index,label ->
                FilterChip(
                    selected=filter==index,onClick={filter=index},label={Text(label)},
                    shape=RoundedCornerShape(18.dp),
                    colors=FilterChipDefaults.filterChipColors(
                        selectedContainerColor=MaterialTheme.colorScheme.primary.copy(alpha=.20f),
                        selectedLabelColor=MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding=PaddingValues(start=9.dp,end=9.dp,bottom=14.dp)) {
            items(shown,key={it.id}) { chat ->
                Column {
                    ChatRow(
                        chat,
                        Modifier.animateItem(
                            fadeInSpec = tween(180, easing = FastOutSlowInEasing),
                            fadeOutSpec = tween(130, easing = FastOutSlowInEasing),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
                        ),
                    ) { nav.navigate("chat/${chat.id}") }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f), modifier = Modifier.padding(start = 80.dp, end = 14.dp))
                }
            }
            if(vm.results.isNotEmpty()){
                item { Text("Найденные сообщения",Modifier.padding(16.dp),fontWeight=FontWeight.SemiBold) }
                items(vm.results,key={"m"+it.id}){m->
                    val title=chats.firstOrNull{it.id==m.chatId}?.title ?: "Чат"
                    Column(Modifier.fillMaxWidth().clickable{nav.navigate("chat/${m.chatId}")}.padding(horizontal=18.dp,vertical=10.dp)){
                        Text(title,fontWeight=FontWeight.SemiBold)
                        Text(m.body ?: "",maxLines=2,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if(shown.isEmpty()&&vm.results.isEmpty()) item { EmptyState("Пока нет чатов","Найдите людей во вкладке «Контакты» и напишите первое сообщение") }
        }
    }
}

@Composable
private fun ChatRow(c: Chat, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick=onClick)
            .padding(horizontal=14.dp, vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically
    ) {
        Box {
            Avatar(c.avatarUrl,c.title ?: "?",52.dp)
            if(c.unread>0) Box(Modifier.align(Alignment.BottomEnd).size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).border(2.dp,MaterialTheme.colorScheme.background,CircleShape))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(c.title ?: "Чат",fontWeight=FontWeight.SemiBold,fontSize=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(c.lastBody ?: "Нет сообщений",color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=13.sp)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(fmtTime(c.lastAt),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(c.unread>0) Box(Modifier.defaultMinSize(minWidth=21.dp,minHeight=21.dp).clip(CircleShape).background(NovaGradient).padding(horizontal=6.dp),Alignment.Center) {
                Text(if(c.unread>99)"99+" else c.unread.toString(),color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
            }
        }
    }
}
// ======================= КОНТАКТЫ =======================
class ContactsViewModel : ViewModel() {
    var query by mutableStateOf(""); var users by mutableStateOf<List<Profile>>(emptyList())
    var error by mutableStateOf<String?>(null)
    private var job: Job? = null
    fun onQuery(q: String) {
        query = q; job?.cancel()
        if (q.trim().length < 2) { users = emptyList(); return }
        job = viewModelScope.launch { delay(300); users = runCatching { Graph.chats.searchUsers(q) }.getOrDefault(emptyList()) }
    }
    fun open(userId: String, go: (String) -> Unit) = viewModelScope.launch {
        runCatching { Graph.chats.openDm(userId) }.onSuccess(go).onFailure { error = it.message }
    }
    fun createGroup(title: String, ids: List<String>, go: (String) -> Unit) = viewModelScope.launch {
        runCatching { Graph.chats.createGroup(title, ids) }.onSuccess(go).onFailure { error = it.message }
    }
}

@Composable
fun ContactsTab(nav: NavHostController) {
    val vm: ContactsViewModel = viewModel()
    val chats by Graph.db.dao().chats().collectAsState(emptyList())
    var groupDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Header("Контакты", actions = { IconButton({ groupDialog = true }) { Icon(Icons.Rounded.GroupAdd, "Новая группа") } })
        NovaField(vm.query, vm::onQuery, "Поиск по имени или @username", Modifier.padding(horizontal = 16.dp), leading = Icons.Rounded.Search)
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (vm.query.trim().length >= 2) {
                items(vm.users, key = { it.id }) { u -> UserRow(u) { vm.open(u.id) { nav.navigate("chat/$it") } } }
                if (vm.users.isEmpty()) item { EmptyState("Никого не найдено", "Проверьте написание имени или @username") }
            } else {
                val dms = chats.filter { !it.isGroup }
                item { Text("Ваши собеседники", Modifier.padding(16.dp, 12.dp), color = Cyan, fontWeight = FontWeight.SemiBold) }
                items(dms, key = { it.id }) { c ->
                    Row(Modifier.fillMaxWidth().clickable { nav.navigate("chat/${c.id}") }.padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(c.avatarUrl, c.title ?: "?", 44.dp); Spacer(Modifier.width(12.dp)); Text(c.title ?: "", fontWeight = FontWeight.Medium)
                    }
                }
                if (dms.isEmpty()) item { EmptyState("Здесь пока пусто", "Введите имя или @username, чтобы найти человека") }
            }
        }
    }
    if (groupDialog) GroupDialog(vm, { groupDialog = false }) { nav.navigate("chat/$it") }
}

@Composable
private fun UserRow(u: Profile, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().pressScale(onClick = onClick).padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ProfileAvatar(u, 48.dp); Spacer(Modifier.width(12.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(u.displayName, fontWeight = FontWeight.SemiBold)
                if (u.isPremium) { Spacer(Modifier.width(4.dp)); PremiumBadge() }
            }
            Text("@${u.username}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}

@Composable
private fun GroupDialog(vm: ContactsViewModel, onClose: () -> Unit, go: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    val picked = remember { mutableStateMapOf<String, Profile>() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Новая группа") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NovaField(title, { title = it }, "Название группы")
                NovaField(vm.query, vm::onQuery, "Найти участников")
                LazyColumn(Modifier.heightIn(max = 220.dp)) {
                    items(vm.users, key = { it.id }) { u ->
                        Row(Modifier.fillMaxWidth().clickable { if (picked.remove(u.id) == null) picked[u.id] = u }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(picked.containsKey(u.id), { if (picked.remove(u.id) == null) picked[u.id] = u })
                            Text("${u.displayName} (@${u.username})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (picked.isNotEmpty()) Text("Выбрано: ${picked.size}", color = Cyan)
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && picked.isNotEmpty(), onClick = {
                vm.createGroup(title, picked.keys.toList(), go); onClose()
            }) { Text("Создать") }
        },
        dismissButton = { TextButton(onClose) { Text("Отмена") } },
    )
}
