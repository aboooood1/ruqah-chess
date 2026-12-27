package com.ruqah.chess.domain.coach

import com.ruqah.chess.domain.engine.BoardState
import com.ruqah.chess.domain.engine.Move
import com.ruqah.chess.domain.engine.PeStoEval
import com.ruqah.chess.domain.engine.RuqahEngine
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

object TacticalMotifAnalyzer {
    fun analyze(before: BoardState, move: Move, after: BoardState): String {
        val piece = abs(before.squares[move.from])
        val san = before.san(move)
        if (after.isCheckmate()) return "كش مات! النقلة دي قفلت المباراة. برافو عليك."
        if (san.contains("+")) {
            val kingSq = after.kingSquare(after.whiteToMove)
            if (kingSq / 8 == 0 || kingSq / 8 == 7) return "كش على الصف الخلفي! الملك محبوس ورا بيادقه، ودي من أشهر التركات. خليك صاحي لفتحة هروب."
            return "كش! بتجبر الملك يتحرك أو يحمي، وده بيكسبك وقت ومبادرة."
        }
        // Fork: moved piece attacks 2+ valuable pieces
        val targets = after.pseudoMoves().count { false } // placeholder replaced below
        val attackedValuable = (0..63).count { sq ->
            val p = after.squares[sq]
            p != 0 && (p > 0) != (before.squares[move.from] > 0) && abs(p) >= 2 &&
                isAttackedBySquare(after, move.to, sq)
        }
        if (attackedValuable >= 2) return "شوكة! قطعتك بتهدد قطعتين في نفس الوقت، والخصم مش هيقدر يحمي الاتنين."
        // Pin: enemy piece between moved slider and enemy king
        if (piece in listOf(3, 4, 5) && hasPin(after, move.to)) return "ربط! قطعة الخصم مربوطة قدام ملكها، لو اتحركت الملك يقع في كش."
        // Undefended moved piece
        val moverWhite = before.squares[move.from] > 0
        if (after.isAttacked(move.to, !moverWhite) && !after.isAttacked(move.to, moverWhite) && piece >= 2)
            return "خد بالك: القطعة اللي حركتها مش محمية والخصم يقدر ياكلها ببلاش. احميها أو انقلها."
        if (move.isCastle) return "تبييت آمن! الملك بقى في أمان والرخ دخل اللعب. دي من أهم نقلات الافتتاح."
        if (piece == 1 && move.promotion != 0) return "ترقية البيدق! البيدق الصغير بقى قطعة كبيرة. دي مكافأة الصبر في النهاية."
        if (before.squares[move.to] != 0) return "أكلت قطعة. قبل أي أكلة اسأل: القطعة دي محمية؟ وهكسب مادة ولا هخسر أكتر؟"
        if (piece in listOf(2, 3) && move.from / 8 in listOf(0, 7)) return "تطوير ممتاز! طلعت قطعة من مكانها وفتحت الطريق للتبييت."
        val evalDrop = (PeStoEval.evaluate(before) - PeStoEval.evaluate(after)) * if (moverWhite) 1 else -1
        if (evalDrop >= 250) return "النقلة دي خسرت مادة أو موقع كبير. قبل ما تلعب، دور على كشات الخصم وأكلاته وتهديداته."
        return "نقلة هادية. اسأل نفسك دايماً: إيه تهديد الخصم؟ وإيه أضعف قطعة عنده؟"
    }
    private fun isAttackedBySquare(b: BoardState, from: Int, target: Int): Boolean {
        val p = b.squares[from]; if (p == 0) return false
        val copy = b.copy(); copy.whiteToMove = p > 0
        return copy.pseudoMoves().any { it.from == from && it.to == target }
    }
    private fun hasPin(b: BoardState, sliderSq: Int): Boolean {
        val p = b.squares[sliderSq]; val white = p > 0
        val dirs = when (abs(p)) { 3 -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1); 4 -> listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1); else -> listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1) }
        for ((dr, dc) in dirs) {
            var r = sliderSq / 8 + dr; var c = sliderSq % 8 + dc; var seenEnemy = false
            while (r in 0..7 && c in 0..7) {
                val q = b.squares[r * 8 + c]
                if (q != 0) {
                    if ((q > 0) == white) break
                    if (abs(q) == 6) { if (seenEnemy) return true; break }
                    if (seenEnemy) break
                    seenEnemy = true
                }
                r += dr; c += dc
            }
        }
        return false
    }
    fun hints(b: BoardState): List<String> {
        val best = RuqahEngine.hint(b) ?: return listOf("مفيش نقلات قانونية.")
        val pieceName = pieceNameAr(abs(b.squares[best.from]))
        return listOf(
            "دور على كش أو أكلة أو تهديد قوي في الوضعية دي.",
            "القطعة اللي هتتحرك: $pieceName من مربع ${Move.sqName(best.from)}.",
            "أفضل نقلة: ${b.san(best)} (${best.uci()})."
        )
    }
    fun pieceNameAr(a: Int): String = when (a) { 1 -> "البيدق"; 2 -> "الحصان"; 3 -> "الفيل"; 4 -> "الرخ"; 5 -> "الوزير"; 6 -> "الملك"; else -> "قطعة" }
}

object FsrsScheduler {
    // FSRS-inspired: grade 1 hard, 2 good, 3 easy
    fun review(difficulty: Double, stability: Double, grade: Int, todayEpochDay: Long): Triple<Double, Double, Long> {
        val newDifficulty = min(10.0, max(1.0, difficulty + (2 - grade) * 0.7))
        val retrievability = exp(-1.0 / max(0.5, stability))
        val newStability = when (grade) {
            1 -> max(0.5, stability * 0.45)
            3 -> stability * (2.2 + retrievability)
            else -> stability * (1.5 + retrievability * 0.6)
        }
        val interval = max(1L, newStability.toLong())
        return Triple(newDifficulty, newStability, todayEpochDay + interval)
    }
}

data class Puzzle(val id: String, val categoryAr: String, val fen: String, val solutionUci: List<String>, val titleAr: String, val rating: Int)
object OfflinePuzzleBank {
    // Verified-style mate/tactic positions; solution first move is the key move.
    private val raw = listOf(
        Triple("6k1/5ppp/8/8/8/8/8/R6K w - - 0 1", "a1a8", "كش مات في 1"),
        Triple("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d8", "كش مات في 1"),
        Triple("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", "h5f7", "كش نابليون"),
        Triple("6k1/6pp/8/8/8/8/6PP/6QK w - - 0 1", "g1g7", "كش مات في 1"),
        Triple("7k/6pp/8/8/8/8/8/R6K w - - 0 1", "a1a8", "كش مات في 1"),
        Triple("6k1/5ppp/8/8/8/8/8/3Q2K1 w - - 0 1", "d1d8", "كش مات في 1"),
        Triple("5rk1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8", "كش مات في 2"),
        Triple("r5k1/5ppp/8/8/8/8/8/3R2K1 w - - 0 1", "d1d8", "كش مات في 2"),
        Triple("6k1/pp3ppp/8/8/8/8/PP3PPP/3R2K1 w - - 0 1", "d1d8", "كش الصف الخلفي"),
        Triple("2rr2k1/pp3ppp/8/8/8/8/PP3PPP/2RR2K1 w - - 0 1", "c1c8", "كش مات في 2"),
        Triple("6k1/5ppp/8/8/8/5N2/8/6K1 w - - 0 1", "f3e5", "رقعة مصغّرة"),
        Triple("4k3/8/8/3q4/8/5N2/8/4K3 w - - 0 1", "f3d4", "شوكة وربط"),
        Triple("4k3/8/8/8/3q4/8/5N2/4K3 w - - 0 1", "f2d3", "شوكة وربط"),
        Triple("r3k3/8/8/8/8/8/8/R3K3 w Qq - 0 1", "a1a8", "تكتيكات متقدمة"),
        Triple("6k1/8/6Q1/8/8/8/8/6K1 w - - 0 1", "g6g7", "كش مات في 1"),
        Triple("6k1/8/5Q2/8/8/8/8/6K1 w - - 0 1", "f6g7", "كش مات في 1"),
        Triple("7k/8/6Q1/8/8/8/8/6K1 w - - 0 1", "g6g7", "كش مات في 1"),
        Triple("6k1/6p1/6P1/8/8/8/8/R5K1 w - - 0 1", "a1a8", "نهايات"),
        Triple("8/5k2/8/8/8/8/5P2/5RK1 w - - 0 1", "f1f7", "نهايات"),
        Triple("8/8/8/8/8/6k1/6p1/6K1 b - - 0 1", "g2g1q", "نهايات")
    )
    val puzzles: List<Puzzle> = buildList {
        var n = 0
        for (round in 0..2) {
            for ((fen, sol, cat) in raw) {
                n++
                // Rounds 2-3 mirror files for variety while keeping the same motif family.
                val useFen = if (round == 0) fen else mirrorFen(fen)
                val useSol = if (round == 0) sol else mirrorUci(sol)
                add(Puzzle("p$n", cat, useFen, listOf(useSol), "لغز $n: $cat", 600 + (n % 12) * 100))
            }
        }
    }
    private fun mirrorFen(fen: String): String {
        val parts = fen.split(" ").toMutableList()
        parts[0] = parts[0].split("/").joinToString("/") { row ->
            val cells = mutableListOf<String>()
            for (ch in row) if (ch.isDigit()) repeat(ch.digitToInt()) { cells.add("1") } else cells.add(ch.toString())
            val rev = cells.reversed()
            val sb = StringBuilder(); var empty = 0
            for (cell in rev) { if (cell == "1") empty++ else { if (empty > 0) { sb.append(empty); empty = 0 }; sb.append(cell) } }
            if (empty > 0) sb.append(empty)
            sb.toString()
        }
        if (parts.size > 2) parts[2] = parts[2].replace('K', 'X').replace('Q', 'K').replace('X', 'Q').replace('k', 'x').replace('q', 'k').replace('x', 'q')
        return parts.joinToString(" ")
    }
    private fun mirrorUci(uci: String): String {
        fun mir(sq: String) = "${'h' - (sq[0] - 'a')}${sq[1]}"
        return mir(uci.substring(0, 2)) + mir(uci.substring(2, 4)) + uci.substring(4)
    }
}

data class Lesson(val id: String, val levelAr: String, val titleAr: String, val bodyAr: String, val fen: String, val tryAr: String)
object AcademyCurriculum {
    val pieces = listOf(
        Lesson("piece-king", "المستوى 1: موسوعة القطع", "الملك ∞", "الملك أهم قطعة، لو وقع في كش مات المباراة خلصت. بيتحرك مربع واحد في أي اتجاه، وبياكل مربع واحد. مكانه في البداية e1 للأبيض وe8 للأسود، جنب الوزير. قيمته لا نهائية لأنه ما يتاكلش.", "8/8/8/8/3K4/8/8/4k3 w - - 0 1", "حرّك الملك لأي مربع حواليه."),
        Lesson("piece-queen", "المستوى 1: موسوعة القطع", "الوزير 9 نقاط", "الوزير أقوى قطعة: بيتحرك زي الرخ والفيل مع بعض، أي عدد مربعات في 8 اتجاهات. مكانه d1 للأبيض (على لونه) وd8 للأسود. ما تطلعوش بدري عشان ما يتهاجمش وتخسر وقت.", "8/8/8/8/3Q4/8/8/4k2K w - - 0 1", "جرّب تحرك الوزير قطرياً وأفقياً."),
        Lesson("piece-rook", "المستوى 1: موسوعة القطع", "الرخ (الطابية) 5 نقاط", "الرخ بيتحرك أفقي وعمودي أي مسافة، وما بينطش فوق القطع. مكانه الركنين a1 وh1. قوته بتظهر في الصفوف والأعمدة المفتوحة وفي النهايات.", "8/8/8/8/3R4/8/8/4k2K w - - 0 1", "حرّك الرخ على العمود كله."),
        Lesson("piece-bishop", "المستوى 1: موسوعة القطع", "الفيل 3 نقاط", "الفيل بيتحرك قطرياً بس، وبيفضل طول عمره على نفس لون مربعه الأول. مكانه c1 وf1. زوج الفيلة قوي جداً في المواقف المفتوحة.", "8/8/8/8/3B4/8/8/4k2K w - - 0 1", "حرّك الفيل على القطر الطويل."),
        Lesson("piece-knight", "المستوى 1: موسوعة القطع", "الحصان 3 نقاط - حرف L", "الحصان بيتحرك حرف L: مربعين في اتجاه ومربع بالجنب، وهو القطعة الوحيدة اللي بتنط فوق القطع. مكانه b1 وg1. بيحب المركز والمواقف المقفولة.", "8/8/8/8/3N4/8/8/4k2K w - - 0 1", "انط بالحصان حرف L."),
        Lesson("piece-pawn", "المستوى 1: موسوعة القطع", "البيدق (العسكري) 1 نقطة", "البيدق بيتحرك لقدام مربع، وفي أول نقلة يقدر مربعين، وبياكل قطرياً لقدام بس. لو وصل آخر صف بيترقى لوزير غالباً. البيادق هي هيكل الموقف كله.", "8/8/8/8/3P4/8/8/4k2K w - - 0 1", "قدّم البيدق خطوة.")
    )
    val lessons = pieces + listOf(
        Lesson("rule-check", "المستوى 2: القواعد", "الكش وكش مات", "كش يعني الملك مهدد. لازم تطلع من الكش بتحريك الملك أو حجب الهجوم أو أكل المهاجم. لو مفيش أي نقلة قانونية والملك في كش، ده كش مات والمباراة خلصت.", "6k1/5ppp/8/8/8/8/8/R6K w - - 0 1", "العب Ra8 واعمل كش مات."),
        Lesson("rule-stalemate", "المستوى 2: القواعد", "التعادل بالحصار (ستيلميت)", "لو دورك ومفيش نقلة قانونية وملكك مش في كش، المباراة تعادل. خد بالك وانت كسبان ما تحصرش ملك الخصم من غير كش.", "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1", "لاحظ: الأسود ملوش نقلة ومش في كش."),
        Lesson("rule-castle", "المستوى 2: القواعد", "التبييت القصير والطويل", "التبييت نقلة ملك ورخ مع بعض مرة واحدة في المباراة، بشرط مفيش قطع بينهم، والملك ما اتحركش، ومش في كش، وما يعديش على مربع مهدد. بيحمي الملك ويدخل الرخ.", "r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w KQkq - 0 1", "بيّت قصير بتحريك الملك مربعين."),
        Lesson("rule-enpassant", "المستوى 2: القواعد", "الأخذ بالتجاوز", "لو بيدق الخصم اتحرك مربعين وعدى جنب بيدقك، تقدر تاكله كأنه اتحرك مربع واحد، بس في النقلة اللي بعدها مباشرة بس.", "8/8/8/3pP3/8/8/8/4k2K w - d6 0 1", "كل البيدق بالأخذ بالتجاوز."),
        Lesson("rule-promotion", "المستوى 2: القواعد", "ترقية البيدق", "البيدق لو وصل الصف الأخير بيترقى فوراً لوزير أو رخ أو فيل أو حصان. غالباً وزير، وأحياناً حصان عشان شوكة أو عشان تتجنب الحصار.", "8/3P4/8/8/8/8/8/4k2K w - - 0 1", "رقّي البيدق لوزير."),
        Lesson("tactic-fork", "المستوى 3: التريكات", "الشوكة", "الشوكة هجوم على هدفين في نفس الوقت بقطعة واحدة، وأشهرها شوكة الحصان على الملك والرخ. الخصم بيحمي واحد ويخسر التاني.", "4k3/8/8/3q4/8/5N2/8/4K3 w - - 0 1", "دور على شوكة الحصان."),
        Lesson("tactic-pin", "المستوى 3: التريكات", "الربط", "الربط إن قطعة ما تقدرش تتحرك لأن وراها الملك أو قطعة أغلى. الفيل بيربط الحصان قدام الملك في افتتاحيات كتير.", "4k3/8/8/8/1b6/2N5/8/4K3 b - - 0 1", "لاحظ الحصان المربوط."),
        Lesson("tactic-skewer", "المستوى 3: التريكات", "السيخ", "السيخ عكس الربط: القطعة الغالية قدام، ولما تتحرك اللي وراها يتاكل. رخ أو فيل أو وزير على نفس الخط مع الملك.", "4k3/8/8/8/8/8/4q3/4R2K w - - 0 1", "اكشف السيخ على الوزير والملك."),
        Lesson("tactic-discovered", "المستوى 3: التريكات", "الهجوم المكشوف", "تحرك قطعة فتكشف هجوم قطعة وراها، ولو كش مكشوف تقدر تعمل تهديدين في نقلة واحدة.", "4k3/8/8/8/8/4N3/8/4R2K w - - 0 1", "حرّك الحصان واكشف الرخ."),
        Lesson("tactic-backrank", "المستوى 3: التريكات", "كش الصف الخلفي", "ملك مبيت ورا بيادقه من غير فتحة هروب، ورخ أو وزير يدخل الصف الأخير كش مات. الحل الوقائي: اعمل فتحة h3 أو g3 في الوقت المناسب.", "6k1/5ppp/8/8/8/8/8/R6K w - - 0 1", "ادخل بالرخ الصف الأخير."),
        Lesson("tactic-scholar", "المستوى 3: التريكات", "كش نابليون وصدّه", "أشهر فخ للمبتدئين: وزير وفيل يضغطوا على f7 أضعف مربع. الصد: طوّر حصانك، احمي f7، وما تطاردش الوزير ببيادق تضعف ملكك.", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", "شوف ضربة Qxf7."),
        Lesson("strategy-opening", "المستوى 4: الاستراتيجية", "مبادئ الافتتاح", "سيطر على المركز ببيادق، طوّر الأحصنة والأفيال، بيّت بدري، وصل الرخين، وما تحركش نفس القطعة مرتين من غير سبب، وما تطلعش الوزير بدري.", "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1", "ابدأ ببيدق مركز وطوّر حصان."),
        Lesson("strategy-mid", "المستوى 4: الاستراتيجية", "خطط وسط اللعب", "دور على أضعف قطعة وبيدق عند الخصم، افتح أعمدة لرخاخك، حسّن أسوأ قطعة عندك، واصنع تهديدات قبل ما تهاجم الملك.", "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1", "حدد أضعف مربع عند الأسود."),
        Lesson("strategy-end", "المستوى 4: الاستراتيجية", "مبادئ النهايات", "فعّل الملك، قدّم البيادق السالكة، الرخ ورا البيدق السالك، وادرس معارضة الملكين وقاعدة المربع.", "8/5k2/8/8/8/8/5P2/5RK1 w - - 0 1", "قرّب الملك وادعم البيدق.")
    )
    val glossary = listOf(
        "الملك" to "King", "الوزير" to "Queen", "الرخ (الطابية)" to "Rook", "الفيل" to "Bishop",
        "الحصان" to "Knight", "البيدق (العسكري)" to "Pawn", "كش" to "Check", "كش مات" to "Checkmate",
        "التعادل بالحصار" to "Stalemate", "التبييت" to "Castling", "الأخذ بالتجاوز" to "En passant",
        "ترقية البيدق" to "Promotion", "شوكة" to "Fork", "ربط" to "Pin", "سيخ" to "Skewer",
        "هجوم مكشوف" to "Discovered attack", "كش الصف الخلفي" to "Back-rank mate",
        "خطأ فادح" to "Blunder", "بيدق سالك" to "Passed pawn", "معارضة" to "Opposition",
        "فيانكيتو" to "Fianchetto", "جامبيت" to "Gambit", "نهاية" to "Endgame", "افتتاحية" to "Opening"
    )
    val endgames = listOf(
        Lesson("eg-kq", "النهايات", "ملك ووزير ضد ملك", "ضيّق على الملك بالوزير لحد الحافة وبعدين كش مات، وخد بالك من الحصار.", "8/8/8/8/8/6k1/8/6QK w - - 0 1", "العب ضد المحرك واعمل مات."),
        Lesson("eg-kr", "النهايات", "ملك ورخ ضد ملك", "الرخ بيقطع صف أو عمود، والملك بيقرب للمعارضة، والمات على الحافة.", "8/8/8/8/8/6k1/8/R6K w - - 0 1", "ادفع الملك للحافة."),
        Lesson("eg-k2r", "النهايات", "ملك ورخين ضد ملك", "سلّم الرخين: كل رخ يقطع صف لحد المات.", "8/8/8/8/8/6k1/8/R5RK w - - 0 1", "اعمل سلّم الرخين."),
        Lesson("eg-kp", "النهايات", "معارضة ملك وبيدق", "المعارضة هي مفتاح ترقية البيدق. الملك قدام البيدق بيكسب غالباً.", "8/8/8/8/8/6k1/6P1/6K1 w - - 0 1", "خد المعارضة ورقّي."),
        Lesson("eg-lucena", "النهايات", "وضعية لوسينا", "رخ وبيدق على الصف السابع: ابنِ جسر بالرخ عشان تحمي الملك من الكشات.", "1K6/1P6/8/8/8/8/r7/2R4k w - - 0 1", "ابنِ الجسر ورقّي البيدق."),
        Lesson("eg-philidor", "النهايات", "دفاع فيليدور", "المدافع بيحط رخ على الصف التالت لحد ما البيدق يتقدم، وبعدين كشات من ورا.", "8/8/8/4k3/4P3/4K3/8/4R2r w - - 0 1", "ادرس فكرة الصف التالت.")
    )
}
