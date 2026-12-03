# PLAN.md — "জমির হিসাব" (Jomir Hisab)

Offline native Android app for Bangladeshi land measurement. Kotlin + Jetpack Compose + Material 3.
Package: `com.rafi.jomi` · App name: `জমির হিসাব` · minSdk 26 · compileSdk 35 · targetSdk 35.

This file is written by the planner. The coding agent (`agy`) only writes code.
All decisions below are FINAL. Do not redesign, do not add features.

---

## 0. RULES FOR THE CODING AGENT (read first, every session)

1. At the start of every session: read `PLAN.md`, `PROGRESS.md`, and ONLY the specific files directly needed for the current task. Do not scan the whole project.
2. Do ONLY the one task the user names (example: "do T06"). Never start the next task.
3. Touch only the files listed in that task. Create new files only if listed or clearly required by the task.
4. Do not refactor, rename, reformat or "improve" existing code outside the task.
5. Think briefly. Do not write long plans or explanations. Write code.
6. Do not run Gradle builds, tests or emulators unless the user asks. The user compiles via GitHub Actions and pastes errors back.
7. Always output COMPLETE files, never partial snippets with "...rest unchanged".
8. Do not add libraries beyond section 2. Do not add the INTERNET permission.
9. When the task is done: tick it in `PROGRESS.md`, add one line "what was done / any known issue", then stop.
10. If something in the task is unclear or impossible, STOP and ask the user one short question. Do not guess.
11. User-visible text is Bangla (strings in `res/values/strings.xml`, no hard-coded text in composables). Unit Bangla labels in `data/units/` are allowed as domain data so `UnitEngine.kt` stays pure Kotlin. Code, comments and identifiers are English.

---

## 1. Product summary

Nine tools + saved land cards + settings:

| # | Tool | Bangla label |
|---|------|--------------|
| 1 | Land unit converter | রূপান্তর |
| 2 | Area calculator + land sketch | ক্ষেত্রফল |
| 3 | Share / division | ভাগাভাগি |
| 4 | Price calculator | দাম |
| 5 | Length converter | দৈর্ঘ্য |
| 6 | Scale-map calculator | স্কেল ম্যাপ |
| 7 | Saved land cards | জমির কার্ড |
| 8 | Share report (text / image / PDF) | শেয়ার |
| 9 | Settings + unit profiles | সেটিংস |

Core promise: works 100% offline; the user can change what "1 কাঠা / 1 বিঘা / 1 কানি" means for his own area.
Every result screen shows a small note: "আনুমানিক হিসাব। দলিল ও সার্ভেয়ারের মাপ মিলিয়ে নিন।"

---

## 2. Tech stack (fixed)

- Kotlin, Jetpack Compose, Material 3, single Activity.
- Navigation Compose, ViewModel + StateFlow (MVVM), Room (cards + history), DataStore Preferences (settings).
- No DI framework (manual `AppContainer` object + `viewModelFactory { initializer { ... createSavedStateHandle() } }`). No network library. No image library (use `BitmapFactory` / `ImageDecoder`).
- Pick stable library versions that work together (compatible with Gradle 8.11.1, AGP 8.7.x, Kotlin 2.1.x, Java 17); keep them in `gradle/libs.versions.toml`.
- Images for cards: system Photo Picker (`ActivityResultContracts.PickVisualMedia`, no storage permission), then COPY the file into `filesDir/cards/` and store the file path.
- PDF: `android.graphics.pdf.PdfDocument` (built in). Share via `FileProvider`.

### Package layout

    com.rafi.jomi
    ├── MainActivity.kt
    ├── JomiApp.kt                // NavHost + scaffold
    ├── core/
    │   ├── BanglaDigits.kt       // digit conversion, input normalising
    │   ├── NumberFormat.kt       // lakh/crore grouping, trimming decimals
    │   └── Motion.kt             // durations, easings, reduce-motion check
    ├── data/
    │   ├── units/                // UnitDef, UnitProfile, UnitEngine, DefaultProfiles, GoldenChecks
    │   ├── settings/             // SettingsRepository (DataStore)
    │   └── db/                   // Room: LandCard, HistoryItem, DAOs, AppDatabase, HistoryRepository
    ├── math/
    │   ├── AreaMath.kt           // shapes, Heron, quad-with-diagonal
    │   ├── ShareMath.kt          // equal / ratio / fraction
    │   └── ScaleMath.kt
    ├── ui/
    │   ├── theme/                // Color.kt, Type.kt, Theme.kt, Shapes.kt
    │   ├── components/           // ResultCard, NumberField, UnitPicker, AnimatedNumber, ToolTile, EmptyState, ApproxNote
    │   └── screens/              // home, converter, length, area, share, price, scale, cards, settings
    └── report/                   // ReportBuilder (text, bitmap, pdf)

---

## 3. Unit system (the heart of the app)

**Base unit for all land math: square foot (Double).** Everything converts through sq ft.
Never store converted values; store base sq ft and the profile id.

### 3.1 Land units and Bangla labels (display order in Converter)
| id | Bangla | notes |
|----|--------|-------|
| `shotok` | শতক (শতাংশ) | profile-dependent |
| `katha` | কাঠা | profile-dependent |
| `bigha` | বিঘা | profile-dependent (usually 20 × katha) |
| `kani` | কানি | profile-dependent |
| `gonda` | গন্ডা | profile-dependent |
| `kora` | কড়া | profile-dependent |
| `chhotak` | ছটাক | = katha / 16 |
| `sqft` | বর্গফুট | 1.0 (base) |
| `sqyd` | বর্গগজ | 9 sq ft |
| `sqm` | বর্গমিটার | 10.7639104 sq ft |
| `sqhat` | বর্গহাত | 2.25 sq ft |
| `acre` | একর | 43,560 sq ft |
| `hectare` | হেক্টর | 107,639.104 sq ft |
| `decimal` | — | do NOT add; শতক is the same thing |

### 3.2 Built-in profiles (sq ft values)
A profile = a map of the profile-dependent units to sq ft.

| Unit | Profile A: প্রচলিত (default) | Profile B: শতক-ভিত্তিক | Profile C: চট্টগ্রাম (শাহী কানি) |
|------|------|------|------|
| shotok | 435.6 | 435.6 | 435.6 |
| katha | 720 | 718.74 (= 1.65 শতক) | 720 |
| bigha | 14,400 (= 20 katha) | 14,374.8 (= 33 শতক = 20 katha) | 14,400 |
| kora | 216 | 217.8 (= 0.5 শতক) | 653.4 (= 1.5 শতক) |
| gonda | 864 | 871.2 (= 2 শতক) | 2,613.6 (= 6 শতক) |
| kani | 17,280 | 17,424 (= 40 শতক) | 52,272 (= 120 শতক) |

Note: public sources disagree on kani/gonda/kora across regions (for example ৮ হাত নল = 17,280 sq ft, কাচ্চা কানি = 40 শতক = 17,424 sq ft, শাহী কানি = 120 শতক = 52,272 sq ft). Because of this:
- The profile editor (Settings) lets the user edit every profile-dependent unit and save a custom profile.
- Built-in profiles cannot be deleted. Custom ones can.
- Show in Settings a small warning: "এলাকাভেদে মান আলাদা হয়। নিজের এলাকার মান দিয়ে বদলে নিন।"

### 3.3 Golden checks (must hold under Profile A within 1e-4 tolerance; use as a self-check when writing UnitEngine)
- 1 কাঠা = 720 sq ft = 1.6529 শতক = 66.8902 m²
- 1 বিঘা = 20 কাঠা = 14,400 sq ft
- 1 একর = 100 শতক = 60.5 কাঠা = 3.025 বিঘা
- 1 হেক্টর = 107,639.104 sq ft = 149.4988 কাঠা = 7.4749 বিঘা
- 1 কাঠা = 16 ছটাক
- 1 কানি = 20 গন্ডা = 80 কড়া (must hold for Profile A, Profile B, and Profile C)

### 3.4 Engine contract (pure Kotlin, no Android imports in `UnitEngine.kt`)

    enum class Kind { LAND, LENGTH }
    data class UnitDef(val id: String, val labelBn: String, val kind: Kind)
    fun toBase(value: Double, unitId: String, profile: UnitProfile): Double   // -> sq ft (or ft for length)
    fun fromBase(base: Double, unitId: String, profile: UnitProfile): Double
    fun convert(value: Double, from: String, to: String, profile: UnitProfile): Double
    fun convertAll(value: Double, from: String, profile: UnitProfile): Map<String, Double>

### 3.5 Length units (to feet)
`ft` ফুট 1 · `in` ইঞ্চি 1/12 · `hat` হাত 1.5 · `yd` গজ 3 · `m` মিটার 3.28083990 · `cm` সেন্টিমিটার 0.0328083990 · `link` লিংক 0.66 · `chain` চেইন 66.
(হাত = 18 ইঞ্চি is fixed, not profile-dependent.)

---

## 4. Math specs (pure Kotlin in `math/`)

### AreaMath
All inputs must be `> 0` in one chosen length unit (default ফুট); convert to feet, output sq ft, then show in all land units:
- Rectangle: `l × w`
- Triangle (base, height): `½ b h`
- Triangle (three sides, Heron): `s=(a+b+c)/2; √(s(s-a)(s-b)(s-c))`. Validate triangle inequality (`a+b>c && a+c>b && b+c>a`), else return error `INVALID_TRIANGLE`.
- Trapezoid: `½ (a+b) h`
- Circle: `π r²`
- Quadrilateral with sides a,b,c,d and diagonal p (accurate): area = Heron(a,b,p) + Heron(c,d,p), where a,b adjacent sides on one side of the diagonal and c,d on the other. Both triangles must be valid, else return `INVALID_TRIANGLE`.
- Quadrilateral without diagonal (approximate): `((a+c)/2) × ((b+d)/2)`; UI MUST show label "আনুমানিক — কর্ণ দিলে নির্ভুল হবে".

### Sketch coordinates (Quadrilateral and 3-side Triangle)
Quadrilateral vertices A,B,C,D with AB=a, BC=b, CD=c, DA=d, diagonal AC=p:

    A = (0,0); C = (p,0)
    Bx = (a² + p² − b²) / (2p);  By = +√(max(0.0, a² − Bx²))
    Dx = (d² + p² − c²) / (2p);  Dy = −√(max(0.0, d² − Dx²))

Triangle (3 sides) vertices A,B,C with AB=c, AC=a, BC=b:

    A = (0,0); B = (c,0)
    Cx = (a² + c² − b²) / (2c);  Cy = +√(max(0.0, a² − Cx²))

Scale to fit the canvas with padding. Draw side lengths as labels at edge midpoints; dashed line for the diagonal.

### ShareMath
- Equal: `total / n` (n ≥ 1).
- Ratio: `total × part / sum` (sum > 0).
- Fraction: each heir has `num/den` (den > 0, num ≥ 0). Show each share; show "মোট অংশ" and "বাকি" (remaining = total − sum). If sum of fractions > 1 + 1e-9, show a clear error and do not compute.
- Output each share in the user's chosen unit plus a mixed form (example: "২ কাঠা ৫ ছটাক") using the profile:
  - If chosen unit is `kani`, `gonda`, or `kora`: decompose `কানি -> গন্ডা -> কড়া`.
  - If chosen unit is `acre` or `shotok`: decompose `একর -> শতক`.
  - Otherwise: decompose `বিঘা -> কাঠা -> ছটাক`.
  - Skip leading zero units; floor larger units, round last unit to 2 decimals, and carry over if rounding reaches the next unit (e.g. if ছটাক >= 16.0, carry +1 to কাঠা).

### Price
- Total = area (in unit U) × price per U.
- Reverse: price per U = total / area (area > 0).
- Currency text "৳", grouping lakh/crore: `12,34,56,789`.

### ScaleMath
- Input modes: (1) ratio `1 : N` (N > 0), (2) "1 ইঞ্চি = X ফুট" (N = X × 12 when map unit is inch).
- Map length (ইঞ্চি, সেমি, মিমি) → real length (ফুট, গজ, মিটার): `real = map × N` (convert units through feet).
- Real length → map length: `map = real / N`.
- Map area (বর্গইঞ্চি, বর্গসেমি, বর্গমিমি) → real area: `real_area = map_area × N²` (convert map area to sq ft, multiply by `N²`, state clearly that area scales by the SQUARE of the scale).
- Show real results in ফুট, গজ, মিটার, and area in all land units.

---

## 5. Formatting rules (core/)

- Accept both Bangla and English digits in every input; normalise to ASCII before parsing. Accept `.` only (no `।`).
- Display digits per setting: Bangla (default) or English. Bangla digits: ০১২৩৪৫৬৭৮৯.
- Grouping: Bangladeshi style (last 3 digits, then groups of 2): `1,00,000`. Use for money and large sq ft (>= 1000).
- Decimals: max 4 for unit conversion results (trim trailing zeros), max 2 for money and mixed units. Never show scientific notation. Show "—" for empty/invalid, never "NaN" or "Infinity".
- Very small results (> 0 and < 0.0001) show "০.০০০১ এর কম".

---

## 6. Design system

### 6.1 Feel
Calm, trustworthy, earthy. Generous whitespace, big readable numbers, one clear action per screen. Material 3 components, custom colors and shapes. 8 dp grid. Minimum touch target 48 dp.

### 6.2 Colors (define in `Color.kt`; build `lightColorScheme` / `darkColorScheme` from them; no dynamic color)
| Role | Light | Dark |
|------|-------|------|
| primary (field green) | `#1F7A4D` | `#7FD6A6` |
| onPrimary | `#FFFFFF` | `#00391F` |
| primaryContainer | `#C9EFD8` | `#005232` |
| onPrimaryContainer | `#00210F` | `#C9EFD8` |
| secondary (soil amber) | `#9A6212` | `#F0BE6E` |
| secondaryContainer | `#FFDDB0` | `#5A3A00` |
| tertiary (river blue) | `#2E6A8E` | `#9FCBEA` |
| background / surface | `#FAF8F3` | `#101512` |
| surfaceVariant (cards) | `#EFEBE2` | `#1C231F` |
| onSurface | `#1B1C18` | `#E3E3DC` |
| outline | `#7A7D74` | `#8C9088` |
| error | `#BA1A1A` | `#FFB4AB` |
Check text contrast >= 4.5:1 for body text in both themes.

### 6.3 Typography
- Use the system font (Android renders Bangla with Noto Sans Bengali). Do not bundle fonts.
- Bangla needs more line height. Scale (sp / line height): Display result 40/52 Bold · Title 22/30 SemiBold · Section 18/26 Medium · Body 16/26 · Label 14/22 Medium · Caption 12/18.
- Results always use Display or Title style; units next to them use Label.

### 6.4 Shape and spacing
- Corner radius: cards 20 dp, buttons 16 dp, text fields 14 dp, chips full.
- Screen padding 16 dp; gap between cards 12 dp; inside cards 16 dp.
- Elevation: avoid shadows; use tonal surface color (`surfaceVariant`) and a 1 dp `outline` at 30% alpha for separation.

### 6.5 Motion (all in `core/Motion.kt`)
- Durations: micro 120 ms · standard 250 ms · emphasized 400 ms. Easing: `FastOutSlowInEasing`; emphasized uses `CubicBezierEasing(0.2f, 0f, 0f, 1f)`.
- Screen transition: fade + 16 dp slide (forward: from right; back: reverse), 250 ms.
- Number change: result numbers animate (count from old to new) over 400 ms via `AnimatedNumber`.
- Result cards: appear with staggered fade-in + 8 dp rise, 40 ms stagger between cards (max 8 cards animated, rest instant).
- Buttons / tiles: press scale to 0.97 in 120 ms.
- Land sketch: edges draw in sequence with `Animatable` progress 0->1 over 600 ms, then fill fades in 250 ms.
- Add/remove list items: `animateItem()` / `AnimatedVisibility`.
- Reduce motion: if the system animator duration scale is 0 (`Settings.Global.ANIMATOR_DURATION_SCALE`), set all durations to 0.
- Haptics: light tick on copy-to-clipboard and on save.

### 6.6 Components (build once in `ui/components`, reuse everywhere)
- `ToolTile(icon, label, onClick)` — home grid tile, 2 columns.
- `NumberField(label, value, onChange, suffix?)` — decimal keyboard, accepts Bangla digits, clear button, error text.
- `UnitPicker(selectedId, onSelect, units)` — dropdown/bottom sheet with Bangla labels.
- `ResultCard(label, valueText, unitLabel, onCopy)` — big number + unit; tap to copy.
- `AnimatedNumber(value, formatter)`.
- `EmptyState(icon, title, subtitle)`.
- `ApproxNote()` — the standard "আনুমানিক হিসাব…" caption.
- Icons: use `Icons.Rounded` from `material-icons-core` only (no extended icon pack, it is heavy). Draw missing icons as simple vector drawables.

### 6.7 UX rules
- Results update live while typing (debounce 150 ms). No "Calculate" button for converter / length / price.
- Area, share and scale screens: also live.
- Every screen has a top bar with back arrow; Home has the app title only.
- Keep last-used unit and last-used inputs per screen (in the ViewModel; saved across process death with `SavedStateHandle`).
- Save-to-history is automatic only when the user taps "সেভ"; no silent saving.
- Errors are inline under the field, in Bangla, never toasts.
- Accessibility: every icon has `contentDescription`; text scales with system font size without clipping; do not rely on color alone.

---

## 7. Screens

### Navigation
Bottom bar with 3 items: **হোম**, **কার্ড**, **সেটিংস**. Home is a 2-column grid of 6 `ToolTile`s: রূপান্তর, ক্ষেত্রফল, ভাগাভাগি, দাম, দৈর্ঘ্য, স্কেল ম্যাপ. Tool screens hide the bottom bar. Under the grid, a "সাম্প্রতিক" row showing the last 3 history items (hidden if none).

### Converter (রূপান্তর)
Number field + unit picker at top. Below: one `ResultCard` per land unit (all units except the selected one), in this order: শতক, কাঠা, বিঘা, কানি, গন্ডা, কড়া, ছটাক, বর্গফুট, বর্গগজ, বর্গমিটার, বর্গহাত, একর, হেক্টর. Top-right: profile chip (shows active profile name, tap -> profile sheet to switch). Buttons: "সেভ" (to history, wired in T13), "কার্ডে যোগ" (wired in T14).

### Length (দৈর্ঘ্য)
Same pattern as Converter using length units.

### Area (ক্ষেত্রফল)
Shape selector (horizontal chips): আয়তক্ষেত্র, ত্রিভুজ, ত্রিভুজ (তিন বাহু), ট্র্যাপিজিয়াম, চতুর্ভুজ, বৃত্ত. Length-unit picker (default ফুট). Fields change per shape. For চতুর্ভুজ: a toggle "কর্ণ আছে" -> shows diagonal field and the sketch; without it show the approximate label. Result: area as a large sq ft number plus a `ResultCard` grid of all land units. Sketch card appears for চতুর্ভুজ (with diagonal) and ত্রিভুজ (তিন বাহু). Buttons: "সেভ", "কার্ডে যোগ".

### Share (ভাগাভাগি)
Top: total land (number + land unit). Mode tabs: সমান / অনুপাত / ভগ্নাংশ. List of "অংশীদার" rows (name optional, value field), add/remove with animation. Each row result shows the share in the chosen unit and the mixed form. Footer: total check line. Button: "সেভ".

### Price (দাম)
Mode tabs: "মোট দাম বের করুন" / "প্রতি এককে দাম বের করুন". Area + unit, price + unit. Result in large ৳ with lakh/crore grouping. Button: "সেভ".

### Scale map (স্কেল ম্যাপ)
Scale input (ratio or "1 ইঞ্চি = X ফুট"), map measure with map unit (ইঞ্চি, সেমি, মিমি), direction toggle map->real / real->map, plus a second section for map area (বর্গইঞ্চি, বর্গসেমি, বর্গমিমি) -> real area. Show the reminder that area scales by the square. Button: "সেভ".

### Cards (জমির কার্ড)
List of cards (title, mouza, area in preferred unit, thumbnail). FAB "নতুন কার্ড". Card detail/edit: title (required), মৌজা, দাগ নম্বর, খতিয়ান নম্বর, area (number + unit, stored as sq ft), note, up to 5 images (Photo Picker), delete with confirm. Search box on the list. Share button -> report.

### Settings (সেটিংস)
- Active profile (list of built-in + custom), "নতুন প্রোফাইল" (copy of current, then edit), edit unit values.
- Digits: বাংলা / English.
- Theme: সিস্টেম / লাইট / ডার্ক.
- Default area unit (for displaying cards).
- History: "ইতিহাস মুছুন".
- About: version, "সম্পূর্ণ অফলাইন — কোনো তথ্য বাইরে যায় না।"

### Report / Share
From a result or a card: bottom sheet with 3 options: টেক্সট, ছবি, PDF.
- Text: title, inputs, key results, the approx note, "জমির হিসাব অ্যাপ".
- Image: render a 1080 px wide card with `android.graphics.Canvas` (use `StaticLayout` for multi-line Bangla text, no View screenshots): app name, title, 4–6 key lines, sketch if available, footer note.
- PDF: A4, same content as the image but text-first; `PdfDocument` + `StaticLayout`.
Share with `Intent.ACTION_SEND` and `FileProvider` (declare provider in the manifest, `res/xml/file_paths.xml`).

---

## 8. Data model

    @Entity LandCard(id: Long auto, title, mouza, dagNo, khatianNo, areaSqft: Double,
                     profileId: String, note, imagePaths: String /* "|" separated */, createdAt, updatedAt)
    @Entity HistoryItem(id: Long auto, tool: String, title: String, summary: String, createdAt)

Settings in DataStore: `activeProfileId`, `customProfilesJson`, `digitMode`, `themeMode`, `defaultAreaUnit`.
Custom profiles are stored as JSON via `org.json` (built in), no extra library.
History keeps the last 100 items; delete older ones on insert.

---

## 9. Manifest / build notes
- Permissions: none. (No INTERNET, no storage.)
- `android:allowBackup="false"`.
- `FileProvider` authority: `${applicationId}.fileprovider`.
- Adaptive launcher icon: simple green rounded square with a white land-plot outline (vector). Do this in T18 only.
- Build environment: compiled via GitHub Actions (`gradle assembleDebug` with Gradle 8.11.1, Java 17, compileSdk 35, targetSdk 35) without requiring a binary `gradle-wrapper.jar` in the repo.
- Release: enable R8 shrink + resource shrink in `release`; do not enable in `debug`.

---

## 10. TASK LIST (do one per session; in this order)

Each task: "Do only this." Update `PROGRESS.md` when finished.

**T00 — Skeleton + theme + PROGRESS.md**
Create/adjust the Android Gradle project (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`), package `com.rafi.jomi`, `Color.kt`, `Type.kt`, `Shapes.kt`, `Theme.kt` (section 6), `Motion.kt` (section 6.5), `strings.xml` with app name, a `MainActivity` that shows an empty themed Scaffold. Verify `PROGRESS.md` has checklist T00–T18 (`- [ ] Txx name`).
Done when: GitHub Actions compiles the debug APK cleanly and app launches to a themed empty screen in light and dark.

**T01 — Formatting core**
`BanglaDigits.kt` (toBangla, toAscii, normaliseInput), `NumberFormat.kt` (BD grouping, trim decimals, money, small-value rule), both pure Kotlin.
Done when: `1234567.5` -> `12,34,567.5`; `১২৩.৪৫` parses to `123.45`; NaN/Infinity -> `—`.

**T02 — Unit data + engine**
`UnitDef`, `UnitProfile`, `DefaultProfiles` (A, B, C from 3.2), `UnitEngine` (3.4), length units (3.5). Include a `GoldenChecks.kt` file with a plain function `runGoldenChecks(): List<String>` that returns failed checks from 3.3 (empty list = pass). No test framework needed.
Done when: all golden checks in 3.3 hold.

**T03 — Settings repository**
`SettingsRepository` with DataStore: active profile, custom profiles (JSON), digit mode, theme mode, default area unit. Expose `Flow`s and suspend setters. Add `AppContainer` object holding it.
Done when: values persist after app restart (wire a temporary debug read in MainActivity, remove it after).

**T04 — Navigation + Home**
`JomiApp.kt` NavHost, routes for all screens (placeholder screens that show only a title), bottom bar (হোম/কার্ড/সেটিংস), Home grid with `ToolTile`s, screen transitions (6.5). Create `ToolTile`.
Done when: every tile opens its placeholder and back works with the transition.

**T05 — Shared components**
`NumberField`, `UnitPicker`, `ResultCard`, `AnimatedNumber`, `EmptyState`, `ApproxNote`. Show them once on a temporary preview screen, then delete the preview.
Done when: number field accepts Bangla digits and shows the clear button; `ResultCard` copies to clipboard with a haptic tick.

**T06 — Converter screen**
Per section 7. ViewModel with `StateFlow` + `SavedStateHandle`, uses `UnitEngine.convertAll`. Profile chip + sheet to switch profile. Live results, staggered card animation. Provide placeholder callbacks for "সেভ" and "কার্ডে যোগ" (wired in T13/T14).
Done when: typing 1 with কাঠা selected shows 1.6529 শতক, 0.05 বিঘা, 720 বর্গফুট (Profile A).

**T07 — Length screen**
Same pattern as T06 for length units.
Done when: 1 হাত shows 1.5 ফুট, 18 ইঞ্চি, 0.5 গজ.

**T08 — Area screen (no sketch)**
`AreaMath.kt` all shapes (section 4) + screen with shape chips and per-shape fields, errors for invalid triangles, approximate label for quadrilateral without diagonal.
Done when: rectangle 60×40 ফুট -> 2,400 sq ft = 3.3333 কাঠা (Profile A); triangle sides 30,40,50 -> 600 sq ft.

**T09 — Land sketch**
`LandSketch` composable using `Canvas`, coordinates per section 4, labels on edges, dashed diagonal, draw-in animation (6.5). Show for চতুর্ভুজ-with-diagonal and ত্রিভুজ (তিন বাহু).
Done when: sides 50,40,45,35 with diagonal 60 draws a valid shape that scales to the card and animates once on first display.

**T10 — Share screen**
`ShareMath.kt` + screen per section 7 (equal / ratio / fraction), mixed-unit output ("২ কাঠা ৫ ছটাক"), animated add/remove rows, fraction-sum error.
Done when: 10 কাঠা among 3 equal -> 3.3333 কাঠা each, mixed form shown; fractions 1/2 + 3/4 shows the error.

**T11 — Price screen**
Both modes, lakh/crore money formatting, live results.
Done when: 5 শতক × ৳4,00,000 per শতক = ৳20,00,000.

**T12 — Scale-map screen**
`ScaleMath.kt` + screen (section 4 and 7), both directions, area-square rule with reminder text.
Done when: map 2 ইঞ্চি at 1 ইঞ্চি = 20 ফুট -> 40 ফুট; map area 4 sq in at that scale -> 4 × 240² sq in worth, shown correctly in sq ft (state formula in code comment).

**T13 — Room database + history**
Entities/DAOs/`AppDatabase` (section 8). `HistoryRepository`. Wire "সেভ" buttons in T06–T12 screens to add history items. Home "সাম্প্রতিক" row reads from it. "ইতিহাস মুছুন" is wired in T15.
Done when: saving from the converter shows the item on Home after relaunch.

**T14 — Land cards**
List, search, FAB, add/edit screen, Photo Picker with copy-to-`filesDir/cards/`, delete (also delete the image files), empty state. "কার্ডে যোগ" from Converter/Area pre-fills the area.
Done when: a card with 2 photos survives app restart; deleting it removes its files.

**T15 — Settings screen**
Per section 7: profile list, profile editor (all profile-dependent units, validation: values > 0, and bigha must equal 20×katha only as a hint, not enforced), digit mode, theme mode, default area unit, clear history.
Done when: switching to Profile C changes Converter results immediately; a custom profile persists.

**T16 — Report / share**
`ReportBuilder` (text, bitmap via Canvas, PDF via PdfDocument), FileProvider, share bottom sheet; add the share button to result screens and card detail.
Done when: all three formats open correctly in WhatsApp / a PDF viewer and show Bangla text without broken glyphs.

**T17 — Polish**
Empty/error states everywhere, dark-theme review, large-font check (system font scale 1.3), reduce-motion handling, content descriptions, remove any leftover debug code.
Done when: no hard-coded UI strings in composables; no clipped text at 1.3× font scale.

**T18 — Icon + release config**
Adaptive icon (vector), R8 settings (section 9), versionName `1.0.0`. Nothing else.
Done when: icon shows correctly on the launcher in light and dark.

---

## 11. Out of scope (do not build)
GPS or map-based measuring, online features, accounts, ads, registration-fee or tax calculators, Islamic inheritance (ফারায়েজ) rules, cloud backup, any new tool not in section 1.
