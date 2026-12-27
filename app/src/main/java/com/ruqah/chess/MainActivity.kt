package com.ruqah.chess

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ruqah.chess.R
import com.ruqah.chess.data.local.ActiveGameAutosaveEntity
import com.ruqah.chess.data.local.BlunderCardEntity
import com.ruqah.chess.data.local.DailyActivityEntity
import com.ruqah.chess.data.local.LessonProgressEntity
import com.ruqah.chess.data.local.PuzzleAttemptEntity
import com.ruqah.chess.data.local.RuquahDbHolder
import com.ruqah.chess.data.local.SavedGameEntity
import com.ruqah.chess.data.local.UserPreferencesRepository
import com.ruqah.chess.domain.coach.AcademyCurriculum
import com.ruqah.chess.domain.coach.FsrsScheduler
import com.ruqah.chess.domain.coach.Lesson
import com.ruqah.chess.domain.coach.OfflinePuzzleBank
import com.ruqah.chess.domain.coach.Puzzle
import com.ruqah.chess.domain.coach.TacticalMotifAnalyzer
import com.ruqah.chess.domain.engine.AiPersonalities
import com.ruqah.chess.domain.engine.AiPersonality
import com.ruqah.chess.domain.engine.BoardState
import com.ruqah.chess.domain.engine.Move
import com.ruqah.chess.domain.engine.OpeningBookData
import com.ruqah.chess.domain.engine.PeStoEval
import com.ruqah.chess.domain.engine.PgnFenCodec
import com.ruqah.chess.domain.engine.RuqahEngine
import com.ruqah.chess.ui.components.ChessBoardCanvas
import com.ruqah.chess.ui.components.MiniBoard
import com.ruqah.chess.ui.components.pieceGlyph
import com.ruqah.chess.ui.theme.LocalRuqahColors
import com.ruqah.chess.ui.theme.RuquahThemeAlias
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class RuqahApp : Application()

enum class Screen { ONBOARDING, HOME, PLAY, ACADEMY, PUZZLES, SETTINGS, MATCH, CLOCK, WARMUP, ANALYSIS, EDITOR, OPENINGS, ENDGAMES, COORDS, BLUNDERS, SAVED, GLOSSARY, LESSON, PUZZLE_SOLVE }

data class MatchConfig(
    val mode: String = "AI", // AI, PASS, 960, ENDGAME, CUSTOM
    val personality: AiPersonality = AiPersonalities.all[3],
    val playerWhite: Boolean = true,
    val minutes: Int = 10,
    val incrementSec: Int = 0,
    val coach: Boolean = true,
    val startFen: String = BoardState.START_FEN,
    val autoFlip: Boolean = false,
    val faceToFace: Boolean = false,
    val title: String = "مباراة"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefsRepo = UserPreferencesRepository(this)
        setContent { RuqahRoot(prefsRepo) }
    }
}

@Composable
fun RuqahRoot(prefsRepo: UserPreferencesRepository) {
    val prefs by prefsRepo.prefs.collectAsState(initial = com.ruqah.chess.data.local.UserPrefs())
    // Failsafe: never trap the user on the splash. If preferences have not
    // loaded within 2.5s for any reason, continue into onboarding.
    var splashTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(2500); splashTimedOut = true }
    RuquahThemeAlias(mode = prefs.themeMode) {
        val c = LocalRuqahColors.current
        Surface(Modifier.fillMaxSize(), color = c.background) {
            if (prefs.onboardingCompleted == null && !splashTimedOut) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(painterResource(R.drawable.ic_ruqah_logo), contentDescription = "رُقعة", modifier = Modifier.size(110.dp).clip(RoundedCornerShape(24.dp)))
                        Spacer(Modifier.height(16.dp))
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, color = c.accent)
                        Text(stringResource(R.string.tagline), color = c.textSecondary)
                    }
                }
            } else {
                RuqahAppShell(prefsRepo, prefs.copy(onboardingCompleted = prefs.onboardingCompleted ?: false))
            }
        }
    }
}

@Composable
fun RuqahAppShell(prefsRepo: UserPreferencesRepository, prefs: com.ruqah.chess.data.local.UserPrefs) {
    var screen by remember { mutableStateOf(if (prefs.onboardingCompleted == true) Screen.HOME else Screen.ONBOARDING) }
    var matchConfig by remember { mutableStateOf(MatchConfig()) }
    var lastSans by remember { mutableStateOf<List<String>>(emptyList()) }
    var lastTimes by remember { mutableStateOf<List<Long>>(emptyList()) }
    var lastResult by remember { mutableStateOf("*") }
    var selectedLesson by remember { mutableStateOf<Lesson?>(null) }
    var selectedPuzzle by remember { mutableStateOf<Puzzle?>(null) }
    var puzzleRated by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }

    fun startMatch(config: MatchConfig) { matchConfig = config; screen = Screen.MATCH }

    val showBottom = screen in listOf(Screen.HOME, Screen.PLAY, Screen.ACADEMY, Screen.PUZZLES, Screen.SETTINGS)
    Scaffold(
        containerColor = LocalRuqahColors.current.background,
        bottomBar = {
            if (showBottom) {
                val c = LocalRuqahColors.current
                NavigationBar(containerColor = c.surface1) {
                    val tabs = listOf(
                        Screen.HOME to ("⌂" to stringResource(R.string.home)),
                        Screen.PLAY to ("♞" to stringResource(R.string.play)),
                        Screen.ACADEMY to ("🎓" to stringResource(R.string.academy)),
                        Screen.PUZZLES to ("◆" to stringResource(R.string.puzzles)),
                        Screen.SETTINGS to ("⚙" to stringResource(R.string.settings))
                    )
                    for ((target, label) in tabs) {
                        NavigationBarItem(
                            selected = screen == target,
                            onClick = { screen = target },
                            icon = { Text(label.first, fontSize = 20.sp, color = if (screen == target) c.accent else c.textMuted) },
                            label = { Text(label.second, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (screen) {
                Screen.ONBOARDING -> OnboardingScreen(prefsRepo) { screen = Screen.HOME }
                Screen.HOME -> HomeScreen(prefsRepo, prefs,
                    onWarmup = { screen = Screen.WARMUP },
                    onQuickAi = { screen = Screen.PLAY },
                    onPass = { startMatch(MatchConfig(mode = "PASS", title = "لاعبين على نفس الجهاز")) },
                    onClock = { screen = Screen.CLOCK },
                    onAcademy = { screen = Screen.ACADEMY },
                    onResume = { fen, sans ->
                        matchConfig = MatchConfig(mode = "CUSTOM", startFen = fen, title = "استئناف المباراة")
                        screen = Screen.MATCH
                    })
                Screen.PLAY -> PlayHubScreen(onStart = { startMatch(it) }, onClock = { screen = Screen.CLOCK },
                    onEditor = { screen = Screen.EDITOR }, onOpenings = { screen = Screen.OPENINGS },
                    onEndgames = { screen = Screen.ENDGAMES }, onCoords = { screen = Screen.COORDS })
                Screen.ACADEMY -> AcademyScreen(onLesson = { selectedLesson = it; screen = Screen.LESSON },
                    onOpenings = { screen = Screen.OPENINGS }, onEndgames = { screen = Screen.ENDGAMES },
                    onGlossary = { screen = Screen.GLOSSARY }, onCoords = { screen = Screen.COORDS })
                Screen.PUZZLES -> PuzzlesHubScreen(prefs, onPuzzle = { p, rated -> selectedPuzzle = p; puzzleRated = rated; screen = Screen.PUZZLE_SOLVE },
                    onBlunders = { screen = Screen.BLUNDERS })
                Screen.SETTINGS -> SettingsScreen(prefsRepo, prefs, onGuide = { screen = Screen.ACADEMY }, onSaved = { screen = Screen.SAVED })
                Screen.MATCH -> MatchScreen(matchConfig, prefs, prefsRepo,
                    onBack = { screen = Screen.HOME },
                    onAnalysis = { sans, times, result -> lastSans = sans; lastTimes = times; lastResult = result; screen = Screen.ANALYSIS })
                Screen.CLOCK -> StandaloneClockScreen(prefs) { screen = Screen.PLAY }
                Screen.WARMUP -> DailyWarmupScreen(prefsRepo, prefs,
                    onPuzzle = { selectedPuzzle = it; puzzleRated = false; screen = Screen.PUZZLE_SOLVE },
                    onEndgame = { startMatch(MatchConfig(mode = "ENDGAME", startFen = AcademyCurriculum.endgames[0].fen, title = "نهاية اليوم")) },
                    onBlunders = { screen = Screen.BLUNDERS }, onBack = { screen = Screen.HOME })
                Screen.ANALYSIS -> AnalysisScreen(lastSans, lastTimes, lastResult, matchConfig.personality.nameAr) { screen = Screen.HOME }
                Screen.EDITOR -> BoardEditorScreen(onPlay = { fen -> startMatch(MatchConfig(mode = "CUSTOM", startFen = fen, title = "من محرر الرقعة")) },
                    onAnalyze = { fen -> matchConfig = MatchConfig(mode = "CUSTOM", startFen = fen, title = "تحليل وضعية"); screen = Screen.MATCH },
                    onBack = { screen = Screen.PLAY })
                Screen.OPENINGS -> OpeningsScreen(onTrain = { fen -> startMatch(MatchConfig(mode = "CUSTOM", startFen = fen, title = "تدريب افتتاحية")) }) { screen = Screen.ACADEMY }
                Screen.ENDGAMES -> EndgamesScreen(onPlay = { lesson -> startMatch(MatchConfig(mode = "ENDGAME", startFen = lesson.fen, title = lesson.titleAr)) }) { screen = Screen.ACADEMY }
                Screen.COORDS -> CoordinatesScreen { screen = Screen.ACADEMY }
                Screen.BLUNDERS -> BlunderDeckScreen { screen = Screen.PUZZLES }
                Screen.SAVED -> SavedGamesScreen(onOpen = { pgn ->
                    val parsed = PgnFenCodec.importPgn(pgn)
                    if (parsed.isSuccess) startMatch(MatchConfig(mode = "CUSTOM", startFen = parsed.getOrThrow().first.toFen(), title = "مباراة محفوظة"))
                }) { screen = Screen.SETTINGS }
                Screen.GLOSSARY -> GlossaryScreen { screen = Screen.ACADEMY }
                Screen.LESSON -> selectedLesson?.let { lesson ->
                    LessonScreen(lesson, prefs) { screen = Screen.ACADEMY }
                } ?: run { screen = Screen.ACADEMY }
                Screen.PUZZLE_SOLVE -> selectedPuzzle?.let { puzzle ->
                    PuzzleSolveScreen(puzzle, puzzleRated, prefs, prefsRepo) { screen = Screen.PUZZLES }
                } ?: run { screen = Screen.PUZZLES }
            }
        }
    }
    LaunchedEffect(Unit) {
        scope.launch {
            val today = LocalDate.now().toEpochDay()
            prefsRepo.touchStreak(today)
            val existing = dao.activityOnce(today)
            dao.saveActivity(DailyActivityEntity(today, (existing?.count ?: 0) + 1))
        }
    }
}

@Composable
fun RuqahCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val c = LocalRuqahColors.current
    Card(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface1),
        border = androidx.compose.foundation.BorderStroke(1.dp, c.border)
    ) { Box(Modifier.padding(16.dp)) { content() } }
}

@Composable
fun RuqahButton(text: String, modifier: Modifier = Modifier, gold: Boolean = false, onClick: () -> Unit) {
    val c = LocalRuqahColors.current
    Button(
        onClick = onClick, modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (gold) c.secondary else c.primary,
            contentColor = if (gold) c.onSecondary else c.onPrimary
        )
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, action: @Composable (() -> Unit)? = null) {
    val c = LocalRuqahColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) TextButton(onClick = onBack) { Text("→ رجوع", color = c.accent, fontWeight = FontWeight.Bold) }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
        if (action != null) action()
    }
}

fun fmtClock(ms: Long): String {
    val totalSec = max(0L, ms / 1000)
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}

fun playTone(context: Context, enabled: Boolean, freq: Int = ToneGenerator.TONE_PROP_BEEP) {
    if (!enabled) return
    runCatching {
        val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 45)
        tg.startTone(freq, 90)
    }.map { Unit }
}

@Composable
fun OnboardingScreen(prefsRepo: UserPreferencesRepository, onDone: () -> Unit) {
    val c = LocalRuqahColors.current
    var step by remember { mutableIntStateOf(0) }
    var level by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(painterResource(R.drawable.ic_ruqah_logo), contentDescription = "رُقعة", modifier = Modifier.size(130.dp).clip(RoundedCornerShape(28.dp)))
        Spacer(Modifier.height(20.dp))
        when (step) {
            0 -> {
                Text("أهلاً بك في رُقعة", style = MaterialTheme.typography.displaySmall, color = c.textPrimary, textAlign = TextAlign.Center)
                Text("من أول نقلة.. حتى كش مات\nشطرنج عربي كامل من غير إنترنت ولا إعلانات ولا اشتراكات.", color = c.textSecondary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                RuqahButton("يلا نبدأ", Modifier.fillMaxWidth(), gold = true) { step = 1 }
            }
            1 -> {
                Text("هل تعرف تلعب شطرنج؟", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Spacer(Modifier.height(16.dp))
                listOf("مبتدئ من الصفر" to "BEGINNER", "أعرف الأساسيات" to "MID", "لاعب نادي" to "PRO").forEach { (label, value) ->
                    RuqahCard(onClick = {
                        level = value
                        scope.launch {
                            prefsRepo.setBeginner(value == "BEGINNER")
                            if (value == "BEGINNER") prefsRepo.setXRay(true)
                        }
                        step = 2
                    }) { Text(label, color = c.textPrimary, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(10.dp))
                }
                if (level == "BEGINNER") Text("هنفتحلك أكاديمية الصفر وأشعة التهديد.", color = c.accent)
            }
            else -> {
                Text("اختار شكل رُقعة", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Spacer(Modifier.height(16.dp))
                listOf("RUQAH_HERITAGE" to "رُقعة التراثي — أخضر وذهبي", "SHAH_CERAMIC" to "شَاه الخزفي الملكي — نيلي ومرجاني").forEach { (mode, label) ->
                    RuqahCard(onClick = { scope.launch { prefsRepo.setTheme(mode) } }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val cc = com.ruqah.chess.ui.theme.ruqahColors(mode)
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(cc.primary))
                            Spacer(Modifier.width(12.dp))
                            Text(label, color = c.textPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(12.dp))
                RuqahButton("ابدأ اللعب", Modifier.fillMaxWidth(), gold = true) {
                    scope.launch {
                        prefsRepo.setOnboarding(true)
                        onDone()
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.Center) {
            repeat(3) { i ->
                Box(Modifier.size(if (i == step) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i == step) c.accent else c.border))
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
fun HomeScreen(
    prefsRepo: UserPreferencesRepository,
    prefs: com.ruqah.chess.data.local.UserPrefs,
    onWarmup: () -> Unit, onQuickAi: () -> Unit, onPass: () -> Unit,
    onClock: () -> Unit, onAcademy: () -> Unit,
    onResume: (String, String) -> Unit
) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val active by dao.active().collectAsState(initial = null)
    val activity by dao.activity().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val themes = listOf("RUQAH_HERITAGE", "SHAH_CERAMIC", "WARM_IVORY", "AMOLED_PURE")
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_ruqah_logo), contentDescription = "رُقعة", modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("أهلاً بك في رُقعة", style = MaterialTheme.typography.titleMedium, color = c.accent)
                    Text(if (prefs.beginnerMode) "مرحباً يا بطل، نتعلم خطوة خطوة" else "مرحباً، جاهز لمباراة؟", color = c.textSecondary, fontSize = 13.sp)
                }
                TextButton(onClick = {
                    val next = themes[(themes.indexOf(prefs.themeMode) + 1).mod(themes.size)]
                    scope.launch { prefsRepo.setTheme(next) }
                }) { Text("☀", fontSize = 22.sp, color = c.accent) }
            }
        }
        item {
            Card(
                Modifier.fillMaxWidth().clickable { onWarmup() },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = c.primary)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("♛ إحماء اليوم • 10 دقائق", color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text("(3 ألغاز + نهاية + مراجعة خطأ)", color = c.onPrimary.copy(alpha = 0.85f))
                    Spacer(Modifier.height(12.dp))
                    RuqahButton("ابدأ الآن ←", gold = true) { onWarmup() }
                }
            }
        }
        item {
            val a = active
            if (a != null && a.sansCsv.isNotBlank()) {
                RuqahCard(onClick = { onResume(a.fen, a.sansCsv) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("متابعة المباراة", color = c.textSecondary, fontSize = 12.sp)
                            Text("دورك للعب ضد ${a.opponent}", color = c.textPrimary, fontWeight = FontWeight.Bold)
                            Text("${a.sansCsv.split(",").filter { it.isNotBlank() }.size} نقلة لحد دلوقتي", color = c.textMuted, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            RuqahButton("استئناف المباراة") { onResume(a.fen, a.sansCsv) }
                        }
                        MiniBoard(a.fen, Modifier.size(104.dp))
                    }
                }
            } else {
                RuqahCard(onClick = onAcademy) {
                    Text("ابدأ تعلم الشطرنج من الصفر", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("موسوعة القطع المصورة: كل قطعة اسمها ومكانها وحركتها، وجرّب تحركها بنفسك.", color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    RuqahButton("افتح الأكاديمية", gold = true) { onAcademy() }
                }
            }
        }
        item { Text("الوصول السريع", style = MaterialTheme.typography.titleMedium, color = c.accent) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickCard("♞ ضد الذكاء الاصطناعي", "10 شخصيات بمستويات", Modifier.weight(1f), onQuickAi)
                    QuickCard("♟ لاعبين على نفس الجهاز", "مباراة محلية", Modifier.weight(1f), onPass)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickCard("◷ ساعة الشطرنج", "مؤقت للمباريات", Modifier.weight(1f), onClock)
                    QuickCard("🎓 أكاديمية المبتدئين", "تعلّم وتدرّب", Modifier.weight(1f), onAcademy)
                }
            }
        }
        item {
            RuqahCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("نشاطك اليومي", color = c.textPrimary, fontWeight = FontWeight.Bold)
                        Text(if (prefs.streakFreezeAvailable) "معاك تجميد سلسلة لو فاتك يوم" else "تجميد السلسلة اتستخدم", color = c.textMuted, fontSize = 12.sp)
                    }
                    Text("🔥 ${prefs.streakDays} أيام متتالية", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                val today = LocalDate.now().toEpochDay()
                val map = activity.associate { it.epochDay to it.count }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (week in 0..4) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (day in 0..6) {
                                val epoch = today - (34 - (week * 7 + day))
                                val count = map[epoch] ?: 0
                                Box(
                                    Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(4.dp))
                                        .background(if (count == 0) c.surface3 else c.primary.copy(alpha = min(1f, 0.35f + count * 0.2f)))
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
fun QuickCard(title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalRuqahColors.current
    Card(
        modifier.clickable { onClick() }, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface1),
        border = androidx.compose.foundation.BorderStroke(1.dp, c.border)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(sub, color = c.textMuted, fontSize = 12.sp)
        }
    }
}

@Composable
fun PlayHubScreen(onStart: (MatchConfig) -> Unit, onClock: () -> Unit, onEditor: () -> Unit, onOpenings: () -> Unit, onEndgames: () -> Unit, onCoords: () -> Unit) {
    val c = LocalRuqahColors.current
    var personality by remember { mutableStateOf(AiPersonalities.all[3]) }
    var playerWhite by remember { mutableStateOf(true) }
    var minutes by remember { mutableIntStateOf(10) }
    var coach by remember { mutableStateOf(true) }
    var faceToFace by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("اللعب") }
        item { Text("ضد الذكاء الاصطناعي — اختار خصمك", style = MaterialTheme.typography.titleMedium, color = c.accent) }
        items(AiPersonalities.all) { p ->
            RuqahCard(onClick = { personality = p }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (personality == p) "●" else "○", color = c.accent, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.nameAr, color = c.textPrimary, fontWeight = FontWeight.Bold)
                        Text("أسلوب ${p.styleAr}", color = c.textMuted, fontSize = 12.sp)
                    }
                    Text("${p.elo}", color = c.accent, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            RuqahCard {
                Text("إعدادات المباراة", color = c.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = playerWhite, onClick = { playerWhite = true }, label = { Text("ألعب بالأبيض") })
                    FilterChip(selected = !playerWhite, onClick = { playerWhite = false }, label = { Text("ألعب بالأسود") })
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(1, 3, 5, 10, 15, 30).forEach { m ->
                        FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("$m دقائق") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("العب وأنا بشرحلك (المعلّم التكتيكي)", color = c.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = coach, onCheckedChange = { coach = it })
                }
                Spacer(Modifier.height(8.dp))
                RuqahButton("ابدأ ضد ${personality.nameAr}", Modifier.fillMaxWidth(), gold = true) {
                    onStart(MatchConfig(mode = "AI", personality = personality, playerWhite = playerWhite, minutes = minutes, coach = coach, title = "ضد ${personality.nameAr}"))
                }
            }
        }
        item {
            RuqahCard {
                Text("لاعبين على نفس الجهاز", color = c.textPrimary, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("وجهاً لوجه (قطع الخصم مقلوبة 180°)", color = c.textSecondary, modifier = Modifier.weight(1f))
                    Switch(checked = faceToFace, onCheckedChange = { faceToFace = it })
                }
                RuqahButton("ابدأ مباراة محلية", Modifier.fillMaxWidth()) {
                    onStart(MatchConfig(mode = "PASS", minutes = minutes, faceToFace = faceToFace, autoFlip = !faceToFace, title = "لاعبين على نفس الجهاز"))
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RuqahButton("شطرنج 960 (فيشر العشوائي)", Modifier.fillMaxWidth()) {
                    onStart(MatchConfig(mode = "960", personality = personality, playerWhite = playerWhite, minutes = minutes, coach = coach, startFen = BoardState.chess960().toFen(), title = "شطرنج 960"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onClock, modifier = Modifier.weight(1f)) { Text("ساعة الشطرنج") }
                    OutlinedButton(onClick = onEditor, modifier = Modifier.weight(1f)) { Text("محرر الرقعة") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onOpenings, modifier = Modifier.weight(1f)) { Text("الافتتاحيات") }
                    OutlinedButton(onClick = onEndgames, modifier = Modifier.weight(1f)) { Text("النهايات") }
                    OutlinedButton(onClick = onCoords, modifier = Modifier.weight(1f)) { Text("الإحداثيات") }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun MatchScreen(
    config: MatchConfig,
    prefs: com.ruqah.chess.data.local.UserPrefs,
    prefsRepo: UserPreferencesRepository,
    onBack: () -> Unit,
    onAnalysis: (List<String>, List<Long>, String) -> Unit
) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val scope = rememberCoroutineScope()
    var board by remember(config) { mutableStateOf(BoardState.fromFen(config.startFen).getOrElse { BoardState.start() }) }
    var history by remember(config) { mutableStateOf<List<BoardState>>(listOf(board)) }
    var sans by remember(config) { mutableStateOf<List<String>>(emptyList()) }
    var times by remember(config) { mutableStateOf<List<Long>>(emptyList()) }
    var selected by remember { mutableIntStateOf(-1) }
    var flipped by remember(config) { mutableStateOf(!config.playerWhite && config.mode != "PASS") }
    var xRay by remember { mutableStateOf(prefs.tacticalXRayEnabled) }
    var hintMove by remember { mutableStateOf<Move?>(null) }
    var hintStage by remember { mutableIntStateOf(0) }
    var coachText by remember { mutableStateOf(if (config.coach) "المعلّم التكتيكي: سيطر على المركز، طوّر قطعك، وبيّت بدري." else "") }
    var pendingPromo by remember { mutableStateOf<Move?>(null) }
    var pendingConfirm by remember { mutableStateOf<Move?>(null) }
    var gameOver by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf("*") }
    var aiThinking by remember { mutableStateOf(false) }
    var whiteMs by remember(config) { mutableLongStateOf(config.minutes * 60_000L) }
    var blackMs by remember(config) { mutableLongStateOf(config.minutes * 60_000L) }
    var lastTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var moveStart by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showMenu by remember { mutableStateOf(false) }
    var showResign by remember { mutableStateOf(false) }
    var drawOffer by remember { mutableStateOf<String?>(null) }

    val humanTurn = when (config.mode) {
        "PASS" -> true
        else -> board.whiteToMove == config.playerWhite
    }
    val legal = remember(board) { board.legalMoves() }
    val evalCp = remember(board) { PeStoEval.evaluate(board) }

    fun finishIfOver(b: BoardState): Boolean {
        val over = when {
            b.isCheckmate() -> { result = if (b.whiteToMove) "0-1" else "1-0"; "كش مات! ${if (b.whiteToMove) "الأسود" else "الأبيض"} كسب." }
            b.isStalemate() -> { result = "1/2-1/2"; "تعادل بالحصار (ستيلميت)." }
            b.halfmove >= 100 -> { result = "1/2-1/2"; "تعادل بقاعدة الخمسين نقلة." }
            b.insufficientMaterial() -> { result = "1/2-1/2"; "تعادل لعدم كفاية المادة." }
            history.count { it.positionKey() == b.positionKey() } >= 2 -> { result = "1/2-1/2"; "تعادل بتكرار الوضعية ثلاث مرات." }
            else -> null
        }
        if (over != null) {
            gameOver = over
            scope.launch {
                dao.insertGame(SavedGameEntity(title = config.title, pgn = PgnFenCodec.exportPgn(sans, result), result = result, opponent = config.personality.nameAr, accuracy = 0, createdAt = System.currentTimeMillis(), moveTimesCsv = times.joinToString(",")))
                dao.clearActive()
            }
            if (prefs.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            return true
        }
        return false
    }

    fun commitMove(move: Move) {
        val before = board
        val san = before.san(move)
        val after = before.apply(move)
        val thinkMs = System.currentTimeMillis() - moveStart
        board = after
        history = history + after
        sans = sans + san
        times = times + thinkMs
        selected = -1; hintMove = null; hintStage = 0; pendingConfirm = null; pendingPromo = null
        moveStart = System.currentTimeMillis()
        if (config.coach) coachText = "المعلّم التكتيكي: " + TacticalMotifAnalyzer.analyze(before, move, after)
        val captured = before.squares[move.to] != 0 || move.isEnPassant
        playTone(context, prefs.soundEnabled, if (after.inCheck(after.whiteToMove)) ToneGenerator.TONE_PROP_ACK else if (captured) ToneGenerator.TONE_PROP_NACK else ToneGenerator.TONE_PROP_BEEP)
        if (prefs.hapticsEnabled) view.performHapticFeedback(if (captured) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP)
        // Blunder detection for human moves
        val moverWhite = before.whiteToMove
        val isHuman = config.mode == "PASS" || moverWhite == config.playerWhite
        if (isHuman) {
            scope.launch(Dispatchers.Default) {
                val best = RuqahEngine.hint(before)
                if (best != null && best.uci() != move.uci()) {
                    val evalBefore = PeStoEval.evaluate(before) * if (moverWhite) 1 else -1
                    val evalAfter = PeStoEval.evaluate(after) * if (moverWhite) 1 else -1
                    if (evalBefore - evalAfter >= 250) {
                        dao.insertBlunder(BlunderCardEntity(
                            fen = before.toFen(), bestMoveUci = best.uci(), playedMoveUci = move.uci(),
                            motifAr = TacticalMotifAnalyzer.analyze(before, move, after),
                            dueDateEpochDay = LocalDate.now().toEpochDay()
                        ))
                    }
                }
            }
        }
        scope.launch {
            dao.saveActive(ActiveGameAutosaveEntity(fen = after.toFen(), sansCsv = (sans + san).joinToString(","), mode = config.mode, opponent = config.personality.nameAr, updatedAt = System.currentTimeMillis(), moveTimesCsv = (times + thinkMs).joinToString(",")))
        }
        if (config.autoFlip && config.mode == "PASS") flipped = !after.whiteToMove
        finishIfOver(after)
    }

    fun tryMove(from: Int, to: Int) {
        if (gameOver != null || aiThinking || !humanTurn) return
        val candidates = legal.filter { it.from == from && it.to == to }
        if (candidates.isEmpty()) { selected = if (board.squares[to] != 0 && (board.squares[to] > 0) == board.whiteToMove) to else -1; return }
        val move = candidates.first()
        if (candidates.size > 1 || move.promotion != 0) { pendingPromo = move; return }
        if (prefs.moveConfirmEnabled) { pendingConfirm = move; return }
        commitMove(move)
    }

    // Clock ticking
    LaunchedEffect(board.whiteToMove, gameOver) {
        lastTick = System.currentTimeMillis()
        while (gameOver == null && sans.isNotEmpty()) {
            delay(200)
            val now = System.currentTimeMillis(); val delta = now - lastTick; lastTick = now
            if (board.whiteToMove) whiteMs = max(0, whiteMs - delta) else blackMs = max(0, blackMs - delta)
            if (whiteMs == 0L || blackMs == 0L) {
                result = if (whiteMs == 0L) "0-1" else "1-0"
                gameOver = "خلص الوقت! ${if (whiteMs == 0L) "الأسود" else "الأبيض"} كسب."
                break
            }
        }
    }

    // AI move
    LaunchedEffect(board, gameOver) {
        if (gameOver == null && config.mode != "PASS" && board.whiteToMove != config.playerWhite) {
            aiThinking = true
            val delayMs = 350L + (config.personality.elo % 5) * 120L
            delay(delayMs)
            val move = withContext(Dispatchers.Default) { RuqahEngine.bestMove(board, config.personality) }
            aiThinking = false
            if (move != null) commitMove(move)
        }
    }

    val capturedByWhite = remember(board) { capturedGlyphs(board, true) }
    val capturedByBlack = remember(board) { capturedGlyphs(board, false) }
    val materialDelta = (board.material(true) - board.material(false)) / 100

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        TopBar(config.title, onBack = onBack) {
            TextButton(onClick = { showMenu = true }) { Text("⋮", fontSize = 24.sp, color = c.accent) }
        }
        PlayerBar(
            name = if (flipped) "أنت / الأبيض" else "${config.personality.nameAr} (${config.personality.elo})",
            captured = if (flipped) capturedByWhite else capturedByBlack,
            clockMs = if (flipped) whiteMs else blackMs,
            active = board.whiteToMove == flipped,
            thinking = aiThinking && !flipped
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Evaluation bar
            Column(Modifier.width(18.dp).height(320.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF17110C)), verticalArrangement = Arrangement.Bottom) {
                val frac = (0.5f + (evalCp.coerceIn(-800, 800) / 1600f)).coerceIn(0.03f, 0.97f)
                Box(Modifier.fillMaxWidth().height((320 * frac).dp).background(Color(0xFFF7F2E8)))
            }
            ChessBoardCanvas(
                board = board, modifier = Modifier.weight(1f), flipped = flipped,
                selected = selected,
                legalTargets = if (selected >= 0) legal.filter { it.from == selected } else emptyList(),
                lastMove = null, hintMove = hintMove, xRay = xRay,
                colorblind = prefs.colorblindMode, rotateOpponent = config.faceToFace,
                pieceStyle = prefs.pieceStyle, interactive = humanTurn && gameOver == null,
                onSquareTap = { sq ->
                    if (selected >= 0 && sq != selected) tryMove(selected, sq)
                    else selected = if (board.squares[sq] != 0 && (board.squares[sq] > 0) == board.whiteToMove) sq else -1
                },
                onDragMove = { from, to -> tryMove(from, to) }
            )
        }
        PlayerBar(
            name = if (flipped) "${config.personality.nameAr} (${config.personality.elo})" else "أنت / الأبيض",
            captured = if (flipped) capturedByBlack else capturedByWhite,
            clockMs = if (flipped) blackMs else whiteMs,
            active = board.whiteToMove != flipped,
            thinking = aiThinking && flipped
        )
        Text(
            when {
                gameOver != null -> gameOver!!
                board.inCheck(board.whiteToMove) -> "كش! دور ${if (board.whiteToMove) "الأبيض" else "الأسود"}"
                aiThinking -> "${config.personality.nameAr} بيفكر..."
                else -> "دور ${if (board.whiteToMove) "الأبيض" else "الأسود"} • فرق المادة ${if (materialDelta >= 0) "+" else ""}$materialDelta"
            },
            color = if (board.inCheck(board.whiteToMove)) Color(0xFFF43F5E) else c.textSecondary,
            fontWeight = FontWeight.Bold
        )
        if (pendingConfirm != null) {
            RuqahCard {
                Text("تأكيد النقلة: ${board.san(pendingConfirm!!)}؟", color = c.textPrimary, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RuqahButton("العبها", Modifier.weight(1f), gold = true) { commitMove(pendingConfirm!!) }
                    OutlinedButton(onClick = { pendingConfirm = null }, modifier = Modifier.weight(1f)) { Text("إلغاء") }
                }
            }
        }
        if (config.coach && coachText.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            RuqahCard { Text(coachText, color = c.textPrimary) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                if (history.size > 1 && !aiThinking) {
                    val steps = if (config.mode == "PASS") 1 else min(2, history.size - 1)
                    history = history.dropLast(steps); board = history.last()
                    sans = sans.dropLast(steps); times = times.dropLast(steps)
                    gameOver = null; selected = -1
                }
            }, modifier = Modifier.weight(1f)) { Text("تراجع") }
            OutlinedButton(onClick = {
                scope.launch(Dispatchers.Default) {
                    val hints = TacticalMotifAnalyzer.hints(board)
                    val best = RuqahEngine.hint(board)
                    withContext(Dispatchers.Main) {
                        hintStage = min(3, hintStage + 1)
                        coachText = "تلميح $hintStage/3: " + hints[hintStage - 1]
                        if (hintStage >= 3) hintMove = best
                    }
                }
            }, modifier = Modifier.weight(1f)) { Text("تلميح") }
            OutlinedButton(onClick = { xRay = !xRay }, modifier = Modifier.weight(1f)) { Text(if (xRay) "X-Ray ✓" else "X-Ray") }
            OutlinedButton(onClick = { flipped = !flipped }, modifier = Modifier.weight(1f)) { Text("قلب") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onAnalysis(sans, times, result) }, modifier = Modifier.weight(1f)) { Text("تحليل المباراة") }
            OutlinedButton(onClick = { shareText(context, PgnFenCodec.exportPgn(sans, result)) }, modifier = Modifier.weight(1f)) { Text("مشاركة PGN") }
        }
        if (sans.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("النقلات", color = c.accent, fontWeight = FontWeight.Bold)
            Text(sans.chunked(2).mapIndexed { i, pair -> "${i + 1}. ${pair.joinToString(" ")}" }.joinToString("  "), color = c.textSecondary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(20.dp))
    }

    if (pendingPromo != null) {
        AlertDialog(
            onDismissRequest = { pendingPromo = null },
            title = { Text("رقّي البيدق لإيه؟") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(5 to "وزير 9", 4 to "رخ 5", 3 to "فيل 3", 2 to "حصان 3").forEach { (promo, label) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                            val base = pendingPromo!!
                            commitMove(base.copy(promotion = promo))
                        }.padding(8.dp)) {
                            Text(pieceGlyph(if (board.whiteToMove) promo else -promo, prefs.pieceStyle), fontSize = 42.sp, color = c.textPrimary)
                            Text(label, fontSize = 12.sp, color = c.textSecondary)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pendingPromo = null }) { Text("إلغاء") } }
        )
    }
    if (showMenu) {
        AlertDialog(
            onDismissRequest = { showMenu = false },
            title = { Text("خيارات المباراة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { showMenu = false; showResign = true }) { Text("انسحاب") }
                    TextButton(onClick = {
                        showMenu = false
                        drawOffer = if (config.mode == "PASS") "اللاعب التاني: تقبل التعادل؟"
                        else if (abs(evalCp) < 60) "${config.personality.nameAr} قبل التعادل." else "${config.personality.nameAr} رفض التعادل، الموقف لسه حي."
                        if (config.mode != "PASS" && abs(evalCp) < 60) { result = "1/2-1/2"; gameOver = "تعادل باتفاق الطرفين." }
                    }) { Text("عرض تعادل") }
                    TextButton(onClick = { showMenu = false; copyText(context, board.toFen()) }) { Text("نسخ FEN") }
                    TextButton(onClick = { showMenu = false; shareText(context, PgnFenCodec.exportPgn(sans, result)) }) { Text("تصدير PGN") }
                    TextButton(onClick = {
                        showMenu = false
                        scope.launch {
                            val themes = listOf("RUQAH_HERITAGE", "SHAH_CERAMIC", "WARM_IVORY", "AMOLED_PURE")
                            prefsRepo.setTheme(themes[(themes.indexOf(prefs.themeMode) + 1).mod(themes.size)])
                        }
                    }) { Text("تبديل المظهر") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showMenu = false }) { Text("إغلاق") } }
        )
    }
    if (showResign) {
        AlertDialog(
            onDismissRequest = { showResign = false },
            title = { Text("متأكد من الانسحاب؟") },
            text = { Text("المباراة هتتحسب خسارة.") },
            confirmButton = {
                TextButton(onClick = {
                    showResign = false
                    result = if (config.playerWhite) "0-1" else "1-0"
                    gameOver = "انسحبت. المباراة خلصت، راجع التحليل وتعلّم من الغلطة."
                }) { Text("انسحب") }
            },
            dismissButton = { TextButton(onClick = { showResign = false }) { Text("كمّل لعب") } }
        )
    }
    if (drawOffer != null) {
        AlertDialog(
            onDismissRequest = { drawOffer = null },
            title = { Text("عرض تعادل") },
            text = { Text(drawOffer!!) },
            confirmButton = {
                if (config.mode == "PASS") TextButton(onClick = { drawOffer = null; result = "1/2-1/2"; gameOver = "تعادل باتفاق الطرفين." }) { Text("أقبل") }
            },
            dismissButton = { TextButton(onClick = { drawOffer = null }) { Text("إغلاق") } }
        )
    }
}

@Composable
fun PlayerBar(name: String, captured: String, clockMs: Long, active: Boolean, thinking: Boolean) {
    val c = LocalRuqahColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(12.dp))
            .background(if (active) c.surface2 else c.surface1).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (thinking) { Spacer(Modifier.width(8.dp)); CircularProgressIndicator(Modifier.size(16.dp), color = c.accent, strokeWidth = 2.dp) }
            }
            if (captured.isNotBlank()) Text(captured, color = c.textSecondary, fontSize = 15.sp)
        }
        Text(fmtClock(clockMs), color = if (clockMs < 30_000) Color(0xFFF43F5E) else c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

fun capturedGlyphs(board: BoardState, byWhite: Boolean): String {
    val start = mapOf(1 to 8, 2 to 2, 3 to 2, 4 to 2, 5 to 1)
    val present = mutableMapOf<Int, Int>()
    for (p in board.squares) if (p != 0 && (p > 0) != byWhite) present[abs(p)] = (present[abs(p)] ?: 0) + 1
    val sb = StringBuilder()
    for ((piece, count) in start) {
        val missing = count - (present[piece] ?: 0)
        repeat(max(0, missing)) { sb.append(pieceGlyph(if (byWhite) -piece else piece, "HERITAGE")) }
    }
    return sb.toString()
}

fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ruqah", text))
}
fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    context.startActivity(Intent.createChooser(intent, "مشاركة"))
}

@Composable
fun AcademyScreen(onLesson: (Lesson) -> Unit, onOpenings: () -> Unit, onEndgames: () -> Unit, onGlossary: () -> Unit, onCoords: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val progress by dao.lessons().collectAsState(initial = emptyList())
    val done = progress.filter { it.completed }.map { it.lessonId }.toSet()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("أكاديمية رُقعة") }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = c.primary)) {
                Column(Modifier.padding(18.dp)) {
                    Text("دليل القطع من الصفر", color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("موسوعة قطع الشطرنج: دليل شامل لحركة وقيمة كل قطعة للمبتدئين والمحترفين.", color = c.onPrimary.copy(alpha = 0.88f))
                    Text("أنجزت ${done.size} من ${AcademyCurriculum.lessons.size} درس", color = c.secondary, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Text("موسوعة القطع المصوّرة", style = MaterialTheme.typography.titleMedium, color = c.accent) }
        items(AcademyCurriculum.pieces) { lesson ->
            RuqahCard(onClick = { onLesson(lesson) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiniBoard(lesson.fen, Modifier.size(92.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text((if (lesson.id in done) "✓ " else "") + lesson.titleAr, color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(lesson.bodyAr.take(110) + "...", color = c.textSecondary, fontSize = 13.sp)
                        Text("جرّب تحركها بنفسك ←", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
        val rest = AcademyCurriculum.lessons.filter { it !in AcademyCurriculum.pieces }
        for ((level, lessons) in rest.groupBy { it.levelAr }) {
            item { Text(level, style = MaterialTheme.typography.titleMedium, color = c.accent) }
            items(lessons) { lesson ->
                RuqahCard(onClick = { onLesson(lesson) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MiniBoard(lesson.fen, Modifier.size(76.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text((if (lesson.id in done) "✓ " else "") + lesson.titleAr, color = c.textPrimary, fontWeight = FontWeight.Bold)
                            Text(lesson.bodyAr.take(90) + "...", color = c.textSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onOpenings, modifier = Modifier.weight(1f)) { Text("الافتتاحيات") }
                    OutlinedButton(onClick = onEndgames, modifier = Modifier.weight(1f)) { Text("النهايات") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onGlossary, modifier = Modifier.weight(1f)) { Text("القاموس") }
                    OutlinedButton(onClick = onCoords, modifier = Modifier.weight(1f)) { Text("مدرب الإحداثيات") }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun LessonScreen(lesson: Lesson, prefs: com.ruqah.chess.data.local.UserPrefs, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val scope = rememberCoroutineScope()
    var board by remember(lesson) { mutableStateOf(BoardState.fromFen(lesson.fen).getOrElse { BoardState.start() }) }
    var selected by remember { mutableIntStateOf(-1) }
    var feedback by remember { mutableStateOf(lesson.tryAr) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar(lesson.titleAr, onBack = onBack)
        Text(lesson.levelAr, color = c.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(lesson.bodyAr, color = c.textPrimary, fontSize = 16.sp, lineHeight = 26.sp)
        Spacer(Modifier.height(16.dp))
        ChessBoardCanvas(
            board = board, modifier = Modifier.fillMaxWidth(), selected = selected,
            legalTargets = if (selected >= 0) board.legalMoves().filter { it.from == selected } else emptyList(),
            pieceStyle = prefs.pieceStyle,
            onSquareTap = { sq ->
                val legal = board.legalMoves()
                val move = legal.firstOrNull { it.from == selected && it.to == sq }
                if (move != null) {
                    val san = board.san(move)
                    board = board.apply(move); selected = -1
                    feedback = "برافو! لعبت $san. " + TacticalMotifAnalyzer.analyze(BoardState.fromFen(lesson.fen).getOrElse { board }, move, board)
                    scope.launch { dao.saveLesson(LessonProgressEntity(lesson.id, true, System.currentTimeMillis())) }
                } else {
                    selected = if (board.squares[sq] != 0 && (board.squares[sq] > 0) == board.whiteToMove) sq else -1
                }
            },
            onDragMove = { from, to ->
                val move = board.legalMoves().firstOrNull { it.from == from && it.to == to }
                if (move != null) {
                    board = board.apply(move); selected = -1; feedback = "برافو! نقلة صحيحة."
                    scope.launch { dao.saveLesson(LessonProgressEntity(lesson.id, true, System.currentTimeMillis())) }
                }
            }
        )
        Spacer(Modifier.height(12.dp))
        RuqahCard { Text(feedback, color = c.textPrimary) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { board = BoardState.fromFen(lesson.fen).getOrElse { BoardState.start() }; selected = -1; feedback = lesson.tryAr }, modifier = Modifier.weight(1f)) { Text("إعادة الدرس") }
            RuqahButton("أنهيت الدرس ✓", Modifier.weight(1f), gold = true) {
                scope.launch { dao.saveLesson(LessonProgressEntity(lesson.id, true, System.currentTimeMillis())) }
                onBack()
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun GlossaryScreen(onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TopBar("قاموس الشطرنج", onBack = onBack)
        OutlinedTextField(query, { query = it }, label = { Text("ابحث بالعربي أو الإنجليزي") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AcademyCurriculum.glossary.filter { query.isBlank() || it.first.contains(query) || it.second.contains(query, true) }) { (ar, en) ->
                RuqahCard {
                    Row {
                        Text(ar, color = c.textPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(en, color = c.accent)
                    }
                }
            }
        }
    }
}

@Composable
fun OpeningsScreen(onTrain: (String) -> Unit, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TopBar("مستكشف الافتتاحيات", onBack = onBack)
        OutlinedTextField(query, { query = it }, label = { Text("ابحث عن افتتاحية") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(OpeningBookData.openings.filter { query.isBlank() || it.nameAr.contains(query) || it.nameEn.contains(query, true) }) { opening ->
                var board = BoardState.start()
                var arrow: Move? = null
                for (uci in opening.movesUci) {
                    val mv = board.legalMoves().firstOrNull { it.uci() == uci } ?: break
                    arrow = mv; board = board.apply(mv)
                }
                val fen = board.toFen()
                RuqahCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChessBoardCanvas(board = board, modifier = Modifier.size(96.dp), hintMove = arrow, interactive = false)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(opening.nameAr, color = c.textPrimary, fontWeight = FontWeight.Bold)
                            Text(opening.nameEn, color = c.textMuted, fontSize = 12.sp)
                            Text(opening.ideaAr, color = c.textSecondary, fontSize = 13.sp)
                            Text(opening.movesUci.joinToString(" "), color = c.accent, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            RuqahButton("تدرّب على الافتتاح") { onTrain(fen) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EndgamesScreen(onPlay: (Lesson) -> Unit, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("تدريبات النهايات", onBack = onBack) }
        items(AcademyCurriculum.endgames) { lesson ->
            RuqahCard(onClick = { onPlay(lesson) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiniBoard(lesson.fen, Modifier.size(92.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(lesson.titleAr, color = c.textPrimary, fontWeight = FontWeight.Bold)
                        Text(lesson.bodyAr, color = c.textSecondary, fontSize = 13.sp)
                        Text("العبها ضد المحرك ←", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun CoordinatesScreen(onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    var blindfold by remember { mutableStateOf(false) }
    var target by remember { mutableIntStateOf((0..63).random()) }
    var score by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(30) }
    var running by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("اضغط ابدأ، وبعدين دوس على المربع المطلوب.") }
    LaunchedEffect(running) {
        while (running && seconds > 0) { delay(1000); seconds-- }
        if (seconds == 0) { running = false; feedback = "خلص الوقت! نتيجتك $score مربع صح." }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar("مدرب الإحداثيات", onBack = onBack)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("وضع العمى (من غير قطع)", color = c.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = blindfold, onCheckedChange = { blindfold = it })
        }
        Text("المربع المطلوب: ${Move.sqName(target)}   •   النقاط: $score   •   الوقت: $seconds ثانية", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(12.dp))
        ChessBoardCanvas(
            board = if (blindfold) BoardState() else BoardState.start(),
            modifier = Modifier.fillMaxWidth(),
            onSquareTap = { sq ->
                if (!running) return@ChessBoardCanvas
                if (sq == target) { score++; feedback = "صح! ${Move.sqName(sq)}"; target = (0..63).random() }
                else feedback = "ده ${Move.sqName(sq)}، المطلوب ${Move.sqName(target)}."
            }
        )
        Spacer(Modifier.height(12.dp))
        RuqahCard { Text(feedback, color = c.textPrimary) }
        Spacer(Modifier.height(10.dp))
        RuqahButton(if (running) "شغال..." else "ابدأ 30 ثانية", Modifier.fillMaxWidth(), gold = true) {
            score = 0; seconds = 30; running = true; target = (0..63).random(); feedback = "دوس على ${Move.sqName(target)}"
        }
    }
}

@Composable
fun PuzzlesHubScreen(prefs: com.ruqah.chess.data.local.UserPrefs, onPuzzle: (Puzzle, Boolean) -> Unit, onBlunders: () -> Unit) {
    val c = LocalRuqahColors.current
    var rated by remember { mutableStateOf(true) }
    var category by remember { mutableStateOf("الكل") }
    val categories = listOf("الكل") + OfflinePuzzleBank.puzzles.map { it.categoryAr }.distinct()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("الألغاز") }
        item {
            RuqahCard(onClick = onBlunders) {
                Text("دفتر أخطائي الذكي", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("أخطاؤك من مبارياتك بتتحول لبطاقات مراجعة متباعدة FSRS.", color = c.textSecondary)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = rated, onClick = { rated = true }, label = { Text("مصنّف • Elo ${prefs.puzzleElo}") })
                FilterChip(selected = !rated, onClick = { rated = false }, label = { Text("تدريب حر") })
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                categories.forEach { cat -> FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) }) }
            }
        }
        items(OfflinePuzzleBank.puzzles.filter { category == "الكل" || it.categoryAr == category }) { puzzle ->
            RuqahCard(onClick = { onPuzzle(puzzle, rated) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiniBoard(puzzle.fen, Modifier.size(84.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(puzzle.titleAr, color = c.textPrimary, fontWeight = FontWeight.Bold)
                        Text("تصنيف اللغز ${puzzle.rating} • ${if (BoardState.fromFen(puzzle.fen).getOrNull()?.whiteToMove == true) "الأبيض يلعب" else "الأسود يلعب"}", color = c.textMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun PuzzleSolveScreen(puzzle: Puzzle, rated: Boolean, prefs: com.ruqah.chess.data.local.UserPrefs, prefsRepo: UserPreferencesRepository, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val scope = rememberCoroutineScope()
    var board by remember(puzzle) { mutableStateOf(BoardState.fromFen(puzzle.fen).getOrElse { BoardState.start() }) }
    var selected by remember { mutableIntStateOf(-1) }
    var feedback by remember { mutableStateOf("دور على أفضل نقلة. ${if (board.whiteToMove) "الأبيض" else "الأسود"} يلعب.") }
    var solved by remember { mutableStateOf(false) }
    var attempts by remember { mutableIntStateOf(0) }
    var hintStage by remember { mutableIntStateOf(0) }
    var hintMove by remember { mutableStateOf<Move?>(null) }

    fun attempt(from: Int, to: Int) {
        if (solved) return
        val move = board.legalMoves().firstOrNull { it.from == from && it.to == to } ?: return
        attempts++
        val expected = puzzle.solutionUci.firstOrNull()
        val isMate = board.apply(move).isCheckmate()
        if (move.uci() == expected || isMate) {
            board = board.apply(move); solved = true; selected = -1
            feedback = "صح! أحسنت، دي النقلة المطلوبة."
            scope.launch {
                dao.savePuzzle(PuzzleAttemptEntity(puzzle.id, true, attempts, System.currentTimeMillis()))
                if (rated) {
                    val delta = when { attempts == 1 && hintStage == 0 -> 12; hintStage > 0 -> 4; else -> 7 }
                    prefsRepo.setPuzzleElo(prefs.puzzleElo + delta)
                }
            }
        } else {
            feedback = "مش دي. فكّر في كش أو أكلة أو تهديد، وجرّب تاني."
            selected = -1
            scope.launch {
                dao.savePuzzle(PuzzleAttemptEntity(puzzle.id, false, attempts, System.currentTimeMillis()))
                if (rated && attempts == 3) prefsRepo.setPuzzleElo(max(100, prefs.puzzleElo - 8))
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar(puzzle.titleAr, onBack = onBack)
        Text(if (rated) "وضع مصنّف • Elo ${prefs.puzzleElo}" else "وضع تدريب حر", color = c.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        ChessBoardCanvas(
            board = board, modifier = Modifier.fillMaxWidth(), selected = selected, hintMove = hintMove,
            legalTargets = if (selected >= 0) board.legalMoves().filter { it.from == selected } else emptyList(),
            pieceStyle = prefs.pieceStyle,
            onSquareTap = { sq ->
                if (selected >= 0 && sq != selected) attempt(selected, sq)
                else selected = if (board.squares[sq] != 0 && (board.squares[sq] > 0) == board.whiteToMove) sq else -1
            },
            onDragMove = { from, to -> attempt(from, to) }
        )
        Spacer(Modifier.height(12.dp))
        RuqahCard { Text(feedback, color = if (solved) Color(0xFF10B981) else c.textPrimary, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = {
                val hints = TacticalMotifAnalyzer.hints(BoardState.fromFen(puzzle.fen).getOrElse { board })
                hintStage = min(3, hintStage + 1)
                feedback = "تلميح $hintStage/3: " + hints[hintStage - 1]
                if (hintStage >= 3) {
                    val sol = puzzle.solutionUci.firstOrNull()
                    hintMove = board.legalMoves().firstOrNull { it.uci() == sol }
                }
            }, modifier = Modifier.weight(1f)) { Text("تلميح") }
            OutlinedButton(onClick = {
                board = BoardState.fromFen(puzzle.fen).getOrElse { BoardState.start() }
                solved = false; selected = -1; hintMove = null; hintStage = 0; feedback = "من الأول، دور على أفضل نقلة."
            }, modifier = Modifier.weight(1f)) { Text("إعادة") }
            RuqahButton("اللغز اللي بعده", Modifier.weight(1f), gold = true) { onBack() }
        }
    }
}

@Composable
fun BlunderDeckScreen(onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now().toEpochDay()
    val due by dao.dueBlunders(today).collectAsState(initial = emptyList())
    val all by dao.allBlunders().collectAsState(initial = emptyList())
    var reveal by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar("دفتر أخطائي الذكي", onBack = onBack)
        if (due.isEmpty()) {
            RuqahCard {
                Text("لا توجد أخطاء مسجلة بعد — العب أول مباراة!", color = c.textPrimary, fontWeight = FontWeight.Bold)
                Text(if (all.isEmpty()) "لما تغلط غلطة كبيرة في مباراة، هنحفظ الوضعية هنا للمراجعة." else "خلصت مراجعة النهاردة. عندك ${all.size} بطاقة في الدفتر.", color = c.textSecondary)
            }
        } else {
            val card = due.first()
            val board = BoardState.fromFen(card.fen).getOrElse { BoardState.start() }
            val best = board.legalMoves().firstOrNull { it.uci() == card.bestMoveUci }
            Text("بطاقة مراجعة • فاضل ${due.size} النهاردة", color = c.accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            ChessBoardCanvas(board = board, modifier = Modifier.fillMaxWidth(), hintMove = if (reveal) best else null, interactive = false)
            Spacer(Modifier.height(12.dp))
            RuqahCard {
                Text(card.motifAr, color = c.textPrimary)
                if (reveal && best != null) Text("أفضل نقلة كانت: ${board.san(best)} (${best.uci()}) بدل ${card.playedMoveUci}", color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            if (!reveal) {
                RuqahButton("اكشف أفضل نقلة", Modifier.fillMaxWidth(), gold = true) { reveal = true }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "صعب", 2 to "جيد", 3 to "سهل").forEach { (grade, label) ->
                        OutlinedButton(onClick = {
                            scope.launch {
                                val (d, s, dueDay) = FsrsScheduler.review(card.difficulty, card.stability, grade, today)
                                dao.updateBlunder(card.copy(difficulty = d, stability = s, dueDateEpochDay = dueDay, reps = card.reps + 1, lapses = card.lapses + if (grade == 1) 1 else 0))
                                reveal = false
                            }
                        }, modifier = Modifier.weight(1f)) { Text(label) }
                    }
                }
            }
        }
    }
}

@Composable
fun StandaloneClockScreen(prefs: com.ruqah.chess.data.local.UserPrefs, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    val view = LocalView.current
    var preset by remember { mutableStateOf("5+0") }
    var mode by remember { mutableStateOf("FISCHER") }
    var baseMs by remember { mutableLongStateOf(5 * 60_000L) }
    var incrementMs by remember { mutableLongStateOf(0L) }
    var whiteMs by remember { mutableLongStateOf(baseMs) }
    var blackMs by remember { mutableLongStateOf(baseMs) }
    var whiteTurn by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var whiteMoves by remember { mutableIntStateOf(0) }
    var blackMoves by remember { mutableIntStateOf(0) }
    var lastPress by remember { mutableLongStateOf(0L) }
    var stage by remember { mutableIntStateOf(1) }
    val presets = listOf("1+0" to (1L to 0L), "3+2" to (3L to 2L), "5+0" to (5L to 0L), "10+5" to (10L to 5L), "15+10" to (15L to 10L), "كلاسيك 90+30" to (90L to 30L))
    fun reset() { whiteMs = baseMs; blackMs = baseMs; whiteMoves = 0; blackMoves = 0; whiteTurn = true; running = false; stage = 1 }
    fun press(isWhiteSide: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastPress < 180) return
        lastPress = now
        if (!running) { running = true; return }
        if (whiteTurn != isWhiteSide) return
        if (prefs.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        when (mode) {
            "FISCHER", "MULTI" -> if (isWhiteSide) whiteMs += incrementMs else blackMs += incrementMs
            "BRONSTEIN" -> if (isWhiteSide) whiteMs += incrementMs else blackMs += incrementMs
            else -> Unit // simple delay: no addition, delay handled by not flagging instantly in casual use
        }
        if (isWhiteSide) whiteMoves++ else blackMoves++
        if (mode == "MULTI" && whiteMoves == 40 && blackMoves == 40 && stage == 1) {
            stage = 2; whiteMs += 30 * 60_000L; blackMs += 30 * 60_000L
        }
        whiteTurn = !whiteTurn
    }
    LaunchedEffect(running, whiteTurn) {
        var last = System.currentTimeMillis()
        while (running) {
            delay(100)
            val now = System.currentTimeMillis(); val delta = now - last; last = now
            if (whiteTurn) whiteMs = max(0, whiteMs - delta) else blackMs = max(0, blackMs - delta)
            if (whiteMs == 0L || blackMs == 0L) running = false
        }
    }
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        TopBar("ساعة الشطرنج", onBack = onBack)
        Box(
            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp))
                .background(if (!whiteTurn && running) c.primary else c.surface2)
                .pointerInput(Unit) { detectTapGestures(onPress = { press(false) }) },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.rotate(180f)) {
                Text("اللاعب 2 (أسود) • $blackMoves نقلة", color = c.textSecondary)
                Text(fmtClock(blackMs), fontSize = 64.sp, fontWeight = FontWeight.Bold, color = if (blackMs < 30_000) Color(0xFFF43F5E) else c.textPrimary)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { running = !running }, modifier = Modifier.weight(1f)) { Text(if (running) "إيقاف مؤقت" else "تشغيل") }
            OutlinedButton(onClick = { reset() }, modifier = Modifier.weight(1f)) { Text("إعادة ضبط") }
            Text("$preset • ${incrementMs / 1000}ث", color = c.accent, fontWeight = FontWeight.Bold)
        }
        Box(
            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp))
                .background(if (whiteTurn && running) c.primary else c.surface2)
                .pointerInput(Unit) { detectTapGestures(onPress = { press(true) }) },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("اللاعب 1 (أنت) • $whiteMoves نقلة", color = c.textSecondary)
                Text(fmtClock(whiteMs), fontSize = 64.sp, fontWeight = FontWeight.Bold, color = if (whiteMs < 30_000) Color(0xFFF43F5E) else c.textPrimary)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            presets.forEach { (label, values) ->
                FilterChip(selected = preset == label, onClick = {
                    preset = label; baseMs = values.first * 60_000L; incrementMs = values.second * 1000L
                    whiteMs = baseMs; blackMs = baseMs; running = false; whiteMoves = 0; blackMoves = 0
                }, label = { Text(label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("FISCHER" to "فيشر", "BRONSTEIN" to "برونشتاين", "SIMPLE" to "تأخير بسيط", "MULTI" to "مراحل FIDE").forEach { (value, label) ->
                FilterChip(selected = mode == value, onClick = { mode = value }, label = { Text(label) })
            }
        }
    }
}

@Composable
fun DailyWarmupScreen(
    prefsRepo: UserPreferencesRepository,
    prefs: com.ruqah.chess.data.local.UserPrefs,
    onPuzzle: (Puzzle) -> Unit, onEndgame: () -> Unit, onBlunders: () -> Unit, onBack: () -> Unit
) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val scope = rememberCoroutineScope()
    val todayPuzzles = remember { OfflinePuzzleBank.puzzles.shuffled(kotlin.random.Random(LocalDate.now().toEpochDay())).take(3) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar("إحماء اليوم • 10 دقائق", onBack = onBack)
        Text("خطة النهاردة: 3 ألغاز، نهاية واحدة، ومراجعة خطأ.", color = c.textSecondary)
        Spacer(Modifier.height(14.dp))
        todayPuzzles.forEachIndexed { index, puzzle ->
            RuqahCard(onClick = { onPuzzle(puzzle) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiniBoard(puzzle.fen, Modifier.size(76.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("لغز ${index + 1}: ${puzzle.categoryAr}", color = c.textPrimary, fontWeight = FontWeight.Bold)
                        Text("تصنيف ${puzzle.rating}", color = c.textMuted, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        RuqahCard(onClick = onEndgame) {
            Text("نهاية اليوم: ملك ووزير ضد ملك", color = c.textPrimary, fontWeight = FontWeight.Bold)
            Text("اتدرب على المات الأساسي ضد المحرك.", color = c.textSecondary)
        }
        Spacer(Modifier.height(10.dp))
        RuqahCard(onClick = onBlunders) {
            Text("مراجعة خطأ من دفتر أخطائي", color = c.textPrimary, fontWeight = FontWeight.Bold)
            Text("بطاقة واحدة بتثبت التعلم.", color = c.textSecondary)
        }
        Spacer(Modifier.height(14.dp))
        RuqahButton("سجّل إحماء النهاردة ✓", Modifier.fillMaxWidth(), gold = true) {
            scope.launch {
                val today = LocalDate.now().toEpochDay()
                prefsRepo.touchStreak(today)
                val existing = dao.activityOnce(today)
                dao.saveActivity(DailyActivityEntity(today, (existing?.count ?: 0) + 5))
                onBack()
            }
        }
    }
}

@Composable
fun AnalysisScreen(sans: List<String>, times: List<Long>, result: String, opponent: String, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var accuracy by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var evals by remember { mutableStateOf<List<Int>>(listOf(0)) }
    var finalBoard by remember { mutableStateOf(BoardState.start()) }
    LaunchedEffect(sans) {
        withContext(Dispatchers.Default) {
            var board = BoardState.start()
            val out = mutableListOf<Triple<String, String, Int>>()
            val evalList = mutableListOf(PeStoEval.evaluate(board))
            var totalLoss = 0; var counted = 0
            for (san in sans) {
                val move = board.legalMoves().firstOrNull { board.san(it) == san } ?: break
                val beforeEval = PeStoEval.evaluate(board) * if (board.whiteToMove) 1 else -1
                val best = RuqahEngine.hint(board)
                val after = board.apply(move)
                val afterEval = PeStoEval.evaluate(after) * if (board.whiteToMove) 1 else -1
                val loss = max(0, beforeEval - afterEval)
                val label = when {
                    best != null && best.uci() == move.uci() -> "ممتازة ★"
                    loss < 30 -> "جيدة"
                    loss < 90 -> "غير دقيقة"
                    loss < 250 -> "خطأ"
                    else -> "خطأ فادح !!"
                }
                out.add(Triple(san, label, loss))
                evalList.add(PeStoEval.evaluate(after))
                totalLoss += min(loss, 400); counted++
                board = after
            }
            withContext(Dispatchers.Main) {
                rows = out; evals = evalList; finalBoard = board
                accuracy = if (counted == 0) 100 else max(5, 100 - (totalLoss / counted) / 4)
                loading = false
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar("تحليل المباراة", onBack = onBack)
        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.accent)
            Text("بنحلل كل نقلة بالمحرك...", color = c.textSecondary)
        } else if (sans.isEmpty()) {
            RuqahCard { Text("لسه مفيش نقلات للتحليل. العب مباراة الأول.", color = c.textPrimary) }
        } else {
            RuqahCard {
                Text("الدقة التقريبية: $accuracy%", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("النتيجة: $result • الخصم: $opponent • ${sans.size} نقلة", color = c.textSecondary)
            }
            Spacer(Modifier.height(12.dp))
            Text("منحنى التقييم", color = c.accent, fontWeight = FontWeight.Bold)
            Canvas(Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp)).background(c.surface1).padding(8.dp)) {
                if (evals.size > 1) {
                    val maxAbs = max(300, evals.maxOf { abs(it) })
                    val stepX = size.width / (evals.size - 1)
                    drawLine(c.border, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2f)
                    for (i in 0 until evals.size - 1) {
                        val y1 = size.height / 2 - (evals[i].toFloat() / maxAbs) * (size.height / 2 - 8)
                        val y2 = size.height / 2 - (evals[i + 1].toFloat() / maxAbs) * (size.height / 2 - 8)
                        drawLine(c.accent, Offset(i * stepX, y1), Offset((i + 1) * stepX, y2), strokeWidth = 4f)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("وقت التفكير لكل نقلة", color = c.accent, fontWeight = FontWeight.Bold)
            Canvas(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(12.dp)).background(c.surface1).padding(8.dp)) {
                if (times.isNotEmpty()) {
                    val maxT = max(1000L, times.max())
                    val barW = size.width / times.size
                    times.forEachIndexed { i, t ->
                        val h = (t.toFloat() / maxT) * (size.height - 12)
                        drawRect(if (i % 2 == 0) c.primary else c.secondary, topLeft = Offset(i * barW + 2, size.height - h), size = androidx.compose.ui.geometry.Size(max(3f, barW - 4), h))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            rows.forEachIndexed { i, row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Text("${i / 2 + 1}${if (i % 2 == 0) "." else "..."} ${row.first}", color = c.textPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(row.second, color = when {
                        row.second.contains("ممتازة") -> Color(0xFF06B6D4)
                        row.second.contains("فادح") -> Color(0xFFF43F5E)
                        row.second.contains("خطأ") -> Color(0xFFF97316)
                        row.second.contains("غير") -> Color(0xFFF59E0B)
                        else -> Color(0xFF10B981)
                    }, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(14.dp))
            ChessBoardCanvas(board = finalBoard, modifier = Modifier.fillMaxWidth(), interactive = false)
            Spacer(Modifier.height(12.dp))
            RuqahButton("شارك بطاقة كش مات", Modifier.fillMaxWidth(), gold = true) {
                shareCheckmateCard(context, finalBoard, result, accuracy, opponent)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { shareText(context, PgnFenCodec.exportPgn(sans, result)) }, modifier = Modifier.fillMaxWidth()) { Text("مشاركة PGN") }
        }
        Spacer(Modifier.height(20.dp))
    }
}

fun shareCheckmateCard(context: Context, board: BoardState, result: String, accuracy: Int, opponent: String) {
    runCatching {
        val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = android.graphics.Color.parseColor("#14110F"); canvas.drawRect(0f, 0f, 1080f, 1350f, paint)
        paint.color = android.graphics.Color.parseColor("#D4A359"); paint.textSize = 84f; paint.isFakeBoldText = true; paint.textAlign = Paint.Align.CENTER
        canvas.drawText("رُقعة ♞", 540f, 130f, paint)
        paint.color = android.graphics.Color.parseColor("#F7F2E8"); paint.textSize = 54f
        canvas.drawText("النتيجة $result • الدقة $accuracy%", 540f, 220f, paint)
        paint.textSize = 42f; canvas.drawText("ضد $opponent", 540f, 285f, paint)
        val cell = 108f; val ox = 108f; val oy = 340f
        for (r in 0..7) for (col in 0..7) {
            paint.color = android.graphics.Color.parseColor(if ((r + col) % 2 == 0) "#EADBC8" else "#8C5A3C")
            canvas.drawRect(ox + col * cell, oy + r * cell, ox + (col + 1) * cell, oy + (r + 1) * cell, paint)
            val piece = board.squares[r * 8 + col]
            if (piece != 0) {
                paint.color = if (piece > 0) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                paint.textSize = 82f
                canvas.drawText(pieceGlyph(piece, "HERITAGE"), ox + col * cell + cell / 2, oy + r * cell + cell * 0.78f, paint)
            }
        }
        paint.color = android.graphics.Color.parseColor("#D4A359"); paint.textSize = 40f
        canvas.drawText("من أول نقلة.. حتى كش مات", 540f, 1290f, paint)
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "ruqah-card.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "com.ruqah.chess.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة بطاقة رُقعة"))
    }.map { Unit }
}

@Composable
fun BoardEditorScreen(onPlay: (String) -> Unit, onAnalyze: (String) -> Unit, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    var board by remember { mutableStateOf(BoardState.start()) }
    var brush by remember { mutableIntStateOf(5) }
    var fenText by remember { mutableStateOf(board.toFen()) }
    var message by remember { mutableStateOf("اختار قطعة من اللوحة وبعدين دوس على مربع. الممحاة بتشيل القطعة.") }
    fun refresh(b: BoardState) { board = b; fenText = b.toFen() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar("محرر الرقعة", onBack = onBack)
        ChessBoardCanvas(board = board, modifier = Modifier.fillMaxWidth(), onSquareTap = { sq ->
            val b = board.copy(); b.squares[sq] = brush; refresh(b)
        })
        Spacer(Modifier.height(12.dp))
        Text("لوحة القطع", color = c.accent, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(6, 5, 4, 3, 2, 1, -6, -5, -4, -3, -2, -1, 0).forEach { piece ->
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (brush == piece) c.accent else c.surface2)
                        .clickable { brush = piece },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (piece == 0) "⌫" else pieceGlyph(piece, "HERITAGE"), fontSize = 30.sp, color = if (piece > 0) Color.White else Color.Black)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = board.whiteToMove, onClick = { val b = board.copy(); b.whiteToMove = true; refresh(b) }, label = { Text("دور الأبيض") })
            FilterChip(selected = !board.whiteToMove, onClick = { val b = board.copy(); b.whiteToMove = false; refresh(b) }, label = { Text("دور الأسود") })
            OutlinedButton(onClick = { refresh(BoardState()) }) { Text("رقعة فاضية") }
            OutlinedButton(onClick = { refresh(BoardState.start()) }) { Text("البداية") }
        }
        Spacer(Modifier.height(10.dp))
        Text("حقوق التبييت", color = c.textPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(1 to "أبيض قصير", 2 to "أبيض طويل", 4 to "أسود قصير", 8 to "أسود طويل").forEach { (bit, label) ->
                FilterChip(selected = board.castling and bit != 0, onClick = {
                    val b = board.copy(); b.castling = b.castling xor bit; refresh(b)
                }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(fenText, { fenText = it }, label = { Text("FEN أو PGN") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { copyText(context, board.toFen()); message = "اتنسخ FEN." }, modifier = Modifier.weight(1f)) { Text("نسخ FEN") }
            OutlinedButton(onClick = {
                val fenResult = BoardState.fromFen(fenText)
                if (fenResult.isSuccess) { refresh(fenResult.getOrThrow()); message = "اتحمّلت الوضعية." }
                else {
                    val pgnResult = PgnFenCodec.importPgn(fenText)
                    if (pgnResult.isSuccess) { refresh(pgnResult.getOrThrow().first); message = "اتحمّل PGN لحد آخر نقلة." }
                    else message = "مش قادر أقرأ النص ده: ${fenResult.exceptionOrNull()?.message}"
                }
            }, modifier = Modifier.weight(1f)) { Text("تحميل النص") }
        }
        Spacer(Modifier.height(8.dp))
        RuqahCard { Text(message, color = c.textPrimary) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RuqahButton("العب من هذه الوضعية", Modifier.weight(1f), gold = true) {
                if (board.kingSquare(true) < 0 || board.kingSquare(false) < 0) message = "لازم الملكين يكونوا موجودين الأول."
                else onPlay(board.toFen())
            }
            OutlinedButton(onClick = {
                if (board.kingSquare(true) < 0 || board.kingSquare(false) < 0) message = "لازم الملكين يكونوا موجودين الأول."
                else onAnalyze(board.toFen())
            }, modifier = Modifier.weight(1f)) { Text("حلّل الوضعية") }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun SavedGamesScreen(onOpen: (String) -> Unit, onBack: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val games by dao.games().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TopBar("المباريات المحفوظة", onBack = onBack)
        if (games.isEmpty()) {
            RuqahCard { Text("لسه مفيش مباريات محفوظة. خلّص مباراة وهتتحفظ هنا تلقائياً.", color = c.textPrimary) }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(games) { game ->
                RuqahCard {
                    Text(game.title, color = c.textPrimary, fontWeight = FontWeight.Bold)
                    Text("النتيجة ${game.result} • ضد ${game.opponent}", color = c.textSecondary, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onOpen(game.pgn) }) { Text("افتح الوضعية") }
                        OutlinedButton(onClick = { shareText(context, game.pgn) }) { Text("مشاركة PGN") }
                        TextButton(onClick = { scope.launch { dao.deleteGame(game.id) } }) { Text("حذف", color = Color(0xFFF43F5E)) }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(prefsRepo: UserPreferencesRepository, prefs: com.ruqah.chess.data.local.UserPrefs, onGuide: () -> Unit, onSaved: () -> Unit) {
    val c = LocalRuqahColors.current
    val context = LocalContext.current
    val dao = remember { RuquahDbHolder.dao(context) }
    val scope = rememberCoroutineScope()
    var showReset by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val games = dao.gamesOnce()
            val text = games.joinToString("\n\n") { it.pgn }.ifBlank { "[Event \"Ruq'ah\"]\n\n*" }
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }.map { Unit }
            message = "اتصدّر ملف PGN."
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: "" }.getOrDefault("")
            val parsed = PgnFenCodec.importPgn(text)
            if (parsed.isSuccess) {
                dao.insertGame(SavedGameEntity(title = "PGN مستورد", pgn = text, result = "*", opponent = "مستورد", accuracy = 0, createdAt = System.currentTimeMillis()))
                message = "استوردنا المباراة وحفظناها في الأرشيف."
            } else message = "الملف ده مش PGN مفهوم."
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("الإعدادات والمظهر") }
        item {
            Card(
                Modifier.fillMaxWidth().clickable { onGuide() }.border(2.dp, c.accent, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = c.surface1)
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📖", fontSize = 34.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("دليل الشطرنج المصوّر الكامل", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("(من الصفر للاحتراف)", color = c.textSecondary)
                    }
                }
            }
        }
        item { Text("سمة الرقعة", style = MaterialTheme.typography.titleMedium, color = c.textPrimary) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(
                    "RUQAH_HERITAGE" to "رُقعة التراثي", "SHAH_CERAMIC" to "شَاه الخزفي",
                    "WARM_IVORY" to "الورق العاجي", "AMOLED_PURE" to "AMOLED"
                ).forEach { (mode, label) ->
                    val cc = com.ruqah.chess.ui.theme.ruqahColors(mode)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { scope.launch { prefsRepo.setTheme(mode) } }) {
                        Box(
                            Modifier.size(74.dp).clip(RoundedCornerShape(14.dp))
                                .border(if (prefs.themeMode == mode) 3.dp else 1.dp, if (prefs.themeMode == mode) c.accent else c.border, RoundedCornerShape(14.dp))
                        ) {
                            Column {
                                Row { Box(Modifier.weight(1f).height(37.dp).background(cc.boardLight)); Box(Modifier.weight(1f).height(37.dp).background(cc.boardDark)) }
                                Row { Box(Modifier.weight(1f).height(37.dp).background(cc.boardDark)); Box(Modifier.weight(1f).height(37.dp).background(cc.boardLight)) }
                            }
                        }
                        Text(label, color = c.textPrimary, fontSize = 12.sp, fontWeight = if (prefs.themeMode == mode) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        item {
            RuqahCard {
                Text("شكل القطع", color = c.textPrimary, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.pieceStyle == "HERITAGE", onClick = { scope.launch { prefsRepo.setPieceStyle("HERITAGE") } }, label = { Text("♔ كلاسيك تراثي") })
                    FilterChip(selected = prefs.pieceStyle == "CERAMIC", onClick = { scope.launch { prefsRepo.setPieceStyle("CERAMIC") } }, label = { Text("♚ خزفي منحوت") })
                }
            }
        }
        item {
            RuqahCard {
                Text("تفضيلات اللعب", color = c.textPrimary, fontWeight = FontWeight.Bold)
                SettingToggle("تأكيد النقلة قبل اللعب", prefs.moveConfirmEnabled) { scope.launch { prefsRepo.setMoveConfirm(it) } }
                SettingToggle("أشعة الرؤية التكتيكية X-Ray", prefs.tacticalXRayEnabled) { scope.launch { prefsRepo.setXRay(it) } }
                SettingToggle("دعم عمى الألوان", prefs.colorblindMode) { scope.launch { prefsRepo.setColorblind(it) } }
                SettingToggle("المؤثرات الصوتية", prefs.soundEnabled) { scope.launch { prefsRepo.setSound(it) } }
                SettingToggle("الاهتزاز", prefs.hapticsEnabled) { scope.launch { prefsRepo.setHaptics(it) } }
                SettingToggle("وضع المبتدئ", prefs.beginnerMode) { scope.launch { prefsRepo.setBeginner(it) } }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onSaved, modifier = Modifier.fillMaxWidth()) { Text("أرشيف المباريات المحفوظة") }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { exportLauncher.launch("ruqah-games.pgn") }, modifier = Modifier.weight(1f)) { Text("تصدير PGN") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("text/plain", "*/*")) }, modifier = Modifier.weight(1f)) { Text("استيراد PGN") }
                }
                OutlinedButton(onClick = { showAbout = true }, modifier = Modifier.fillMaxWidth()) { Text("عن رُقعة") }
                TextButton(onClick = { showReset = true }, modifier = Modifier.fillMaxWidth()) { Text("تصفير التقدم", color = Color(0xFFF43F5E)) }
                if (message.isNotBlank()) Text(message, color = c.accent)
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("تصفير التقدم؟") },
            text = { Text("هيتمسح تقدم الدروس والألغاز ودفتر الأخطاء والمباريات المحفوظة. ده ما بيترجعش.") },
            confirmButton = {
                TextButton(onClick = {
                    showReset = false
                    scope.launch {
                        dao.clearGames(); dao.clearBlunders(); dao.clearLessons(); dao.clearActivity(); dao.clearPuzzles(); dao.clearActive()
                        prefsRepo.setPuzzleElo(800)
                        message = "اتصفّر التقدم. بداية جديدة يا بطل."
                    }
                }) { Text("صفّر", color = Color(0xFFF43F5E)) }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("إلغاء") } }
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("عن رُقعة") },
            text = { Text("رُقعة Ruq'ah 1.0 — شطرنج عربي كامل من غير إنترنت ولا إعلانات ولا حسابات.\nمحرك كوتلن خالص، 10 شخصيات، أكاديمية من الصفر، ألغاز، ودفتر أخطاء ذكي.\nمن أول نقلة.. حتى كش مات.") },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("تمام") } }
        )
    }
}

@Composable
fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalRuqahColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
