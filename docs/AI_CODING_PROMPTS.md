# Ruq'ah (رُقعة) — AI Coding Agent Modular Build Prompts

> **How to use:** Feed these 5 prompts sequentially to your AI Coding Agent (Google Coding Agent, Google AI Studio, Cursor, or Claude Code). Attach the approved App Icon image (`ruqah_icon.jpg`) with Prompt 1 so the agent generates real `mipmap-*` PNGs. Every prompt enforces **Zero Dead Buttons**, **Zero Dropped Features**, **100% Arabic RTL**, and the **8-Rule Zero-Error Android GitHub Actions Build Protocol**.

---

## PROMPT 1 — Project Skeleton, 4-Theme Design System, App Icon, CI Workflow & Navigation Shell

```text
You are an expert Senior Android Engineer building **رُقعة (Ruq'ah)** (`com.ruqah.chess`), a 100% offline-first, ad-free, 100% Arabic RTL Native Android chess app (Kotlin + Jetpack Compose + Material 3 + Room + DataStore).

### NON-NEGOTIABLE BUILD & QUALITY CONTRACTS
1. **ZERO DEAD BUTTONS:** Never write `// TODO`, empty `onClick = {}`, or fake placeholder toasts. Every button must execute real logic or navigate to a real screen.
2. **8-RULE ZERO-ERROR ANDROID CI PROTOCOL:**
   - **Rule 1 (Clean GitHub Actions CI):** Create `.github/workflows/build-apk.yml` using ONLY `actions/checkout@v4`, `actions/setup-java@v4` (Temurin 17), `gradle/actions/setup-gradle@v4` (`gradle-version: '8.9'`), `run: gradle assembleDebug --no-daemon`, and `actions/upload-artifact@v4` uploading `app/build/outputs/apk/debug/*.apk`. NEVER use `android-actions/setup-android@v3`.
   - **Rule 2 (Global Compose Opt-Ins in `app/build.gradle.kts`):** Include:
     ```kotlin
     tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
         compilerOptions {
             freeCompilerArgs.addAll(
                 "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
                 "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
                 "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
                 "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
                 "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi"
             )
         }
     }
     ```
   - **Rule 3 (String Safety):** Zero literal newlines inside regular `"..."` Kotlin strings (use `\n`); use raw `"""..."""` for regexes.
   - **Rule 4 (Zero Duplicate Named Params):** Never pass the same named parameter twice in any Composable or NavGraph call.
   - **Rule 5 (Cross-File Signatures):** Verify exact parameter counts and types across all files.
   - **Rule 6 (100% Resource Sync):** Mirror EVERY `R.string.*` key into BOTH `app/src/main/res/values/strings.xml` AND `app/src/main/res/values-ar/strings.xml`. Always include explicit `import com.ruqah.chess.R` in every `.kt` file referencing `R`.
   - **Rule 7 (`Result<Unit>`):** Every `runCatching` returning `Result<Unit>` MUST end with `.map { Unit }`.
   - **Rule 8 (One-Time Onboarding):** Initialize `onboardingCompleted: StateFlow<Boolean?> = null` in DataStore ViewModel; render only the theme background while `null`, and suspend-persist `true` before navigating to Home with `popUpTo(..., inclusive = true)`.

### TASK FOR PROMPT 1
1. Initialize the Gradle Kotlin DSL project (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`, Kotlin 2.0+, Compose BOM, Material3, Navigation Compose, Room + KSP, DataStore Preferences, Coroutines).
2. Generate real Android adaptive launcher icon PNGs (`mipmap-mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi` + `ic_launcher_foreground.png` + `#146C54` background) from the attached approved emerald-and-brass Ruq'ah app icon (never use a placeholder XML vector icon).
3. Implement the **4-Theme Design System** (`ui/theme/RuqahTheme.kt`) via `LocalRuqahColors`:
   - `RUQAH_HERITAGE` (Default): bg `#14110F`, surface1 `#1E1916`, surface2 `#2A231E`, primary `#146C54`, accent `#D4A359`, text `#F7F2E8`, board `#EADBC8` / `#8C5A3C`.
   - `SHAH_CERAMIC`: bg `#0D1021`, surface1 `#171B33`, surface2 `#23284A`, primary `#4F46E5`, secondary `#E06D53`, accent `#E5B96B`, text `#F9F7F2`, board `#F2EDE4` / `#52608C`.
   - `WARM_IVORY` (Light): bg `#F7F2E8`, surface1 `#FFFFFF`, surface2 `#EFE7D8`, primary `#146C54`, accent `#B8863B`, text `#1E1916`, board `#F5E9D6` / `#9A6B4C`.
   - `AMOLED_PURE`: bg `#000000`, surface1 `#0E1117`, surface2 `#181D26`, primary `#10B981`, secondary `#F59E0B`, accent `#3B82F6`, text `#F8FAFC`, board `#CBD5E1` / `#334155`.
   - Semantic colors: Best `#10B981`, Inaccuracy `#F59E0B`, Blunder/Check `#F43F5E`, Book `#3B82F6`.
4. Create `UserPreferencesRepository` (DataStore) storing `onboardingCompleted`, `themeMode`, `moveConfirmEnabled`, `tacticalXRayEnabled`, `colorblindMode`, `soundEnabled`, `hapticsEnabled`, `pieceStyle`, `streakDays`, `streakFreezeAvailable`, `beginnerMode`.
5. Build the Room Database (`RuqahDatabase`) with entities & DAOs for: `SavedGameEntity`, `ActiveGameAutosaveEntity`, `BlunderCardEntity` (FSRS fields: difficulty, stability, dueDateEpochDay, reps, lapses), `LessonProgressEntity`, and `DailyActivityEntity`.
6. Create the 5-Tab Bottom Navigation Shell (`الرئيسية`, `اللعب`, `الأكاديمية`, `الألغاز`, `الإعدادات`) with RTL layout direction enforced globally (`LayoutDirection.Rtl`), authentic Arabic chess strings, and reusable Design System components (`RuqahCard`, `RuqahButton`, `RuqahTopBar`, `RuqahEmptyState`).
```

---

## PROMPT 2 — Pure Kotlin Chess Engine, Board Canvas, Onboarding & Home Screen

```text
Continue building **رُقعة (Ruq'ah)** (`com.ruqah.chess`). Do not remove or break any existing files from Prompt 1.

### TASK FOR PROMPT 2
1. **Full FIDE Pure Kotlin Chess Engine (`domain/engine/`):**
   - `BoardState.kt` & `MoveGenerator.kt`: Complete legal move generation supporting castling (kingside/queenside with check-path validation), en passant, pawn promotion (Q/R/B/N), pin/check detection, checkmate, stalemate, 50-move rule, threefold repetition, insufficient material, and **Chess960 (Fischer Random)** start-position generator.
   - `PgnFenCodec.kt`: Full FEN parser/serializer and SAN/PGN move exporter & importer with graceful `Result` error handling.
   - `PeStoEval.kt` & `RuqahEngine.kt`: Pure Kotlin Negamax Alpha-Beta search with PeSTO Tapered Evaluation (middlegame + endgame piece-square tables), Quiescence Search (captures/checks), MVV-LVA move ordering, Zobrist Hashing Transposition Table, and an embedded offline opening book (`OpeningBookData.kt` with 30+ major openings in Arabic & English, e.g., الافتتاح الإيطالي، الدفاع الصقلي، الدفاع الفرنسي، جامبيت الوزير، روي لوبيز).
   - `AiPersonalities.kt`: **10 Human-Like Offline AI Personalities** (400 to 2200+ Elo) with Arabic names, distinct style tags (هجومي / دفاعي / كلاسيكي / تكتيكي), realistic human-like candidate move selection (weighted softmax/inaccuracy noise at lower levels so beginners get organic mistakes instead of random queen blunders), and natural thinking cadence on `Dispatchers.Default`.
2. **High-Craft Interactive Compose Chessboard (`ui/components/ChessBoardCanvas.kt`):**
   - Wrap ONLY the 8x8 board grid in `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr)` so ranks 1-8 and files a-h obey FIDE geometry while all surrounding Arabic UI stays RTL.
   - Draw crisp custom vector chess pieces (2 styles: Classic Heritage & Sculpted Ceramic) with high contrast on all 4 themes.
   - Support BOTH tap-to-move and smooth drag-to-move (with elevated piece preview above the touch point), legal move dots/capture rings, optional **Colorblind Geometric Overlays**, last-move highlight, crimson check pulse, optional **180° opposing-piece rotation** (for face-to-face Pass & Play), optional **Tactical X-Ray** overlay (highlights undefended/attacked pieces and engine top arrow), and optional **Move Confirmation** bar before committing.
3. **One-Time Onboarding Flow (`ui/screens/onboarding/`):**
   - Strictly obeys Rule 8 (`Boolean? = null` initial state).
   - 3 concise RTL slides: (1) Brand welcome (*"من أول نقلة.. حتى كش مات"*), (2) *"هل تعرف تلعب شطرنج؟"* (Beginner vs Intermediate vs Pro — selecting Beginner sets `beginnerMode = true`, turns on Tactical X-Ray by default, and offers a direct button to open the Zero-to-Pro Visual Academy immediately), (3) Dual Theme visual picker (**رُقعة التراثي** vs **شَاه الخزفي الملكي**).
4. **Home Screen (`ui/screens/home/HomeScreen.kt`):**
   - Top bar with Ruq'ah emblem, Arabic greeting, and 1-tap theme cycle button.
   - Hero Card: **«إحماء اليوم • 10 دقائق»** (3 puzzles + 1 endgame + 1 blunder review) launching `DailyWarmupScreen`.
   - **Resume Last Match** card with live mini-board preview (loaded from `ActiveGameAutosaveEntity`), or a friendly **"ابدأ تعلم الشطرنج من الصفر"** card for new beginners.
   - 2x2 Quick Action Grid (`ضد الذكاء الاصطناعي`, `لاعبين على نفس الجهاز`, `ساعة الشطرنج`, `أكاديمية المبتدئين`).
   - **Monthly Activity Heatmap** + Streak counter with forgiving **Streak Freeze** badge.
```

---

## PROMPT 3 — Active Match, Arabic Tactical Coach, Pass & Play, Tournament OTB Clock & Zero-to-Pro Visual Academy

```text
Continue building **رُقعة (Ruq'ah)** (`com.ruqah.chess`). Keep all previous files intact.

### TASK FOR PROMPT 3
1. **Play Hub & Active Match (`ui/screens/play/`, `ui/screens/match/`):**
   - Setup sheets for: **Play vs AI** (10 Arabic personalities, color, time control, "العب وأنا بشرحلك" Guided Coach toggle), **2-Player Pass & Play** (Auto-Flip vs Face-to-Face 180° rotated pieces + integrated clock), **Chess960**, and **Board Editor**.
   - **ActiveMatchScreen:** Slim vertical animated **Evaluation Bar**, top/bottom player bars with captured pieces + material delta + tabular clocks (`fontFeatureSettings = "tnum"`), interactive `ChessBoardCanvas`, **Auto-Save to Room on every move** (survives process death & battery saver), Pawn Promotion modal sheet, and a 4-button bottom utility bar (`تراجع`, `تلميح`, `أشعة التهديد X-Ray`, `قلب الرقعة`) + overflow menu (Resign, Draw, Export PGN, Switch Theme).
   - **Arabic Tactical Motif Coach (`domain/coach/TacticalMotifAnalyzer.kt`):** Runs offline after each move to detect exact motifs (**شوكة / ربط / قطعة غير محمية / كش الصف الخلفي / تضييع كش مات / تطور ممتاز / تبييت آمن**) and renders a warm, inviting **«المعلّم التكتيكي»** card directly beneath the board explaining *why* a move is strong or risky in clear Arabic, plus 3-stage progressive hints (Motif -> Source Square -> Target Arrow).
2. **Standalone Tournament OTB Chess Clock (`ui/screens/clock/StandaloneClockScreen.kt`):**
   - Fullscreen split-screen layout with top player timer rotated 180°.
   - **Instant `ACTION_DOWN` response** (`pointerInput` `awaitFirstDown`) with **180ms debounce** to prevent accidental double-taps.
   - Massive non-jitter tabular numerals (`fontFeatureSettings = "tnum"`), move counter, pause/reset/time-adjust center bar, presets (Bullet 1+0, Blitz 3+2, 5+0, Rapid 10+5, Classical, Custom), supporting **Fischer increment**, **Bronstein delay**, **Simple delay**, and **Multi-stage FIDE** controls, plus per-move thinking-time tracking.
3. **Zero-to-Pro Visual Chess Academy & Saved Guide (`ui/screens/academy/`):**
   - Accessible BOTH from **Tab 3 (الأكاديمية)** AND from a prominent top card inside **Tab 5 (الإعدادات → دليل الشطرنج المصوّر الكامل)**.
   - **Level 1 — موسوعة القطع المصوّرة (Interactive Piece Encyclopedia):** 6 rich visual cards (**الملك ∞، الوزير 9، الرخ 5، الفيل 3، الحصان 3 - حرف L، البيدق 1**) each with a custom visual piece illustration, an interactive mini-board highlighting exact movement arrows, Arabic explanation, and a **"جرّب تحركها بنفسك"** sandbox right inside the card.
   - **Level 2 — القواعد والنقلات الخاصة:** Interactive mini-board lessons for Check, Checkmate, Stalemate (التعادل بالحصار), Short/Long Castling, En Passant, and Pawn Promotion.
   - **Level 3 — التريكات والتكتيكات:** Interactive playable lessons for Fork (الشوكة), Pin (الربط), Skewer (السيخ), Discovered Attack, Back-Rank Mate, and Scholar's Mate (كش نابليون وكيفية صده).
   - **Level 4 — الاستراتيجية والقاموس:** Opening principles, Middlegame plans, Endgame principles, plus a searchable **Arabic Chess Glossary** (with authentic Arabic terms and English equivalents).
   - Persist completion checkmarks in `LessonProgressEntity` (Room).
```

---

## PROMPT 4 — Offline Puzzles, Blunder-to-SRS Deck, Post-Game Analysis, Openings/Endgames, Board Editor & Complete Settings

```text
Continue building **رُقعة (Ruq'ah)** (`com.ruqah.chess`). Keep all previous files intact.

### TASK FOR PROMPT 4
1. **Offline Curated Puzzle Bank (`data/puzzles/OfflinePuzzleBank.kt` & `ui/screens/puzzles/`):**
   - Bundle **60+ verified offline puzzles** across categories: **رقعة مصغّرة للمبتدئين (Micro-Board Pattern Focus)**, **كش مات في 1**, **كش مات في 2**, **شوكة وربط**, **تكتيكات متقدمة**, and **نهايات**.
   - Support **Rated Mode** (local puzzle Elo with fair rating penalty on hint instead of punitive hearts) and **Practice Mode**, with 3-stage progressive hints.
2. **Offline Blunder-to-SRS Deck (`domain/srs/FsrsScheduler.kt` & `BlunderDeckScreen.kt`):**
   - Whenever a player makes a Blunder (`evalDrop >= 250 cp`) in a match, automatically save the FEN, best engine move, motif explanation, and played move to `BlunderCardEntity` in Room.
   - Review due blunder cards using an offline FSRS-inspired spaced-repetition scheduler (`صعب / جيد / سهل`) with empty-state illustration when caught up.
3. **Post-Game Analysis, Move-Time Chart & Checkmate Share Card (`ui/screens/analysis/`):**
   - Compute move-by-move classifications (**ممتازة / جيدة / غير دقيقة / خطأ / خطأ فادح**), player accuracy %, interactive move list (`dir="auto"` for SAN), evaluation swing graph, and **per-move thinking-time bar chart**.
   - **1-Tap Shareable Checkmate Card:** Render a branded Ruq'ah summary bitmap (result, accuracy %, opponent, final board snapshot) and share via Android `FileProvider` share sheet.
4. **Openings Explorer, Endgame Drills, Board Editor & Coordinates/Blindfold Trainer:**
   - `OpeningExplorerScreen`: Browse 30+ openings with Arabic/English names, interactive board arrows, and "تدرّب على الافتتاح" mode.
   - `EndgameDrillsScreen`: Playable drills against the Kotlin engine (K+Q vs K, K+R vs K, K+2R vs K, Opposition K+P vs K, Lucena, Philidor).
   - `BoardEditorScreen`: Place/remove pieces, set side-to-move/castling rights, paste/copy FEN or PGN, and launch "العب من هذه الوضعية" or "حلّل الوضعية".
   - `CoordinatesTrainerScreen`: 30-second square-naming sprint + Blindfold toggle option.
   - `DailyWarmupScreen`: Guided 10-minute sequence (3 puzzles -> 1 endgame drill -> 1 blunder card) updating `DailyActivityEntity` heatmap.
5. **Complete Settings Screen (`ui/screens/settings/SettingsScreen.kt`):**
   - Top highlighted golden card: **«دليل الشطرنج المصوّر الكامل (من الصفر للاحتراف)»** opening `AcademyHubScreen` directly.
   - Visual 4-Theme selector swatches (**رُقعة التراثي / شَاه الخزفي الملكي / الورق العاجي / AMOLED**) + piece style selector.
   - Gameplay toggles: Move Confirmation, Tactical X-Ray, Colorblind Geometric Markers, Sound Effects (synthesized/bundled subtle wooden move/capture/check audio), Haptics.
   - Data & Backup: Saved Games Archive, Export/Import PGN files via Android SAF, Clear/Reset Progress with confirmation dialog, and About screen.
```

---

## PROMPT 5 — Motion Polish, Feature Completeness Check & Mandatory 8-Rule Pre-ZIP Python Static Audit

```text
Perform the final polish and verification pass on **رُقعة (Ruq'ah)** (`com.ruqah.chess`).

### TASK FOR PROMPT 5
1. **Motion & Tactile Polish:**
   - Smooth 180ms piece slide animations, spring bottom sheets (`dampingRatio = 0.78f`), king-in-check crimson pulse, and checkmate/streak celebration feedback.
   - Verify haptic feedback on move, capture, check, checkmate, puzzle solve, and OTB clock press.
   - Verify RTL mirroring on all Arabic screens while keeping the 8x8 chessboard strictly FIDE LTR, and verify font scaling up to 200% without text clipping.
2. **Zero Dead Buttons & Feature Traceability Verification:**
   - Inspect every screen and confirm 100% of all 15 traced features (Engine, 10 AI Personalities, Pass & Play + 180° OTB, Standalone Clock, Zero-to-Pro Visual Academy in Tab 3 & Settings, Puzzles + Micro-boards, Blunder-to-SRS, Arabic Tactical Coach, Post-Game Analysis + Time Chart + Share Card, Openings, Endgames, Board Editor + PGN/FEN, Daily Warm-up + Heatmap, Coordinates/Blindfold, 4 Themes) are visibly wired with zero stubs or `TODO`s.
3. **MANDATORY PRE-ZIP PYTHON STATIC AUDIT (Run before creating the final ZIP):**
   Execute a Python audit script across `app/src/main/**/*.kt`, `app/build.gradle.kts`, `.github/workflows/build-apk.yml`, and `app/src/main/res/values*/strings.xml` checking:
   - Zero literal newlines or invalid backslash escapes inside single-quoted `"..."` Kotlin strings (ignoring `"""..."""`, comments, and char literals).
   - Zero duplicate named parameters in the same Composable/NavGraph call block.
   - 100% key parity between `values/strings.xml` and `values-ar/strings.xml` + valid XML parsing.
   - Explicit `import com.ruqah.chess.R` in every `.kt` file referencing `R.`.
   - `.map { Unit }` present on every `runCatching` returning `Result<Unit>`.
   - `app/build.gradle.kts` contains the global Compose `-opt-in=` compilerOptions block.
   - `.github/workflows/build-apk.yml` does NOT reference `setup-android` and uses `gradle/actions/setup-gradle@v4` with `gradle-version: '8.9'`.
   - `mipmap-*` launcher PNGs exist and are non-empty.
   Fix every single issue found until the audit prints `0 ERRORS — READY FOR GITHUB ACTIONS`, then package the clean project ZIP (`Ruqah-Chess-Android.zip`).
```

---

## Mobile-Only GitHub Codespaces One-Liner Deploy

After uploading `Ruqah-Chess-Android.zip` to your GitHub repository via browser (`Upload files` → `Commit changes`), run this one-liner in GitHub Codespaces:

```bash
git pull && ZIP=$(ls -t *.zip | head -n 1) && rm -rf /tmp/app_src && mkdir -p /tmp/app_src && unzip -o "$ZIP" -d /tmp/app_src && SRC=$(dirname "$(find /tmp/app_src -name 'settings.gradle*' | head -n 1)") && cp -rf "$SRC"/. . && rm -f "$ZIP" && rm -rf /tmp/app_src && git add -A && git commit -m "Deploy Ruqah Chess Android build" && git push
```
