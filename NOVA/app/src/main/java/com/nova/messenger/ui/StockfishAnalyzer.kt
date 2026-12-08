package com.nova.messenger.ui

import fr.axl_lvy.stockfish_multiplatform.Score
import fr.axl_lvy.stockfish_multiplatform.getStockfish

data class StockfishLine(
    val multipv: Int,
    val score: String,
    val moves: String,
)

data class StockfishAnalysis(
    val bestMove: String,
    val lines: List<StockfishLine>,
)

suspend fun analyzeWithStockfish(fen: String, depth: Int = 14): StockfishAnalysis {
    val engine = getStockfish()
    engine.setOption("Threads", "2")
    engine.setOption("Hash", "64")
    engine.setOption("MultiPV", "3")
    engine.setPosition(fen = fen)
    val result = engine.search(depth = depth)
    val lines = result.info
        .filter { it.pv.isNotEmpty() }
        .groupBy { it.multiPV ?: 1 }
        .toSortedMap()
        .map { (index, infos) ->
            val info = infos.last()
            val score = when (val value = info.score) {
                is Score.Cp -> {
                    val pawns = value.centipawns / 100.0
                    (if (pawns > 0) "+" else "") + "%.2f".format(java.util.Locale.US, pawns)
                }
                is Score.Mate -> if (value.moves > 0) "#${value.moves}" else "-#${kotlin.math.abs(value.moves)}"
                null -> "—"
            }
            StockfishLine(index, score, info.pv.take(6).joinToString(" "))
        }
    return StockfishAnalysis(result.bestMove, lines)
}
