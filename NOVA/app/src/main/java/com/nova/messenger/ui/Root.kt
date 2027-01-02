package com.nova.messenger.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavHostController
import com.nova.messenger.data.Graph
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NovaRoot() {
    if (!Graph.configured) { SetupNeeded(); return }
    var welcomeDone by rememberSaveable { mutableStateOf(false) }
    val status by Graph.client.auth.sessionStatus.collectAsState()
    val stage = when {
        !welcomeDone -> "welcome"
        status is SessionStatus.Initializing -> "splash"
        status is SessionStatus.Authenticated -> "main"
        else -> "auth"
    }
    AnimatedContent(
        stage, label = "stage",
        transitionSpec = { (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.985f)) togetherWith fadeOut(tween(180)) },
    ) { s ->
        when (s) {
            "welcome" -> WelcomeClockScreen(onStart = { welcomeDone = true })
            "splash" -> SplashScreen()
            "auth" -> AuthScreen()
            else -> AppBackground { Box(Modifier.fillMaxSize().systemBarsPadding().imePadding(), Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 1100.dp).fillMaxSize()) { MainNav() } } }
        }
    }
}

@Composable
fun SetupNeeded() = AppBackground {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), verticalArrangement = Arrangement.Center) {
        GradientTitle("NOVA", 40)
        Spacer(Modifier.height(16.dp))
        Text("Backend не настроен", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Создайте файл local.properties в корне проекта и укажите supabase.url и supabase.anon.key " +
            "(см. README.md), затем пересоберите приложение.")
    }
}

@Composable
fun SplashScreen() {
    val inf = rememberInfiniteTransition(label = "splash")
    val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "rot")
    val scale = remember { Animatable(0.5f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 90f)) }
        alpha.animateTo(1f, tween(700))
    }
    Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
        Canvas(Modifier.size(190.dp).scale(scale.value).rotate(rot)) {
            drawArc(
                color = Color.White.copy(alpha = 0.75f),
                startAngle = 0f, sweepAngle = 270f, useCenter = false,
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Column(Modifier.alpha(alpha.value).scale(scale.value), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("NOVA", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp)
            Text("messenger", color = Color(0xFF8A8A8A), letterSpacing = 4.sp, fontSize = 13.sp)
        }
    }
}

@Composable
fun WelcomeClockScreen(onStart: () -> Unit) {
    var time by remember { mutableStateOf(java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())) }
    var date by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            val now = java.util.Date()
            time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now)
            date = java.text.SimpleDateFormat("EEEE, d MMMM", java.util.Locale.getDefault()).format(now)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
            delay(1000)
        }
    }
    val pulse = rememberInfiniteTransition(label = "welcome-pulse")
    val glow by pulse.animateFloat(
        initialValue = 0.35f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow",
    )
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.48f)
            drawCircle(Color.White.copy(alpha = 0.025f), size.minDimension * 0.43f, c, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.04f), size.minDimension * 0.34f, c, style = Stroke(1.dp.toPx()))
            drawLine(Color.White.copy(alpha = 0.10f), Offset(size.width * 0.08f, size.height * 0.17f), Offset(size.width * 0.92f, size.height * 0.17f), 1.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.10f), Offset(size.width * 0.08f, size.height * 0.80f), Offset(size.width * 0.92f, size.height * 0.80f), 1.dp.toPx())
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("N O V A", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 5.sp)
                Spacer(Modifier.height(8.dp))
                Text("YOUR SPACE TO CONNECT", color = Color(0xFF777777), fontSize = 9.sp, letterSpacing = 2.5.sp)
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(date.uppercase(java.util.Locale.getDefault()), color = Color(0xFF8A8A8A), fontSize = 10.sp, letterSpacing = 2.2.sp)
                Spacer(Modifier.height(18.dp))
                DotMatrixClock(time, glow)
                Spacer(Modifier.height(22.dp))
                Text("ВСЁ НАЧИНАЕТСЯ ЗДЕСЬ", color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp, letterSpacing = 2.sp)
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    contentColor = Color.Black,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("НАЧАТЬ", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("NOVA MESSENGER", color = Color(0xFF555555), fontSize = 9.sp, letterSpacing = 2.sp)
            }
        }
    }
}

@Composable
private fun DotMatrixClock(value: String, glow: Float) {
    val glyphs = remember {
        mapOf(
            '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
            '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
            '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
            '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
            '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
            '5' to listOf("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
            '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
            '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
            '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
            '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
            ':' to listOf("00000", "00100", "00100", "00000", "00100", "00100", "00000"),
        )
    }
    Canvas(Modifier.fillMaxWidth().height(112.dp).padding(horizontal = 2.dp)) {
        val cell = size.width / (value.length * 6f)
        val radius = cell * 0.22f
        val top = (size.height - cell * 7f) / 2f
        var column = 0
        value.forEach { ch ->
            val rows = glyphs[ch] ?: glyphs['0']!!
            rows.forEachIndexed { row, pattern ->
                pattern.forEachIndexed { col, bit ->
                    if (bit == '1') {
                        drawCircle(
                            color = Color.White.copy(alpha = glow),
                            radius = radius,
                            center = Offset((column + col + 0.5f) * cell, top + (row + 0.5f) * cell),
                        )
                    }
                }
            }
            column += 6
        }
    }
}

@Composable
fun MainNav() {
    val nav = rememberNavController()
    LaunchedEffect(Unit) { Graph.chats.start() }
    val pending = Graph.pendingChatId
    LaunchedEffect(pending) { pending?.let { nav.navigate("chat/$it"); Graph.pendingChatId = null } }
    NavHost(
        nav, "tabs",
        enterTransition = { slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(220)) },
        exitTransition = { slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 5 } + fadeOut(tween(160)) },
        popEnterTransition = { slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 5 } + fadeIn(tween(220)) },
        popExitTransition = { slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(160)) },
    ) {
        composable("tabs") { TabsScreen(nav) }
        composable("chat/{id}") { ChatScreen(it.arguments!!.getString("id")!!, nav) }
        composable("settings/{page}") { SettingsScreen(it.arguments!!.getString("page")!!, nav) }
        composable("owner") { OwnerScreen(nav) }
        composable("stars") { StarsScreen(nav) }
        composable("chess") { ChessScreen(nav) }
        composable("ai") { NovaAiScreen(onBack = { nav.popBackStack() }) }
    }
}

private data class TabItem(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun TabsScreen(nav: NavHostController) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val items = listOf(
        TabItem("Чаты", Icons.Rounded.ChatBubble), TabItem("Контакты", Icons.Rounded.People),
        TabItem("Premium", Icons.Rounded.WorkspacePremium), TabItem("Профиль", Icons.Rounded.Person), TabItem("Медиа", Icons.Rounded.Collections),
    )
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 1.dp, shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
                        .clip(RoundedCornerShape(28.dp))
                ) {
                    Row(
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha=.28f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { i, item ->
                            val selected = tab == i
                            val scale by animateFloatAsState(if (selected) 1.08f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "navScale")
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                    .clickable { tab = i }.scale(scale)
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f) else Color.Transparent)
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(item.icon, item.label, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                                Text(item.label, fontSize = 10.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
    ) { pad ->
        AnimatedContent(
            tab, Modifier.padding(pad), label = "tabs",
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(300)) { dir * it / 4 } + fadeIn(tween(300))) togetherWith
                    (slideOutHorizontally(tween(300)) { -dir * it / 4 } + fadeOut(tween(150)))
            },
        ) { t ->
            when (t) { 0 -> ChatsTab(nav); 1 -> ContactsTab(nav); 2 -> PremiumTab(); 3 -> ProfileTab(nav); else -> StoriesChannelsScreen() }
        }
    }
}
