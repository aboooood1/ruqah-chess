# Ruq'ah (رُقعة) — Complete Product & Engineering Specification

**Package:** `com.ruqah.chess`  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3 + Room + DataStore)  
**Mode:** 100% Offline-First, Ad-Free, Paywall-Free, 100% Arabic RTL (with `dir="auto"` SAN/PGN support)  
**Target APK Footprint:** `< 12 MB` (Pure Kotlin Bitboard Engine, zero NDK/JNI dependencies)

---

## 1. Product Vision & Core Differentiators

**رُقعة (Ruq'ah)** (*"من أول نقلة.. حتى كش مات"*) is a flagship Arabic-first offline chess companion built to take an absolute beginner who has never played chess all the way to club/master strength—without subscriptions, ads, or machine-translated terminology.

### Authentic Arabic Chess Terminology (Mandatory Dictionary)
Never use machine-translated words ("الأسقف", "الملكة", "خنق الملك"). Use authentic Arabic terms everywhere:
- King = **الملك** | Queen = **الوزير** | Rook = **الرخ (الطابية)** | Bishop = **الفيل** | Knight = **الحصان** | Pawn = **البيدق (العسكري)**
- Check = **كش** | Checkmate = **كش مات** | Stalemate = **التعادل بالحصار (ستيلميت)**
- Castling = **التبييت (القصير / الطويل)** | En Passant = **الأخذ بالتجاوز** | Promotion = **ترقية البيدق**
- Fork = **شوكة** | Pin = **ربط** | Skewer = **سيخ** | Discovered Attack = **هجوم مكشوف** | Back-Rank Mate = **كش الصف الخلفي** | Blunder = **خطأ فادح**

---

## 2. Navigation Route Graph

```mermaid
flowchart TD
    Splash["Splash Screen (Theme Init)"] --> CheckOnb{"onboardingCompleted (DataStore Boolean?)"}
    CheckOnb -- "false" --> Onboarding["Onboarding (3 Steps + Beginner Path + Theme Pick)"]
    CheckOnb -- "true" --> MainShell["Main 5-Tab Bottom Navigation"]
    Onboarding --> MainShell

    MainShell --> TabHome["Tab 1: الرئيسية (Home)"]
    MainShell --> TabPlay["Tab 2: اللعب (Play Hub)"]
    MainShell --> TabAcademy["Tab 3: الأكاديمية (Zero-to-Pro Academy)"]
    MainShell --> TabPuzzles["Tab 4: الألغاز (Puzzles & Blunder SRS)"]
    MainShell --> TabSettings["Tab 5: الإعدادات (Settings & Saved Guide)"]

    TabHome --> Warmup["Daily 10-Min Warm-up Session"]
    TabHome --> ActiveMatch["Active Match Screen (AI / 2P / Chess960)"]
    TabPlay --> AISetup["10 Human-Like AI Personalities Setup"]
    TabPlay --> TwoPSetup["Pass & Play + Face-to-Face OTB Setup"]
    TabPlay --> OTBClock["Standalone Tournament Chess Clock"]
    TabPlay --> BoardEditor["Board Editor + PGN/FEN Import-Export"]
    AISetup --> ActiveMatch
    TwoPSetup --> ActiveMatch
    ActiveMatch --> PostAnalysis["Post-Game Analysis + Eval Graph + Time Chart + Share Card"]

    TabAcademy --> PieceGuide["Visual Pieces Encyclopedia (Interactive Mini-Boards)"]
    TabAcademy --> RulesGuide["Rules & Special Moves (Castling, En Passant, Promotion)"]
    TabAcademy --> TacticsGuide["Tricks & Tactics (Fork, Pin, Skewer, Scholar's Mate)"]
    TabAcademy --> StrategyGuide["Openings Explorer + Endgame Drills + Glossary + Coords/Blindfold"]

    TabPuzzles --> RatedPuzzles["Offline Categorized Puzzles (Micro-Board + 8x8)"]
    TabPuzzles --> BlunderDeck["Blunder-to-SRS Deck (FSRS Spaced Repetition)"]

    TabSettings --> PieceGuide
    TabSettings --> SavedGames["Saved Games Archive & PGN Backup"]
```

---

## 3. Feature-to-Screen Traceability Matrix (Zero Dropped Features)

| # | Approved Feature | Visible UI Entry Point | Target Screen(s) | Data / Domain Layer | Build Prompt |
|---|---|---|---|---|---|
| 1 | Full FIDE Rules (Castling, En Passant, Promotion, 50-move, 3-fold, Insufficient Material, Stalemate) | All Play / Puzzle / Analysis boards | `ActiveMatchScreen`, `PuzzleScreen`, `AcademyLessonScreen` | `domain/engine/BoardState.kt`, `MoveGenerator.kt` | Prompt 2 |
| 2 | Pure Kotlin Bitboard AI (10 Human-Like Personalities, 400–2200+ Elo) | Tab 2 (اللعب) + Home Quick Action | `AiSetupSheet`, `ActiveMatchScreen` | `domain/engine/RuqahEngine.kt`, `PeStoEval.kt`, `AiPersonalities.kt` | Prompt 2 & 3 |
| 3 | Pass & Play + Face-to-Face 180° Piece Rotation + Auto-Flip | Tab 2 (اللعب) + Home Quick Action | `TwoPlayerSetupSheet`, `ActiveMatchScreen` | `ActiveMatchUiState.otbMode` | Prompt 3 |
| 4 | Standalone & In-Game Tournament Clock (Fischer/Bronstein/Delay/Multi-stage, `ACTION_DOWN` + Debounce, `tnum`) | Tab 2 (ساعة الشطرنج) + Home Quick Action | `StandaloneClockScreen`, `ActiveMatchScreen` | `domain/clock/ChessClockEngine.kt` | Prompt 3 |
| 5 | Zero-to-Pro Visual Chess Academy & Saved Guide (Pieces with visual movement grids, Rules, Special Moves, Tricks, Strategy, Glossary) | Onboarding Beginner CTA + Tab 3 (الأكاديمية) + Top Card in Tab 5 (الإعدادات) | `AcademyHubScreen`, `PieceEncyclopediaScreen`, `InteractiveLessonScreen`, `GlossaryScreen` | `data/academy/AcademyCurriculum.kt`, `LessonProgressEntity` (Room) | Prompt 3 |
| 6 | Offline Opening Explorer (Arabic/English names + arrows) & Endgame Drills (Basic Mates, Lucena/Philidor, K+P) | Tab 3 (الأكاديمية → الافتتاحيات / النهايات) | `OpeningExplorerScreen`, `EndgameDrillsScreen` | `data/academy/OpeningBookData.kt`, `EndgameDrillsData.kt` | Prompt 4 |
| 7 | Offline Categorized Puzzles (Mate-in-1/2/3, Tactics, Micro-Board Beginner Focus) + 3-Stage Progressive Hints | Tab 4 (الألغاز) | `PuzzlesHubScreen`, `PuzzleSolveScreen` | `data/puzzles/OfflinePuzzleBank.kt`, `PuzzleAttemptEntity` | Prompt 4 |
| 8 | **Innovation 1:** Offline Blunder-to-SRS Deck (FSRS Spaced Repetition) | Tab 4 (دفتر أخطائي الذكي) + Post-Game Analysis | `BlunderDeckScreen`, `PuzzleSolveScreen` | `BlunderCardEntity` (Room) + `FsrsScheduler.kt` | Prompt 4 |
| 9 | **Innovation 2:** Arabic Tactical Motif Coach ("ليه النقلة دي؟") + Post-Game Analysis + Eval Bar + Accuracy % | Active Match Coach Card + Post-Game Button | `ActiveMatchScreen`, `PostGameAnalysisScreen` | `domain/coach/TacticalMotifAnalyzer.kt`, `GameAnalyzer.kt` | Prompt 3 & 4 |
| 10 | **Innovation 3:** OTB Move-Time Analytics Chart | Post-Game Analysis Tab | `PostGameAnalysisScreen` | `MoveRecord.thinkTimeMs` in `SavedGameEntity` | Prompt 4 |
| 11 | **Innovation 4:** 10-Min Daily Chess Warm-up + Activity Heatmap + Mercy Streak Freeze | Tab 1 (الرئيسية Hero Card & Heatmap) | `HomeScreen`, `DailyWarmupScreen` | `DailyActivityEntity` (Room), `DataStore` streak freeze | Prompt 2 & 4 |
| 12 | **Innovation 5:** Tactical X-Ray & "Show AI Thinking" Overlay | Bottom Utility Bar in Match/Academy + Settings Toggle | `ActiveMatchScreen`, `SettingsScreen` | `BoardOverlayState.xRayEnabled` | Prompt 3 |
| 13 | **Innovation 6:** Anti-Misclick Move Confirm + Colorblind Geometric Overlays + Process-Death Auto-Save | Tab 5 (الإعدادات) + Match Board | `SettingsScreen`, `ActiveMatchScreen` | `UserPreferencesRepository` (DataStore) + `ActiveGameAutosave` (Room) | Prompt 1 & 4 |
| 14 | Board Editor, Chess960, PGN/FEN Import-Export, Coordinates/Blindfold Trainer, 1-Tap Checkmate Share Card | Tab 2 (أدوات متقدمة) + Tab 3 + Post-Game | `BoardEditorScreen`, `CoordinatesTrainerScreen`, `ShareCardSheet` | `domain/pgn/PgnFenCodec.kt`, `ShareCardBitmapRenderer.kt` | Prompt 4 & 5 |
| 15 | Dual Signature Themes (رُقعة التراثي + شَاه الخزفي الملكي + الورق العاجي + AMOLED) | Onboarding Step 3 + Home Header Toggle + Tab 5 | `RuqahTheme.kt`, `SettingsScreen` | `AppThemeMode` in DataStore | Prompt 1 |

---

## 4. 14-Point UI/UX Standards Summary

1. **Splash:** Instant theme-matched background (`#14110F`) with centered Ruq'ah emerald-and-brass emblem; transitions immediately once DataStore emits `onboardingCompleted != null`.
2. **Onboarding (Strictly One-Time):** `onboardingCompleted: StateFlow<Boolean?> = null` initially; 3 slides (Value -> Skill Level Selector with direct *"ابدأ كورس المبتدئ من الصفر"* path -> Dual Theme Picker «رُقعة» vs «شَاه»); suspend-persists `true` before navigating with `popUpTo(inclusive = true)`.
3. **Home Screen:** Scannable vertical hierarchy: Greeting + Theme Quick Switch -> Emerald/Gold Daily 10-Min Warm-up Hero Card -> Resume Last Saved Match Card (hidden when none, replaced with Beginner First-Step CTA) -> 2x2 Quick Action Grid -> Monthly Emerald Activity Heatmap & Streak Freeze badge.
4. **Internal Screens:** Every screen uses `AppTopBar` (clean back arrow mirrored for RTL, clear title, optional action icon) and never orphans the user.
5. **Bottom Navigation:** 5 concise Arabic tabs (`الرئيسية`, `اللعب`, `الأكاديمية`, `الألغاز`, `الإعدادات`) with active golden-brass pill indicator (Ruq'ah) or indigo/gold pill (Shah).
6. **Modals & Bottom Sheets:** ModalBottomSheet for Pawn Promotion picker (Queen/Rook/Bishop/Knight with points), AI Personality Picker, Clock Preset Builder, and Post-Game Share Card preview; AlertDialog for Resign/Reset confirmations.
7. **Complete Settings:** Top featured card for **دليل الشطرنج المصوّر الكامل (من الصفر للاحتراف)**, followed by Appearance (4 visual board/theme swatches + piece style), Gameplay & Accessibility (Move Confirm, Tactical X-Ray, Colorblind Geometric Markers, Sound & Haptics), Data & Backup (Saved Games, PGN Export/Import, Reset Progress), and About.
8. **Interactive Controls:** Tactile press scale (`0.97f`), crisp enabled/disabled states, tabular numerals (`fontFeatureSettings = "tnum"`) on every clock and Elo counter.
9. **Gestures & Haptics:** Both tap-to-move and smooth drag-to-move with lifted piece preview above finger (so the finger never hides the square!); distinct haptic pulses for normal move, capture, check, and checkmate; `pointerInput` `awaitFirstDown` (`ACTION_DOWN`) with 180ms debounce on the OTB clock.
10. **Animations:** 180ms smooth piece slide, spring-damped bottom sheets (`dampingRatio = 0.78f`), gentle king-square crimson pulse on check, celebratory brass/emerald confetti burst on checkmate or puzzle streak.
11. **Loading States:** Determinate progress bar during Post-Game Analysis, subtle pulsing indicator on AI avatar while engine computes (off main thread via `Dispatchers.Default`).
12. **Empty & Error States:** Custom vector empty states (e.g., *"لا توجد أخطاء مسجلة بعد — العب أول مباراة!"* in Blunder Deck) and graceful PGN/FEN parse error snackbars with recovery action.
13. **Dark/Light Parity:** All 4 themes map semantically via `LocalRuqahColors` — zero hardcoded `Color.White` or `Color.Black` inside composables.
14. **Edge Cases:** Full RTL mirroring (note: the 8x8 chessboard coordinate grid always renders a-h left-to-right from White's perspective per FIDE standard using `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr)` strictly on the board canvas while keeping all Arabic UI chrome RTL!), process-death auto-save on every move, and font scaling up to 200%.

---

## 5. Software Architecture & QA Audit (Phase 6)

- **Clean 3-Layer Packages (`com.ruqah.chess`):**
  - `ui/` — `theme/`, `components/`, `navigation/`, `screens/{home,play,match,clock,academy,puzzles,analysis,editor,settings}/`
  - `domain/` — `engine/` (pure Kotlin bitboard engine), `coach/` (tactical motif detector), `clock/`, `pgn/`, `srs/` (FSRS scheduler), `model/`
  - `data/` — `local/db/` (Room: `SavedGameEntity`, `ActiveGameEntity`, `BlunderCardEntity`, `LessonProgressEntity`, `DailyActivityEntity`), `local/prefs/` (DataStore), `academy/` (static offline curriculum & openings), `puzzles/` (curated offline puzzle bank)
- **Performance Guardrails:** All engine search & post-game analysis run strictly on `Dispatchers.Default` with coroutine cancellation on back/undo; board uses Canvas/Compose drawing with remembered piece vectors for 60/120fps.
- **8-Rule Zero-Error Android CI Protocol:** Enforced in `AI_CODING_PROMPTS.md` (clean `build-apk.yml` without `setup-android@v3`, global Compose `-opt-in=` compiler args, mirrored `strings.xml` + `values-ar/strings.xml`, explicit `R` imports, `.map { Unit }` on `Result<Unit>`, null-initialized DataStore onboarding, and mandatory Pre-ZIP Python static audit).
