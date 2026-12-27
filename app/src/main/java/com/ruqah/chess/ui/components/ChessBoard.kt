package com.ruqah.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruqah.chess.domain.engine.BoardState
import com.ruqah.chess.domain.engine.Move
import com.ruqah.chess.ui.theme.BlunderColor
import com.ruqah.chess.ui.theme.LocalRuqahColors
import kotlin.math.abs

fun pieceGlyph(piece: Int, style: String): String {
    val a = abs(piece)
    return if (style == "CERAMIC") when (a) { 1 -> "♟"; 2 -> "♞"; 3 -> "♝"; 4 -> "♜"; 5 -> "♛"; 6 -> "♚"; else -> "" }
    else when (a) { 1 -> "♙"; 2 -> "♘"; 3 -> "♗"; 4 -> "♖"; 5 -> "♕"; 6 -> "♔"; else -> "" }
}

@Composable
fun ChessBoardCanvas(
    board: BoardState,
    modifier: Modifier = Modifier,
    flipped: Boolean = false,
    selected: Int = -1,
    legalTargets: List<Move> = emptyList(),
    lastMove: Move? = null,
    hintMove: Move? = null,
    xRay: Boolean = false,
    colorblind: Boolean = false,
    rotateOpponent: Boolean = false,
    pieceStyle: String = "HERITAGE",
    interactive: Boolean = true,
    onSquareTap: (Int) -> Unit = {},
    onDragMove: (Int, Int) -> Unit = { _, _ -> }
) {
    val c = LocalRuqahColors.current
    var dragFrom by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).border(2.dp, c.accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))) {
            val cell = maxWidth / 8
            Column(Modifier.fillMaxSize()) {
                for (displayRow in 0..7) {
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        for (displayCol in 0..7) {
                            val row = if (flipped) 7 - displayRow else displayRow
                            val col = if (flipped) 7 - displayCol else displayCol
                            val sq = row * 8 + col
                            val piece = board.squares[sq]
                            val isLight = (row + col) % 2 == 0
                            val isTarget = legalTargets.any { it.to == sq }
                            val isCapture = isTarget && (board.squares[sq] != 0 || legalTargets.any { it.to == sq && it.isEnPassant })
                            val inCheckSq = abs(piece) == 6 && board.inCheck(piece > 0)
                            val undefended = xRay && piece != 0 && board.isAttacked(sq, piece < 0) && !board.isAttacked(sq, piece > 0)
                            Box(
                                Modifier.weight(1f).aspectRatio(1f)
                                    .background(
                                        when {
                                            inCheckSq -> BlunderColor.copy(alpha = 0.75f)
                                            sq == selected -> c.accent.copy(alpha = 0.75f)
                                            lastMove != null && (sq == lastMove.from || sq == lastMove.to) -> c.primary.copy(alpha = 0.45f)
                                            hintMove != null && (sq == hintMove.from || sq == hintMove.to) -> Color(0xFF06B6D4).copy(alpha = 0.55f)
                                            isLight -> c.boardLight
                                            else -> c.boardDark
                                        }
                                    )
                                    .then(if (interactive) Modifier.clickable { onSquareTap(sq) } else Modifier)
                                    .pointerInput(sq, interactive) {
                                        if (!interactive) return@pointerInput
                                        detectDragGestures(
                                            onDragStart = { dragFrom = sq; dragOffset = Offset.Zero },
                                            onDrag = { change, amount -> change.consume(); dragOffset += amount },
                                            onDragEnd = {
                                                val cellPx = size.width.toFloat()
                                                val dCol = (dragOffset.x / cellPx).toInt() + if (dragOffset.x % cellPx > cellPx / 2) 1 else if (dragOffset.x % cellPx < -cellPx / 2) -1 else 0
                                                val dRow = (dragOffset.y / cellPx).toInt() + if (dragOffset.y % cellPx > cellPx / 2) 1 else if (dragOffset.y % cellPx < -cellPx / 2) -1 else 0
                                                val sign = if (flipped) -1 else 1
                                                val targetRow = row + dRow * sign
                                                val targetCol = col + dCol * sign
                                                if (targetRow in 0..7 && targetCol in 0..7 && dragFrom >= 0) onDragMove(dragFrom, targetRow * 8 + targetCol)
                                                dragFrom = -1; dragOffset = Offset.Zero
                                            },
                                            onDragCancel = { dragFrom = -1; dragOffset = Offset.Zero }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (col == if (flipped) 7 else 0) Text(
                                    text = "${8 - row}", fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                    color = if (isLight) c.boardDark else c.boardLight,
                                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                                )
                                if (row == if (flipped) 0 else 7) Text(
                                    text = "${'a' + col}", fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                    color = if (isLight) c.boardDark else c.boardLight,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                                )
                                if (piece != 0) {
                                    val whitePiece = piece > 0
                                    Text(
                                        text = pieceGlyph(piece, pieceStyle),
                                        fontSize = (cell.value * 0.78f).sp,
                                        textAlign = TextAlign.Center,
                                        color = if (whitePiece) Color(0xFFFFFBF0) else Color(0xFF17110C),
                                        modifier = Modifier.rotate(if (rotateOpponent && !whitePiece) 180f else 0f)
                                    )
                                }
                                if (isTarget && !isCapture) Box(Modifier.size(cell * 0.30f).clip(CircleShape).background(c.primary.copy(alpha = 0.55f)))
                                if (isCapture) Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                                    drawCircle(color = BlunderColor, style = Stroke(width = 5f))
                                    if (colorblind) drawCircle(color = c.accent, radius = size.minDimension / 5f, style = Stroke(width = 3f))
                                }
                                if (undefended) Text("!", color = BlunderColor, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp))
                                if (colorblind && hintMove != null && sq == hintMove.to) Text("★", color = c.accent, fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomStart).padding(2.dp))
                            }
                        }
                    }
                }
            }
            if (hintMove != null) {
                Canvas(Modifier.fillMaxSize()) {
                    fun center(sq: Int): Offset {
                        val r = sq / 8; val col = sq % 8
                        val dr = if (flipped) 7 - r else r; val dc = if (flipped) 7 - col else col
                        return Offset((dc + 0.5f) * size.width / 8f, (dr + 0.5f) * size.height / 8f)
                    }
                    drawLine(color = Color(0xFF06B6D4), start = center(hintMove.from), end = center(hintMove.to), strokeWidth = 10f)
                    drawCircle(color = Color(0xFF06B6D4), radius = 16f, center = center(hintMove.to))
                }
            }
        }
    }
}

@Composable
fun MiniBoard(fen: String, modifier: Modifier = Modifier) {
    val board = remember(fen) { BoardState.fromFen(fen).getOrElse { BoardState.start() } }
    ChessBoardCanvas(board = board, modifier = modifier, interactive = false)
}
