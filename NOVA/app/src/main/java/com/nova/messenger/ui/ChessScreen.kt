package com.nova.messenger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.nova.messenger.data.ChessGame
import com.nova.messenger.data.ChessMoveRecord
import com.nova.messenger.data.Graph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChessScreen(nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val myId = Graph.chats.myId
    var username by remember { mutableStateOf("") }
    var games by remember { mutableStateOf<List<ChessGame>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reviewMoves by remember { mutableStateOf<List<ChessMoveRecord>>(emptyList()) }
    var reviewIndex by remember { mutableIntStateOf(0) }
    var reviewing by remember { mutableStateOf(false) }
    var analysisBusy by remember { mutableStateOf(false) }
    var stockfishAnalysis by remember { mutableStateOf<StockfishAnalysis?>(null) }
    var liveHint by remember { mutableStateOf<StockfishAnalysis?>(null) }
    var liveHintFen by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        games = Graph.chats.myChessGames()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            runCatching { refresh() }
                .onFailure { message = it.message ?: "Не удалось загрузить партии" }
            while (true) {
                delay(2500)
                runCatching { refresh() }
            }
        }
    }

    val game = games.firstOrNull { it.id == selectedId }
    var localFen by remember(selectedId) { mutableStateOf(game?.fen ?: "") }
    LaunchedEffect(game?.fen) {
        if (game != null && !busy) localFen = game.fen
    }
    val board = remember(localFen) {
        Board().apply { if (localFen.isNotBlank()) loadFromFen(localFen) }
    }
    // Legal moves are invariant for this FEN; compute once instead of once per square.
    val legalMoves = remember(localFen) { board.legalMoves() }
    var selectedSquare by remember(selectedId, localFen) { mutableStateOf<Square?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header("Шахматы", onBack = { nav.popBackStack() })
        if (game == null) {
            Text("Пригласи друга по @username или открой существующую партию.")
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.removePrefix("@").lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(32) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("@username соперника") },
                singleLine = true,
            )
            Button(
                onClick = {
                    if (username.length !in 3..32) { message = "Введи корректный @username"; return@Button }
                    busy = true
                    scope.launch {
                        runCatching { Graph.chats.createChessGame(username) }
                            .onSuccess { id -> message = "Приглашение отправлено"; username = ""; refresh(); selectedId = id }
                            .onFailure { message = it.message ?: "Не удалось создать партию" }
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) "Создаём…" else "Пригласить в шахматы") }

            Text("Мои партии", style = MaterialTheme.typography.titleLarge)
            if (games.isEmpty()) Text("Пока партий нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
            games.forEach { item ->
                val opponent = if (item.whitePlayer == myId) item.blackPlayer else item.whitePlayer
                Card(Modifier.fillMaxWidth().clickable { selectedId = item.id; localFen = item.fen }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Партия · ${item.id.take(8)}", style = MaterialTheme.typography.titleMedium)
                        Text("Соперник: ${opponent.take(8)}…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(chessStatus(item.status))
                        if (item.status == "pending" && item.blackPlayer == myId) {
                            Button(
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        runCatching { Graph.chats.acceptChessGame(item.id); refresh(); selectedId = item.id }
                                            .onFailure { message = it.message ?: "Не удалось принять приглашение" }
                                        busy = false
                                    }
                                },
                                enabled = !busy,
                            ) { Text("Принять вызов") }
                        }
                    }
                }
            }
        } else {
            Text("Партия · ${game.id.take(8)}", style = MaterialTheme.typography.titleLarge)
            Text(chessStatus(game.status), color = MaterialTheme.colorScheme.primary)
            if (reviewing) {
                val reviewFen = reviewMoves.getOrNull(reviewIndex - 1)?.fenAfter
                    ?: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
                Text("Разбор партии", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (reviewMoves.isEmpty()) "Для этой партии история ходов ещё не сохранялась."
                    else "Ход " + reviewIndex + " из " + reviewMoves.size,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChessReviewBoard(reviewFen)
                if (Graph.settings.chessAnalysisEnabled) {
                    Button(
                        onClick = {
                            analysisBusy = true
                            stockfishAnalysis = null
                            scope.launch {
                                runCatching { analyzeWithStockfish(reviewFen, depth = 14) }
                                    .onSuccess { stockfishAnalysis = it }
                                    .onFailure { message = "Stockfish: " + (it.message ?: "ошибка анализа") }
                                analysisBusy = false
                            }
                        },
                        enabled = !analysisBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (analysisBusy) "Stockfish анализирует…" else "Анализировать Stockfish")
                    }
                    stockfishAnalysis?.let { analysis ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Stockfish 18", style = MaterialTheme.typography.titleMedium)
                                Text("Лучший ход: " + analysis.bestMove.uppercase())
                                analysis.lines.forEach { line ->
                                    Text(
                                        "Вариант ${line.multipv} · ${line.score}",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Text(line.moves.uppercase(), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "Анализ Stockfish доступен после включения в меню владельца.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { reviewIndex = (reviewIndex - 1).coerceAtLeast(0) },
                        enabled = reviewIndex > 0,
                        modifier = Modifier.weight(1f),
                    ) { Text("Назад") }
                    OutlinedButton(
                        onClick = { reviewIndex = (reviewIndex + 1).coerceAtMost(reviewMoves.size) },
                        enabled = reviewIndex < reviewMoves.size,
                        modifier = Modifier.weight(1f),
                    ) { Text("Вперёд") }
                }
                Text("История ходов", style = MaterialTheme.typography.titleMedium)
                reviewMoves.forEach { move ->
                    val side = if (move.ply % 2 == 1) "Белые" else "Чёрные"
                    ListItem(
                        headlineContent = { Text(((move.ply + 1) / 2).toString() + ". " + side) },
                        supportingContent = { Text(move.moveUci.uppercase()) },
                        trailingContent = { Text(if (move.ply == reviewIndex) "Текущий" else "") },
                        modifier = Modifier.fillMaxWidth().clickable { reviewIndex = move.ply },
                    )
                }
                Text(
                    "Оценки Best, Brilliant, Mistake и Blunder появятся после подключения шахматного движка. Сейчас NOVA сохраняет и воспроизводит ходы, но не выдаёт неподтверждённые оценки.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { reviewing = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Вернуться к партии")
                }
            } else if (game.status == "pending") {
                Text(if (game.blackPlayer == myId) "Тебя пригласили. Прими партию в списке." else "Ожидаем, пока соперник примет приглашение.")
                OutlinedButton(onClick = { selectedId = null }) { Text("К списку партий") }
            } else if (game.status == "active") {
                Text(if (board.sideToMove == Side.WHITE) "Ход белых" else "Ход чёрных")
                if ((board.sideToMove == Side.WHITE && game.whitePlayer == myId) ||
                    (board.sideToMove == Side.BLACK && game.blackPlayer == myId)) {
                    Text("Твой ход", color = MaterialTheme.colorScheme.primary)
                } else {
                    Text("Сейчас ход соперника", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                val isMyTurn =
                    (board.sideToMove == Side.WHITE && game.whitePlayer == myId) ||
                    (board.sideToMove == Side.BLACK && game.blackPlayer == myId)
                if (Graph.settings.chessAnalysisEnabled) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Подсказки Stockfish", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Секретный режим Stockfish. Подсказки отображаются только на твоём устройстве и не отправляются сопернику.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    analysisBusy = true
                                    liveHint = null
                                    liveHintFen = localFen
                                    scope.launch {
                                        runCatching { analyzeWithStockfish(localFen, depth = 14) }
                                            .onSuccess { liveHint = it }
                                            .onFailure { message = "Stockfish: " + (it.message ?: "ошибка анализа") }
                                        analysisBusy = false
                                    }
                                },
                                enabled = !analysisBusy && isMyTurn && !busy && localFen.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (analysisBusy) "Stockfish ищет ход…" else "Показать лучший ход")
                            }
                            if (!isMyTurn) {
                                Text("Подсказка будет доступна, когда наступит твой ход.", style = MaterialTheme.typography.bodySmall)
                            }
                            if (liveHint != null && liveHintFen == localFen) {
                                Text("Лучший ход: ${liveHint!!.bestMove.uppercase()}", color = MaterialTheme.colorScheme.primary)
                                liveHint!!.lines.forEach { line ->
                                    Text("Вариант ${line.multipv} · ${line.score}: ${line.moves.uppercase()}")
                                }
                            }
                        }
                    }
                }
                val blackPerspective = game.blackPlayer == myId
                val displayedRanks = if (blackPerspective) (1..8) else (8 downTo 1)
                val displayedFiles = if (blackPerspective) ('H' downTo 'A') else ('A'..'H')
                Column(
                    Modifier.fillMaxWidth().widthIn(max = 560.dp).align(Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for (rank in displayedRanks) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (file in displayedFiles) {
                                val square = Square.valueOf("$file$rank")
                                val piece = board.getPiece(square)
                                val isSelected = selectedSquare == square
                                val isLegalTarget = selectedSquare?.let { from ->
                                    legalMoves.any { it.from == from && it.to == square }
                                } ?: false
                                val light = ((rank + (file - 'A')) % 2 == 0)
                                val base = if (light) Color(0xFFE8DCC7) else Color(0xFF78936A)
                                val fill = when {
                                    isSelected -> Color(0xFFFFD54F)
                                    isLegalTarget -> Color(0xFF9BCB8C)
                                    else -> base
                                }
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f)
                                        .background(fill, RoundedCornerShape(3.dp))
                                        .then(if (isSelected) Modifier.border(2.dp, Color(0xFF7A5A00), RoundedCornerShape(3.dp)) else Modifier)
                                        .clickable {
                                            if (busy) return@clickable
                                            val from = selectedSquare
                                            if (from == null) {
                                                val ownPiece = piece != Piece.NONE &&
                                                    ((board.sideToMove == Side.WHITE && piece.getPieceSide() == Side.WHITE) ||
                                                     (board.sideToMove == Side.BLACK && piece.getPieceSide() == Side.BLACK))
                                                if (ownPiece) selectedSquare = square
                                            } else {
                                                val candidates = legalMoves.filter { it.from == from && it.to == square }
                                                val move = candidates.firstOrNull { it.promotion == Piece.WHITE_QUEEN || it.promotion == Piece.BLACK_QUEEN }
                                                    ?: candidates.firstOrNull()
                                                if (move != null) {
                                                    val oldFen = localFen
                                                    val nextBoard = Board().apply { loadFromFen(oldFen) }
                                                    if (nextBoard.isMoveLegal(move, true)) {
                                                        nextBoard.doMove(move)
                                                        val nextFen = nextBoard.fen
                                                        val result = when {
                                                            nextBoard.isMated() -> if (nextBoard.sideToMove == Side.WHITE) "black_won" else "white_won"
                                                            nextBoard.isDraw || nextBoard.isStaleMate -> "draw"
                                                            else -> "active"
                                                        }
                                                        selectedSquare = null
                                                        busy = true
                                                        scope.launch {
                                                            runCatching {
                                                                Graph.chats.submitChessMove(game.id, oldFen, nextFen, move.toString(), result)
                                                                localFen = nextFen
                                                                refresh()
                                                            }.onFailure { message = it.message ?: "Ход не сохранён. Обнови партию." }
                                                            busy = false
                                                        }
                                                    }
                                                } else if (piece != Piece.NONE &&
                                                    ((board.sideToMove == Side.WHITE && piece.getPieceSide() == Side.WHITE) ||
                                                     (board.sideToMove == Side.BLACK && piece.getPieceSide() == Side.BLACK))) {
                                                    selectedSquare = square
                                                } else selectedSquare = null
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        piece.fanSymbol,
                                        color = if (piece == Piece.NONE) Color.Transparent else Color(0xFF161616),
                                        fontSize = 40.sp,
                                        lineHeight = 40.sp,
                                    )
                                }
                            }
                        }
                    }
                }
                Text("Выбор пешки на последней горизонтали автоматически превращается в ферзя.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            runCatching { Graph.chats.resignChessGame(game.id); refresh() }
                                .onFailure { message = it.message ?: "Не удалось завершить партию" }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Сдаться") }
            } else {
                Text("Партия завершена.")
                OutlinedButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            runCatching { Graph.chats.chessGameMoves(game.id) }
                                .onSuccess {
                                    reviewMoves = it
                                    reviewIndex = 0
                                    reviewing = true
                                }
                                .onFailure { message = it.message ?: "Не удалось загрузить историю ходов" }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Разобрать партию") }
                OutlinedButton(onClick = { selectedId = null }) { Text("К списку партий") }
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

private fun chessStatus(status: String): String = when (status) {
    "pending" -> "Ожидает ответа"
    "active" -> "Идёт партия"
    "white_won" -> "Победили белые"
    "black_won" -> "Победили чёрные"
    "draw" -> "Ничья"
    "cancelled" -> "Отменена"
    else -> status
}


@Composable
private fun ChessReviewBoard(fen: String) {
    val board = remember(fen) { Board().apply { loadFromFen(fen) } }
    Column(
        Modifier.fillMaxWidth().widthIn(max = 560.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (rank in 8 downTo 1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (file in 'A'..'H') {
                    val piece = board.getPiece(Square.valueOf("$file$rank"))
                    val light = ((rank + (file - 'A')) % 2 == 0)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .background(if (light) Color(0xFFE8DCC7) else Color(0xFF78936A), RoundedCornerShape(3.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            piece.fanSymbol,
                            color = if (piece == Piece.NONE) Color.Transparent else Color(0xFF161616),
                            fontSize = 34.sp,
                            lineHeight = 34.sp,
                        )
                    }
                }
            }
        }
    }
}
