package com.ruqah.chess.domain.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

// Piece codes: sign = color (+ white, - black), abs: 1 pawn 2 knight 3 bishop 4 rook 5 queen 6 king
data class Move(val from: Int, val to: Int, val promotion: Int = 0, val isCastle: Boolean = false, val isEnPassant: Boolean = false) {
    fun uci(): String = sqName(from) + sqName(to) + if (promotion != 0) "nbrq"[promotion - 2].toString() else ""
    companion object { fun sqName(s: Int) = "${'a' + (s % 8)}${8 - (s / 8)}" }
}

class BoardState(
    val squares: IntArray = IntArray(64),
    var whiteToMove: Boolean = true,
    var castling: Int = 15, // 1 WK 2 WQ 4 BK 8 BQ
    var enPassant: Int = -1,
    var halfmove: Int = 0,
    var fullmove: Int = 1
) {
    fun copy(): BoardState = BoardState(squares.copyOf(), whiteToMove, castling, enPassant, halfmove, fullmove)
    fun kingSquare(white: Boolean): Int { val k = if (white) 6 else -6; for (i in 0..63) if (squares[i] == k) return i; return -1 }
    fun apply(m: Move): BoardState {
        val b = copy(); val piece = b.squares[m.from]; val white = piece > 0
        val captured = if (m.isEnPassant) b.squares[m.to + if (white) 8 else -8] else b.squares[m.to]
        b.halfmove = if (abs(piece) == 1 || captured != 0) 0 else b.halfmove + 1
        if (m.isEnPassant) b.squares[m.to + if (white) 8 else -8] = 0
        b.squares[m.to] = if (m.promotion != 0) (if (white) m.promotion else -m.promotion) else piece
        b.squares[m.from] = 0
        if (m.isCastle) {
            val row = if (white) 56 else 0
            if (m.to == row + 6) { b.squares[row + 5] = b.squares[row + 7]; b.squares[row + 7] = 0 }
            if (m.to == row + 2) { b.squares[row + 3] = b.squares[row + 0]; b.squares[row + 0] = 0 }
        }
        if (abs(piece) == 6) b.castling = b.castling and if (white) 0b1100 else 0b0011
        if (m.from == 63 || m.to == 63) b.castling = b.castling and 0b1110
        if (m.from == 56 || m.to == 56) b.castling = b.castling and 0b1101
        if (m.from == 7 || m.to == 7) b.castling = b.castling and 0b1011
        if (m.from == 0 || m.to == 0) b.castling = b.castling and 0b0111
        b.enPassant = if (abs(piece) == 1 && abs(m.to - m.from) == 16) (m.from + m.to) / 2 else -1
        if (!white) b.fullmove++
        b.whiteToMove = !white
        return b
    }
    fun isAttacked(sq: Int, byWhite: Boolean): Boolean {
        val r = sq / 8; val c = sq % 8
        val pawn = if (byWhite) 1 else -1; val pr = if (byWhite) r + 1 else r - 1
        if (pr in 0..7) for (dc in intArrayOf(-1, 1)) { val pc = c + dc; if (pc in 0..7 && squares[pr * 8 + pc] == pawn) return true }
        val knight = if (byWhite) 2 else -2
        for ((dr, dc) in listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)) {
            val nr = r + dr; val nc = c + dc; if (nr in 0..7 && nc in 0..7 && squares[nr * 8 + nc] == knight) return true
        }
        val king = if (byWhite) 6 else -6
        for (dr in -1..1) for (dc in -1..1) { if (dr == 0 && dc == 0) continue; val nr = r + dr; val nc = c + dc; if (nr in 0..7 && nc in 0..7 && squares[nr * 8 + nc] == king) return true }
        val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, -1 to 1, 1 to -1, 1 to 1)
        for ((idx, d) in dirs.withIndex()) {
            var nr = r + d.first; var nc = c + d.second
            while (nr in 0..7 && nc in 0..7) {
                val p = squares[nr * 8 + nc]
                if (p != 0) {
                    if ((p > 0) == byWhite) { val a = abs(p); if (a == 5 || (idx < 4 && a == 4) || (idx >= 4 && a == 3)) return true }
                    break
                }
                nr += d.first; nc += d.second
            }
        }
        return false
    }
    fun inCheck(white: Boolean): Boolean { val k = kingSquare(white); return k >= 0 && isAttacked(k, !white) }
    fun pseudoMoves(): List<Move> {
        val out = mutableListOf<Move>(); val white = whiteToMove
        for (s in 0..63) {
            val p = squares[s]; if (p == 0 || (p > 0) != white) continue
            val r = s / 8; val c = s % 8
            when (abs(p)) {
                1 -> {
                    val dir = if (white) -8 else 8; val startRow = if (white) 6 else 1; val promoRow = if (white) 0 else 7
                    val one = s + dir
                    if (one in 0..63 && squares[one] == 0) {
                        if (one / 8 == promoRow) for (pr in 2..5) out.add(Move(s, one, pr)) else out.add(Move(s, one))
                        val two = s + dir * 2
                        if (r == startRow && squares[two] == 0) out.add(Move(s, two))
                    }
                    for (dc in intArrayOf(-1, 1)) {
                        val nc = c + dc; if (nc !in 0..7) continue; val t = s + dir + dc; if (t !in 0..63) continue
                        val target = squares[t]
                        if (target != 0 && (target > 0) != white) {
                            if (t / 8 == promoRow) for (pr in 2..5) out.add(Move(s, t, pr)) else out.add(Move(s, t))
                        } else if (t == enPassant) out.add(Move(s, t, isEnPassant = true))
                    }
                }
                2, 6 -> {
                    val offs = if (abs(p) == 2) listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                    else listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1)
                    for ((dr, dc) in offs) {
                        val nr = r + dr; val nc = c + dc; if (nr !in 0..7 || nc !in 0..7) continue
                        val t = nr * 8 + nc; val target = squares[t]
                        if (target == 0 || (target > 0) != white) out.add(Move(s, t))
                    }
                    if (abs(p) == 6) {
                        val row = if (white) 56 else 0
                        val kBit = if (white) 1 else 4; val qBit = if (white) 2 else 8
                        if (s == row + 4 && !inCheck(white)) {
                            if (castling and kBit != 0 && squares[row + 5] == 0 && squares[row + 6] == 0 && abs(squares[row + 7]) == 4 &&
                                !isAttacked(row + 5, !white) && !isAttacked(row + 6, !white)) out.add(Move(s, row + 6, isCastle = true))
                            if (castling and qBit != 0 && squares[row + 3] == 0 && squares[row + 2] == 0 && squares[row + 1] == 0 && abs(squares[row]) == 4 &&
                                !isAttacked(row + 3, !white) && !isAttacked(row + 2, !white)) out.add(Move(s, row + 2, isCastle = true))
                        }
                    }
                }
                else -> {
                    val dirs = when (abs(p)) {
                        3 -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
                        4 -> listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
                        else -> listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1)
                    }
                    for ((dr, dc) in dirs) {
                        var nr = r + dr; var nc = c + dc
                        while (nr in 0..7 && nc in 0..7) {
                            val t = nr * 8 + nc; val target = squares[t]
                            if (target == 0) out.add(Move(s, t)) else { if ((target > 0) != white) out.add(Move(s, t)); break }
                            nr += dr; nc += dc
                        }
                    }
                }
            }
        }
        return out
    }
    fun legalMoves(): List<Move> = pseudoMoves().filter { !apply(it).inCheck(whiteToMove) }
    fun isCheckmate(): Boolean = inCheck(whiteToMove) && legalMoves().isEmpty()
    fun isStalemate(): Boolean = !inCheck(whiteToMove) && legalMoves().isEmpty()
    fun insufficientMaterial(): Boolean {
        val rest = squares.filter { it != 0 && abs(it) != 6 }
        if (rest.isEmpty()) return true
        if (rest.size == 1 && abs(rest[0]) in listOf(2, 3)) return true
        return false
    }
    fun isDraw(historyKeys: List<String> = emptyList()): Boolean =
        isStalemate() || halfmove >= 100 || insufficientMaterial() || historyKeys.count { it == positionKey() } >= 2
    fun positionKey(): String = squares.joinToString(",") + "|" + whiteToMove + "|" + castling + "|" + enPassant
    fun material(white: Boolean): Int { var s = 0; for (p in squares) if (p != 0 && (p > 0) == white && abs(p) != 6) s += VALUES[abs(p)]; return s }
    companion object {
        val VALUES = intArrayOf(0, 100, 320, 330, 500, 900, 20000)
        fun start(): BoardState = fromFen(START_FEN).getOrThrow()
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        fun chess960(seed: Long = System.nanoTime()): BoardState {
            val rnd = Random(seed); val back = IntArray(8)
            val bishops = listOf(listOf(0, 2, 4, 6), listOf(1, 3, 5, 7)).map { it[rnd.nextInt(it.size)] }
            back[bishops[0]] = 3; back[bishops[1]] = 3
            val empty = (0..7).filter { back[it] == 0 }.toMutableList()
            back[empty.removeAt(rnd.nextInt(empty.size))] = 5
            repeat(2) { back[empty.removeAt(rnd.nextInt(empty.size))] = 2 }
            val rest = empty.sorted(); back[rest[0]] = 4; back[rest[1]] = 6; back[rest[2]] = 4
            val b = BoardState()
            for (c in 0..7) { b.squares[c] = -back[c]; b.squares[8 + c] = -1; b.squares[48 + c] = 1; b.squares[56 + c] = back[c] }
            b.castling = 0; return b
        }
        fun fromFen(fen: String): Result<BoardState> = runCatching {
            val parts = fen.trim().split(" "); require(parts.size >= 2) { "FEN ناقص" }
            val b = BoardState(); val rows = parts[0].split("/"); require(rows.size == 8) { "FEN: لازم 8 صفوف" }
            val map = mapOf('p' to 1, 'n' to 2, 'b' to 3, 'r' to 4, 'q' to 5, 'k' to 6)
            for (r in 0..7) { var c = 0; for (ch in rows[r]) { if (ch.isDigit()) c += ch.digitToInt() else { val v = map[ch.lowercaseChar()] ?: throw IllegalArgumentException("قطعة غير معروفة: $ch"); b.squares[r * 8 + c] = if (ch.isUpperCase()) v else -v; c++ } }; require(c == 8) { "FEN: صف غير مكتمل" } }
            b.whiteToMove = parts[1] != "b"
            b.castling = 0; val cast = parts.getOrElse(2) { "-" }
            if ('K' in cast) b.castling = b.castling or 1; if ('Q' in cast) b.castling = b.castling or 2
            if ('k' in cast) b.castling = b.castling or 4; if ('q' in cast) b.castling = b.castling or 8
            val ep = parts.getOrElse(3) { "-" }
            b.enPassant = if (ep == "-" || ep.length < 2) -1 else (8 - ep[1].digitToInt()) * 8 + (ep[0] - 'a')
            b.halfmove = parts.getOrElse(4) { "0" }.toIntOrNull() ?: 0
            b.fullmove = parts.getOrElse(5) { "1" }.toIntOrNull() ?: 1
            require(b.kingSquare(true) >= 0 && b.kingSquare(false) >= 0) { "FEN: الملكين لازم يكونوا موجودين" }
            b
        }
    }
    fun toFen(): String {
        val letters = " pnbrqk"; val sb = StringBuilder()
        for (r in 0..7) { var empty = 0; for (c in 0..7) { val p = squares[r * 8 + c]; if (p == 0) empty++ else { if (empty > 0) { sb.append(empty); empty = 0 }; val ch = letters[abs(p)]; sb.append(if (p > 0) ch.uppercaseChar() else ch) } }; if (empty > 0) sb.append(empty); if (r < 7) sb.append('/') }
        sb.append(if (whiteToMove) " w " else " b ")
        val cast = buildString { if (castling and 1 != 0) append('K'); if (castling and 2 != 0) append('Q'); if (castling and 4 != 0) append('k'); if (castling and 8 != 0) append('q') }
        sb.append(if (cast.isEmpty()) "-" else cast).append(' ')
        sb.append(if (enPassant < 0) "-" else Move.sqName(enPassant))
        sb.append(' ').append(halfmove).append(' ').append(fullmove)
        return sb.toString()
    }
    fun san(m: Move): String {
        val piece = squares[m.from]; val a = abs(piece)
        if (m.isCastle) return if (m.to % 8 == 6) "O-O" else "O-O-O"
        val capture = squares[m.to] != 0 || m.isEnPassant
        val sb = StringBuilder()
        if (a == 1) { if (capture) sb.append('a' + (m.from % 8)).append('x') }
        else {
            sb.append(" PNBRQK"[a])
            val others = legalMoves().filter { it.to == m.to && it.from != m.from && abs(squares[it.from]) == a }
            if (others.isNotEmpty()) { if (others.none { it.from % 8 == m.from % 8 }) sb.append('a' + (m.from % 8)) else if (others.none { it.from / 8 == m.from / 8 }) sb.append(8 - m.from / 8) else sb.append(Move.sqName(m.from)) }
            if (capture) sb.append('x')
        }
        sb.append(Move.sqName(m.to))
        if (m.promotion != 0) sb.append('=').append(" PNBRQK"[m.promotion])
        val next = apply(m)
        if (next.inCheck(next.whiteToMove)) sb.append(if (next.legalMoves().isEmpty()) "#" else "+")
        return sb.toString()
    }
}

object PgnFenCodec {
    fun exportPgn(sans: List<String>, result: String = "*", white: String = "أبيض", black: String = "أسود"): String {
        val sb = StringBuilder()
        sb.append("[Event \"Ruq'ah\"]\n[White \"$white\"]\n[Black \"$black\"]\n[Result \"$result\"]\n\n")
        sans.forEachIndexed { i, s -> if (i % 2 == 0) sb.append("${i / 2 + 1}. "); sb.append(s).append(' ') }
        sb.append(result); return sb.toString()
    }
    fun importPgn(pgn: String): Result<Pair<BoardState, List<String>>> = runCatching {
        var board = BoardState.start(); val sans = mutableListOf<String>()
        val body = pgn.lines().filter { !it.trim().startsWith("[") }.joinToString(" ")
            .replace(Regex("""\{[^}]*\}"""), " ").replace(Regex("""\d+\.(\.\.)?"""), " ")
        for (tok in body.trim().split(Regex("""\s+"""))) {
            if (tok.isBlank() || tok in listOf("1-0", "0-1", "1/2-1/2", "*")) continue
            val clean = tok.trimEnd('+', '#', '!', '?')
            val move = board.legalMoves().firstOrNull { board.san(it).trimEnd('+', '#') == clean }
                ?: throw IllegalArgumentException("نقلة غير مفهومة: $tok")
            sans.add(board.san(move)); board = board.apply(move)
        }
        board to sans
    }
}

object PeStoEval {
    private val mgPst = mapOf(
        1 to intArrayOf(0,0,0,0,0,0,0,0, 98,134,61,95,68,126,34,-11, -6,7,26,31,65,56,25,-20, -14,13,6,21,23,12,17,-23, -27,-2,-5,12,17,6,10,-25, -26,-4,-4,-10,3,3,33,-12, -35,-1,-20,-23,-15,24,38,-22, 0,0,0,0,0,0,0,0),
        2 to intArrayOf(-167,-89,-34,-49,61,-97,-15,-107, -73,-41,72,36,23,62,7,-17, -47,60,37,65,84,129,73,44, -9,17,19,53,37,69,18,22, -13,4,16,13,28,19,21,-8, -23,-9,12,10,19,17,25,-16, -29,-53,-12,-3,-1,18,-14,-19, -105,-21,-58,-33,-17,-28,-19,-23),
        3 to intArrayOf(-29,4,-82,-37,-25,-42,7,-8, -26,16,-18,-13,30,59,18,-47, -16,37,43,40,35,50,37,-2, -4,5,19,50,37,37,7,-2, -6,13,13,26,34,12,10,4, 0,15,15,15,14,27,18,10, 4,15,16,0,7,21,33,1, -33,-3,-14,-21,-13,-12,-39,-21),
        4 to intArrayOf(32,42,32,51,63,9,31,43, 27,32,58,62,80,67,26,44, -5,19,26,36,17,45,61,16, -24,-11,7,26,24,35,-8,-20, -36,-26,-12,-1,9,-7,6,-23, -45,-25,-16,-17,3,0,-5,-33, -44,-16,-20,-9,-1,11,-6,-71, -19,-13,1,17,16,7,-37,-26),
        5 to intArrayOf(-28,0,29,12,59,44,43,45, -24,-39,-5,1,-16,57,28,54, -13,-17,7,8,29,56,47,57, -27,-27,-16,-16,-1,17,-2,1, -9,-26,-9,-10,-2,-4,3,-3, -14,2,-11,-2,-5,2,14,5, -35,-8,11,2,8,15,-3,1, -1,-18,-9,10,-15,-25,-31,-50),
        6 to intArrayOf(-65,23,16,-15,-56,-34,2,13, 29,-1,-20,-7,-8,-4,-38,-29, -9,24,2,-16,-20,6,22,-22, -17,-20,-12,-27,-30,-25,-14,-36, -49,-1,-27,-39,-46,-44,-33,-51, -14,-14,-22,-46,-44,-30,-15,-27, 1,7,-8,-64,-43,-16,9,8, -15,36,12,-54,8,-28,24,14)
    )
    private val egPst = mapOf(
        1 to intArrayOf(0,0,0,0,0,0,0,0, 178,173,158,134,147,132,165,187, 94,100,85,67,56,53,82,84, 32,24,13,5,-2,4,17,17, 13,9,-3,-7,-7,-8,3,-1, 4,7,-6,1,0,-5,-1,-8, 13,8,8,10,13,0,2,-7, 0,0,0,0,0,0,0,0),
        2 to intArrayOf(-58,-38,-13,-28,-31,-27,-63,-99, -25,-8,-25,-2,-9,-25,-24,-52, -24,-20,10,9,-1,-9,-19,-41, -17,3,22,22,22,11,8,-18, -18,-6,16,25,16,17,4,-18, -23,-3,-1,15,10,-3,-20,-22, -42,-20,-10,-5,-2,-20,-23,-44, -29,-51,-23,-15,-22,-18,-50,-64),
        3 to intArrayOf(-14,-21,-11,-8,-7,-9,-17,-24, -8,-4,7,-12,-3,-13,-4,-14, 2,-8,0,-1,-2,6,0,4, -3,9,12,9,14,10,3,2, -6,3,13,19,7,10,-3,-9, -12,-3,8,10,13,3,-7,-15, -14,-18,-7,-1,4,-9,-15,-27, -23,-9,-23,-5,-9,-16,-5,-17),
        4 to intArrayOf(13,10,18,15,12,12,8,5, 11,13,13,11,-3,3,8,3, 7,7,7,5,4,-3,-5,-3, 4,3,13,1,2,1,-1,2, 3,5,8,4,-5,-6,-8,-11, -4,0,-5,-1,-7,-12,-8,-16, -6,-6,0,2,-9,-9,-11,-3, -9,2,3,-1,-5,-13,4,-20),
        5 to intArrayOf(-9,22,22,27,27,19,10,20, -17,20,32,41,58,25,30,0, -20,6,9,49,47,35,19,9, 3,22,24,45,57,40,57,36, -18,28,19,47,31,34,39,23, -16,-27,15,6,9,17,10,5, -22,-23,-30,-16,-16,-23,-36,-32, -33,-28,-22,-43,-5,-32,-20,-41),
        6 to intArrayOf(-74,-35,-18,-18,-11,15,4,-17, -12,17,14,17,17,38,23,11, 10,17,23,15,20,45,44,13, -8,22,24,27,26,33,26,3, -18,-4,21,24,27,23,9,-11, -19,-3,11,21,23,16,7,-9, -27,-11,4,13,14,4,-5,-17, -53,-34,-21,-11,-28,-14,-24,-43)
    )
    private val mgVal = intArrayOf(0, 82, 337, 365, 477, 1025, 0)
    private val egVal = intArrayOf(0, 94, 281, 297, 512, 936, 0)
    private val phaseW = intArrayOf(0, 0, 1, 1, 2, 4, 0)
    fun evaluate(b: BoardState): Int { // centipawns, white perspective
        var mg = 0; var eg = 0; var phase = 0
        for (s in 0..63) {
            val p = b.squares[s]; if (p == 0) continue; val a = abs(p)
            val idxW = s; val idxB = (7 - s / 8) * 8 + (s % 8)
            if (p > 0) { mg += mgVal[a] + (mgPst[a]?.get(idxW) ?: 0); eg += egVal[a] + (egPst[a]?.get(idxW) ?: 0) }
            else { mg -= mgVal[a] + (mgPst[a]?.get(idxB) ?: 0); eg -= egVal[a] + (egPst[a]?.get(idxB) ?: 0) }
            phase += phaseW[a]
        }
        val ph = minOf(phase, 24)
        return (mg * ph + eg * (24 - ph)) / 24
    }
}

data class AiPersonality(val nameAr: String, val elo: Int, val styleAr: String, val depth: Int, val noiseCp: Int, val blunderChance: Double)
object AiPersonalities {
    val all = listOf(
        AiPersonality("نور المبتدئة", 400, "ودودة", 1, 260, 0.22),
        AiPersonality("سامي الهاوي", 650, "هجومي", 1, 190, 0.15),
        AiPersonality("ليلى الحذرة", 850, "دفاعي", 2, 140, 0.10),
        AiPersonality("كريم النادي", 1050, "كلاسيكي", 2, 100, 0.07),
        AiPersonality("هبة التكتيكية", 1250, "تكتيكي", 3, 70, 0.045),
        AiPersonality("عمر الصلب", 1450, "دفاعي", 3, 45, 0.03),
        AiPersonality("سارة المهاجمة", 1650, "هجومي", 3, 28, 0.018),
        AiPersonality("يوسف الخبير", 1850, "كلاسيكي", 4, 16, 0.01),
        AiPersonality("الأستاذ فؤاد", 2050, "تكتيكي", 4, 8, 0.005),
        AiPersonality("شاه رُقعة", 2250, "ملكي", 5, 0, 0.0)
    )
}

object RuqahEngine {
    private val zobrist = LongArray(64 * 13).also { val r = Random(42); for (i in it.indices) it[i] = r.nextLong() }
    private data class Entry(val depth: Int, val score: Int)
    private fun hash(b: BoardState): Long { var h = if (b.whiteToMove) 0x1234567L else 0L; for (s in 0..63) { val p = b.squares[s]; if (p != 0) h = h xor zobrist[s * 13 + (p + 6)] }; return h }
    fun bestMove(b: BoardState, personality: AiPersonality): Move? {
        val moves = b.legalMoves(); if (moves.isEmpty()) return null
        OpeningBookData.bookMove(b)?.let { if (personality.elo >= 850 || Random.nextDouble() < 0.7) return it }
        val tt = HashMap<Long, Entry>()
        val scored = moves.map { m -> m to -negamax(b.apply(m), personality.depth - 1, -1000000, 1000000, tt) }
            .sortedByDescending { it.second }
        if (personality.noiseCp == 0) return scored.first().first
        val rnd = Random(System.nanoTime())
        if (rnd.nextDouble() < personality.blunderChance && scored.size > 3) {
            val pool = scored.take(minOf(scored.size, 8)).drop(1)
            if (pool.isNotEmpty()) return pool[rnd.nextInt(pool.size)].first
        }
        val best = scored.first().second
        val candidates = scored.filter { best - it.second <= personality.noiseCp }
        val weights = candidates.map { max(1, personality.noiseCp - (best - it.second) + 20) }
        var pick = rnd.nextInt(weights.sum())
        for (i in candidates.indices) { pick -= weights[i]; if (pick < 0) return candidates[i].first }
        return scored.first().first
    }
    fun evaluateForSide(b: BoardState): Int { val e = PeStoEval.evaluate(b); return if (b.whiteToMove) e else -e }
    fun hint(b: BoardState): Move? = bestMove(b, AiPersonalities.all.last())
    private fun ordered(b: BoardState, moves: List<Move>): List<Move> = moves.sortedByDescending { m ->
        val victim = abs(b.squares[m.to]); val attacker = abs(b.squares[m.from])
        (if (victim != 0) 10 * BoardState.VALUES[victim] - BoardState.VALUES[attacker] / 10 else 0) + if (m.promotion != 0) 900 else 0
    }
    private fun negamax(b: BoardState, depth: Int, alphaIn: Int, beta: Int, tt: HashMap<Long, Entry>): Int {
        if (b.halfmove >= 100 || b.insufficientMaterial()) return 0
        if (depth <= 0) return quiescence(b, alphaIn, beta)
        val key = hash(b); tt[key]?.let { if (it.depth >= depth) return it.score }
        val moves = ordered(b, b.legalMoves())
        if (moves.isEmpty()) return if (b.inCheck(b.whiteToMove)) -100000 - depth else 0
        var alpha = alphaIn; var best = -1000000
        for (m in moves) {
            val score = -negamax(b.apply(m), depth - 1, -beta, -alpha, tt)
            if (score > best) best = score
            if (score > alpha) alpha = score
            if (alpha >= beta) break
        }
        tt[key] = Entry(depth, best)
        return best
    }
    private fun quiescence(b: BoardState, alphaIn: Int, beta: Int): Int {
        var alpha = alphaIn
        val stand = evaluateForSide(b)
        if (stand >= beta) return beta
        if (stand > alpha) alpha = stand
        val captures = ordered(b, b.legalMoves().filter { b.squares[it.to] != 0 || it.isEnPassant || it.promotion != 0 })
        for (m in captures) {
            val score = -quiescence(b.apply(m), -beta, -alpha)
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }
}

data class Opening(val nameAr: String, val nameEn: String, val movesUci: List<String>, val ideaAr: String)
object OpeningBookData {
    val openings = listOf(
        Opening("الافتتاح الإيطالي", "Italian Game", listOf("e2e4","e7e5","g1f3","b8c6","f1c4"), "فيل سريع على c4 يضغط على f7."),
        Opening("روي لوبيز", "Ruy Lopez", listOf("e2e4","e7e5","g1f3","b8c6","f1b5"), "ضغط على حصان c6 المدافع عن بيدق e5."),
        Opening("الدفاع الصقلي", "Sicilian Defense", listOf("e2e4","c7c5"), "أسود بيكسر التناظر وبيقاتل على d4."),
        Opening("الدفاع الفرنسي", "French Defense", listOf("e2e4","e7e6","d2d4","d7d5"), "سلسلة بيادق صلبة وهجوم مضاد على d4."),
        Opening("دفاع كارو-كان", "Caro-Kann", listOf("e2e4","c7c6","d2d4","d7d5"), "صلابة مع فيل وزير حر."),
        Opening("جامبيت الوزير", "Queen's Gambit", listOf("d2d4","d7d5","c2c4"), "تضحية مؤقتة بالبيدق للسيطرة على المركز."),
        Opening("الدفاع الهندي الملكي", "King's Indian", listOf("d2d4","g8f6","c2c4","g7g6"), "فيانكيتو وهجوم مضاد على جناح الملك."),
        Opening("افتتاح لندن", "London System", listOf("d2d4","d7d5","c1f4"), "نظام سهل ثابت للمبتدئين."),
        Opening("افتتاح إنجليزي", "English Opening", listOf("c2c4"), "سيطرة جانبية على d5."),
        Opening("دفاع بيرك", "Pirc Defense", listOf("e2e4","d7d6","d2d4","g8f6"), "مركز أبيض كبير ثم كسره."),
        Opening("دفاع أليخين", "Alekhine Defense", listOf("e2e4","g8f6"), "استفزاز بيادق أبيض تتقدم زيادة."),
        Opening("افتتاح فيينا", "Vienna Game", listOf("e2e4","e7e5","b1c3"), "حصان أولاً وفكرة f4."),
        Opening("جامبيت الملك", "King's Gambit", listOf("e2e4","e7e5","f2f4"), "هجوم رومانسي قديم."),
        Opening("الدفاع الاسكندنافي", "Scandinavian", listOf("e2e4","d7d5"), "كسر فوري في المركز."),
        Opening("دفاع نيمزو الهندي", "Nimzo-Indian", listOf("d2d4","g8f6","c2c4","e7e6","b1c3","f8b4"), "ربط الحصان والسيطرة على e4."),
        Opening("دفاع سلاف", "Slav Defense", listOf("d2d4","d7d5","c2c4","c7c6"), "دعم d5 ببيدق c6."),
        Opening("افتتاح كاتالان", "Catalan", listOf("d2d4","g8f6","c2c4","e7e6","g2g3"), "فيل فيانكيتو يضغط قطرياً."),
        Opening("دفاع جرونفيلد", "Grünfeld", listOf("d2d4","g8f6","c2c4","g7g6","b1c3","d7d5"), "ترك المركز ثم ضربه."),
        Opening("افتتاح ريتي", "Réti Opening", listOf("g1f3","d7d5","c2c4"), "مرونة هايبرمودرن."),
        Opening("دفاع بتروف", "Petrov Defense", listOf("e2e4","e7e5","g1f3","g8f6"), "تناظر صلب."),
        Opening("دفاع فيليدور", "Philidor Defense", listOf("e2e4","e7e5","g1f3","d7d6"), "دفاع متماسك قديم."),
        Opening("افتتاح سكوتش", "Scotch Game", listOf("e2e4","e7e5","g1f3","b8c6","d2d4"), "فتح المركز بدري."),
        Opening("دفاع هولندي", "Dutch Defense", listOf("d2d4","f7f5"), "قتال على e4 وجناح الملك."),
        Opening("افتتاح بيرد", "Bird Opening", listOf("f2f4"), "مرآة الهولندي بالأبيض."),
        Opening("دفاع بينوني", "Benoni", listOf("d2d4","g8f6","c2c4","c7c5","d4d5"), "بنية بيادق حادة."),
        Opening("افتتاح ترومبوفسكي", "Trompowsky", listOf("d2d4","g8f6","c1g5"), "مفاجأة بالفيل بدري."),
        Opening("دفاع شبه سلاف", "Semi-Slav", listOf("d2d4","d7d5","c2c4","e7e6","b1c3","c7c6"), "مثلث بيادق قوي."),
        Opening("افتتاح كولي", "Colle System", listOf("d2d4","d7d5","g1f3","g8f6","e2e3"), "نظام هادئ منظم."),
        Opening("دفاع بودابست", "Budapest Gambit", listOf("d2d4","g8f6","c2c4","e7e5"), "جامبيت مفاجئ."),
        Opening("افتتاح لارسن", "Larsen Opening", listOf("b2b3"), "فيانكيتو وزير من أول نقلة."),
        Opening("دفاع أوين", "Owen Defense", listOf("e2e4","b7b6"), "فيل على القطر الطويل."),
        Opening("افتتاح جروب", "Grob Opening", listOf("g2g4"), "افتتاح غريب للتجربة فقط.")
    )
    fun bookMove(b: BoardState): Move? {
        // Match by replaying opening lines and comparing FEN board part
        val fenBoard = b.toFen().substringBefore(' ')
        for (op in openings) {
            var cur = BoardState.start()
            for (uci in op.movesUci) {
                if (cur.toFen().substringBefore(' ') == fenBoard && cur.whiteToMove == b.whiteToMove) {
                    return b.legalMoves().firstOrNull { it.uci() == uci }
                }
                val mv = cur.legalMoves().firstOrNull { it.uci() == uci } ?: break
                cur = cur.apply(mv)
            }
        }
        return null
    }
}
