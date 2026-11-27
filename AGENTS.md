# Vcman — AGENTS.md

Guide for AI agents and developers working in this repo. Read **Boundaries** before changing anything.

**Precedence:** this file (plus `CLAUDE.md` / `docs/adr/` if added later) > the official Kotlin Multiplatform guidance linked in **References** > general community practice. When code and this file disagree, fix the file — and for versions, `gradle/libs.versions.toml` always wins.

## Contents

1. [Quick reference](#1-quick-reference)
2. [Boundaries](#2-boundaries)
3. [Project overview](#3-project-overview)
4. [Architecture](#4-architecture)
5. [Coding conventions](#5-coding-conventions)
6. [Testing](#6-testing)
7. [Feature: LLM settings and API key](#7-feature-llm-settings-and-api-key)
8. [Feature: rubrics](#8-feature-rubrics)
9. [Feature: localization (i18n)](#9-feature-localization-i18n)
10. [Tech stack](#10-tech-stack)
11. [Roadmap: limitations and modernization backlog](#11-roadmap-limitations-and-modernization-backlog)
12. [References](#12-references)

## 1. Quick reference

| Task | Command |
|---|---|
| Check toolchain | `./gradlew --version` (no local Gradle/JDK install needed) |
| Build Android | `./gradlew :androidApp:assembleDebug` |
| Run iOS | Open `iosApp/` in Xcode and run (macOS + Xcode; simulator needs Apple Silicon) |
| Test Android/JVM | `./gradlew :sharedUI:testAndroidHostTest :sharedLogic:testAndroidHostTest` |
| Test iOS | `./gradlew :sharedUI:iosSimulatorArm64Test :sharedLogic:iosSimulatorArm64Test` |
| Test everything (macOS) | `./gradlew allTests` |
| Resolved version of a dependency | `./gradlew :sharedLogic:dependencyInsight --configuration androidRuntimeClasspath --dependency <name>` |

- The Android SDK path goes in `local.properties` (`sdk.dir=...`), which is never committed.
- CI (`.github/workflows/ci.yml`) runs the two test rows above as independent jobs `android-jvm` and `ios` on every PR to `main` and every push to `main`. `android-jvm` and `ios` pass `--continue`. A job's `name:` is its PR status-check name, so check branch protection before renaming one.

## 2. Boundaries

**Always**
- Use the `./gradlew` wrapper.
- Provide new dependencies through the Metro graph (`com.tekome.vcman.di`); never construct repositories or services in entry points or Composables.
- Declare every JVM/Kotlin dependency in `gradle/libs.versions.toml` and reference it as `libs.*`.
- Keep `sharedLogic` compiling for both platforms (`android`, `ios*`).
- Run the tests for every target you touched before reporting work as done.
- Update **Tech stack** when you change a version in the catalog, and **Roadmap** when you install or drop something listed there.

**Ask first**
- Adding any library, plugin or dependency, including anything in **Roadmap**.
- Adding a Gradle module, a target (`wasmJs`, `jvm`/desktop, …) or a CI workflow.
- Restructuring packages or moving files between modules.

**Never**
- Change `kotlin`, `agp`, `composeMultiplatform`, `material3` or SDK versions on your own.
- Hard-code a version in a `build.gradle.kts`.
- Edit or delete `README.md` (its Desktop/`jvmMain` mention is wizard leftover — there is no `jvm` target).
- Commit `local.properties`, `.idea/`, `node_modules/` or any `build/` directory.
- Put platform APIs (`android.*`, `platform.*`, `java.*` outside the stdlib) in `commonMain`.
- Hard-code an API key anywhere (source, resources, `BuildConfig`, `Info.plist`).
- Assume a **Roadmap** item exists in the code.

## 3. Project overview

Kotlin Multiplatform app (root project `Vcman`, package root `com.tekome.vcman`) for Android and iOS. Web was dropped: there is no `js` target and no `webApp`.

**Status: POC.** Features, on Android and iOS: LLM score analysis — pick a stored rubric and enter a subject in `SetupScreen`, get a `ScoreReportScreen`; rubric CRUD — structured rubrics (rubric → section → weighted question) stored in Room, managed in `RubricListScreen` / `RubricEditorScreen` (section 8); a Settings screen for the LLM provider, model and API key, and an optional Firecrawl key that turns on web search during analysis (issues #4, #6, #7, #11, #40, #58). Nothing else exists; see **Roadmap**.

| Path | Kind | Role | Targets | Depends on |
|---|---|---|---|---|
| `sharedLogic` | Gradle module | Pure-Kotlin business logic, ViewModels and the Room database included | `android`, `iosArm64`, `iosSimulatorArm64` | — |
| `sharedUI` | Gradle module | Compose Multiplatform UI for Android and iOS | `android`, `iosArm64`, `iosSimulatorArm64` (static framework `SharedUI`) | `sharedLogic` (`api`) |
| `androidApp` | Gradle module | Android entry point (`MainActivity`, `VcmanApplication` holds the graph) | — | `sharedUI` |
| `iosApp` | Xcode project, not Gradle | SwiftUI entry point; hosts `MainViewController()` from `sharedUI` `iosMain` | — | `SharedUI` framework |

`settings.gradle.kts` includes only `:androidApp`, `:sharedLogic` and `:sharedUI`. Build `iosApp` with Xcode.

**Source sets.** `sharedLogic`: `commonMain`, `androidMain`, `iosMain`, `commonTest`, `androidHostTest`, `iosTest`. `sharedUI`: `commonMain`, `androidMain`, `iosMain`, `commonTest`, `androidHostTest`, `iosTest`. iOS code goes in the intermediate `iosMain`/`iosTest` created by the default hierarchy template — never in `iosArm64Main`/`iosSimulatorArm64Main`.

## 4. Architecture

**Layers.** Dependencies point one way: `androidApp`/`iosApp` → `sharedUI` → `sharedLogic`. Inside `sharedLogic/commonMain`, layer by **package**, not by Gradle module (the codebase is too small for more modules):

| Package | Holds | Examples |
|---|---|---|
| `domain` | Pure models, no I/O | `ScoreModels.kt`, `Rubric.kt` (`Rubric`, `IdGenerator`), `LanguageTag` |
| `data` | I/O, LLM/search clients, storage, prompt building | `ScoreAnalysisService`, `SettingsRepository`, `KoogLlmChats.kt`, `FirecrawlSearchTool`, `RubricScoreReconciler`; `data.rubric`: `RubricRepository`, `RoomRubricRepository`, `VcmanDatabase` |
| `presentation` | One `ViewModel` per screen + typed UI state | `ScoreAnalysisViewModel`, `SettingsViewModel`, `RubricListViewModel`, `RubricEditorViewModel`, `AnalysisUiState`, `RubricDraft` |
| `di` | Metro dependency graph and its platform entry functions | `AppGraph`, `AndroidAppGraph`, `IosAppGraph`, `createAppGraph` |

`sharedUI` (`com.tekome.vcman.ui`) holds stateless Composables only.

**MVVM / unidirectional data flow.** ViewModels live in `sharedLogic` `presentation` (AndroidX Lifecycle KMP `ViewModel`) and expose `StateFlow`; Composables collect it and forward events. Composables own no business logic. This follows Google's architecture guidance, with Hilt replaced by Metro (see **Dependency injection**). ViewModels are created with `metroViewModel()`, never by hand.

**Navigation.** Navigation Compose with type-safe routes `HomeRoute`, `SettingsRoute`, `RubricListRoute` and `RubricEditRoute(rubricId: String? = null)` (null = new rubric) in `App.kt`. `SetupInput` (selected rubric id + subject) is hoisted above the `NavHost` so it survives a trip to Settings or the rubric screens. `ScoreAnalysisViewModel` is obtained with `metroViewModel()` in `App`, outside the `NavHost` (owner: Activity / `ComposeUIViewController`), so an in-flight analysis is kept. `SettingsViewModel` and `RubricListViewModel` are obtained with `metroViewModel()` inside their destination (owner: back-stack entry), so unsaved Settings edits are dropped on Back. `RubricEditorViewModel` is an assisted ViewModel created inside its destination with `assistedMetroViewModel(extras = ...)`, the route's `rubricId` put under `RubricEditorViewModel.RubricIdKey` in `MutableCreationExtras(entry.defaultViewModelCreationExtras)` (owner: back-stack entry). The editor leaves with `popBackStack<RubricEditRoute>(inclusive = true)` so a second call cannot pop the list too.

**Window insets.** Each destination owns its insets: Home applies `safeContentPadding()` in `AppContent`; Settings and the rubric screens let their `Scaffold`/`TopAppBar` handle them. Do not put `safeContentPadding()` back on the root `App()`, or app bars cannot draw edge-to-edge.

**Dependency injection (Metro).** Metro is a Kotlin compiler plugin (no KSP/KAPT), applied to `sharedLogic` only, so a missing binding fails at compile time.
- `AppGraph : ViewModelGraph` (`commonMain`, no annotation) holds the shared `@Provides`: `ConnectionTester`, `WebSearchKeyTester`, `ScoreAnalysisService`, `CoroutineDispatcher` (`Dispatchers.IO`, no qualifier yet), `Clock` (`Clock.System`), `IdGenerator` (`IdGenerator.Random`, UUIDs), `VcmanDatabase` (`@SingleIn(AppScope::class)`: `BundledSQLiteDriver`, the dispatcher as query context, `RubricSeedCallback`) and `RubricRepository` (`@SingleIn`, `RoomRubricRepository`). `AndroidAppGraph` (`androidMain`, `Context` via `@DependencyGraph.Factory`) and `IosAppGraph` (`iosMain`) extend it and add `SettingsRepository` and the `RoomDatabase.Builder<VcmanDatabase>` from `createRubricDatabaseBuilder(context)` / `createRubricDatabaseBuilder()` (file `vcman.db` in `getDatabasePath` / `NSDocumentDirectory`).
- `AppViewModelFactory` (`AppGraph.kt`, `@ContributesBinding`) receives both Metro maps: `viewModelProviders` and `assistedFactoryProviders`.
- Use `Clock` for time, not a `() -> Long`: Metro reads `() -> T` as a provider of `T`.
- Entry points call the plain per-platform function `createAppGraph(context)` / `createAppGraph()` and pass `graph.metroViewModelFactory` to `AppRoot` (`sharedUI`), which provides `LocalMetroViewModelFactory` and calls `App`. On Android the graph lives in `VcmanApplication` so it survives Activity recreation. `createGraph*` calls are compiler intrinsics: keep them in `sharedLogic`, not in `androidApp`/`sharedUI`.
- **Add a ViewModel** = put `@Inject @ViewModelKey @ContributesIntoMap(AppScope::class)` on the class and call `metroViewModel<X>()` in its screen. **Add a ViewModel with arguments** = `@AssistedInject` on the class, a nested `@AssistedFactory @ViewModelAssistedFactoryKey(X::class) @ContributesIntoMap(AppScope::class) fun interface Factory : ViewModelAssistedFactory` that reads the arguments from `CreationExtras` (a `CreationExtras.Key` in the companion), and `assistedMetroViewModel(extras = ...)` in the screen (see `RubricEditorViewModel`). **Add a shared dependency** = one `@Provides` in `AppGraph`; platform-specific ones go in the platform graph. No change to entry points.
- `createSettingsRepository(...)` and `createRubricDatabaseBuilder(...)` are `internal`: only the platform graph calls them. `RoomRubricRepository` and `RubricSeedCallback` are `internal` too.
- Injected constructors have no default arguments: Metro silently falls back to a default when a binding is missing, which would hide the `[Metro/MissingBinding]` compile error. Tests pass fakes explicitly.

**`expect`/`actual` vs interface.**
- `expect`/`actual` for small, stateless platform facts or platform singletons, where the compiler must force every target to implement it (e.g. `PlatformBackHandler` in `sharedUI`: `BackHandler` on Android, `NavigationBackHandler` on iOS; `VcmanDatabaseConstructor`, whose `actual` Room generates). `Platform.kt` (`getPlatform()`) still exists but has no caller since the web sample was removed. Factories whose signatures differ per platform are plain per-platform functions instead (e.g. `createSettingsRepository(context)` in `androidMain`, `createSettingsRepository()` in `iosMain`, `createAppGraph(context)` / `createAppGraph()`).
- A `commonMain` interface with per-platform implementations for anything with state, logic or a need to be faked in tests (e.g. `SettingsRepository`, `RubricRepository`, `WebSearchTool`, `LlmChat`; `SecretKeyProvider` is the same idea inside `androidMain`). Do not mix both mechanisms for the same concern.

**Coroutines.** Inject `CoroutineDispatcher` through the constructor with a default (see `StoredSettingsRepository`), or take the graph's `CoroutineDispatcher` (as the Room database does); never hard-code `Dispatchers.*` inside a function body. Rethrow `CancellationException` — never swallow it in a `catch (e: Exception)`. Work runs in `viewModelScope`; no `GlobalScope`.

## 5. Coding conventions

- `kotlin.code.style=official` (4-space indent), set in `gradle.properties`.
- Kotlin packages: `com.tekome.vcman` + `.domain` / `.data` / `.presentation` / `.di` / `.ui`. The Android namespaces `com.tekome.vcman.sharedLogic` / `.sharedUI` are only for generated `R`/resources — not Kotlin packages.
- `expect`/`actual` file names: `Xxx.kt` + `Xxx.android.kt` / `Xxx.ios.kt`.
- Composables: PascalCase; `modifier: Modifier = Modifier` is the first optional parameter.
- JVM target is 11 in every Kotlin/Android module — no Java APIs newer than 11.
- **Koog + JVM 11:** Koog's Android artifacts are JVM 17 bytecode. Calling a Koog `inline reified` function (e.g. `typeToken<T>()`) inlines that bytecode into our JVM 11 code and fails to compile; use the non-inline overload (`typeToken(typeOf<T>())`), as in `KoogLlmChats.kt`. Metro and metrox artifacts are Java 11 bytecode, so they have no such problem.
- Secrets use the `ApiKey` type everywhere so `toString()` never prints them; never put them in `rememberSaveable` or logs.

## 6. Testing

| Source set | Runs on | Gradle task | Use for |
|---|---|---|---|
| `commonTest` | every target | (part of each task below) | Shared logic and locale-independent UI tests (`kotlin.test`, `runTest`, `runComposeUiTest`) |
| `androidHostTest` | host JVM (Robolectric for UI) | `testAndroidHostTest` | Android-only code, exact-text locale tests, crypto with a software key, `StateRestorationTester` and system Back tests |
| `iosTest` | iOS simulator | `iosSimulatorArm64Test` | iOS-only code |

- **Fakes, not mocks.** Hand-written fakes of the `commonMain` interfaces (plus `MapSettings` and Ktor `MockEngine`); JVM-only mocking libraries do not run on Native and must not be added.
- Coroutine tests use `runTest` and inject a `TestDispatcher`.
- ViewModel tests construct the ViewModel directly with fakes (`FakeRubricRepository` for rubrics). UI tests that navigate to Settings or the rubric screens provide `LocalMetroViewModelFactory` with `TestViewModelFactory(X::class to { ... }, assisted = mapOf(RubricEditorViewModel::class to { extras -> ... }))` (fresh instance per `create`; `assisted` mirrors `assistedMetroViewModel` and reads arguments from `CreationExtras`). `AppGraphTest` (`sharedLogic` `commonTest`) builds `TestAppGraph : AppGraph` with a fake `SettingsRepository` and an in-memory database builder, and checks that every ViewModel, assisted ones included, can be created.
- **Room tests** run against a real database in `commonTest` (`RoomRubricRepositoryTest`): `inMemoryDatabaseBuilder()` / `fileDatabaseBuilder(path)` (`expect` in `TestDatabases.kt`, `actual` in `androidHostTest` and `iosTest`) + `buildForTest(dispatcher)` with `BundledSQLiteDriver` and the seed callback. On the host JVM the Android `sqlite-bundled` artifact cannot load its native library, so `sharedLogic` `androidHostTest` adds `sqlite-bundled-jvm`.
- `StateRestorationTester` is not implemented on iOS (`NotImplementedError`), so state-restoration tests live in `sharedUI` `androidHostTest` (`SetupStateRestorationTest`).
- Things that cannot run in tests need a manual check on a real device: Android Keystore and iOS Keychain persistence (kill the app, reopen, settings are still there).

## 7. Feature: LLM settings and API key

- **Where:** `sharedLogic` `data` (`LlmProviderType`, `LlmSettings`, `SettingsRepository`, `ConnectionTester` (provided by the graph), `KoogLlmChats.kt`) and `presentation` (`SettingsViewModel`); UI in `sharedUI/ui/SettingsScreen.kt` + `SettingsText.kt`. `LlmProviderType` lives in `data` because it carries the Koog client builder.
- **Add a provider = one enum entry** in `LlmProviderType` (`id`, `brand`, `defaultBaseUrl`, `defaultModel`, `createChat`) plus one `xxxCompatibleChat(settings, httpClientFactory)` builder in `KoogLlmChats.kt`. Everything else (Settings list, defaults, validation, storage, connection test, analysis) iterates `LlmProviderType.entries`. Never branch on a specific provider elsewhere. A persisted `id` never changes.
- **Base URL / path:** stored as typed (trimmed, trailing `/` removed). Koog appends the request path after the URL's own path: `openAiChatPath` sends `v1/chat/completions` when the URL has no path (`http://localhost:11434`) and `chat/completions` when it has one (`https://api.openai.com/v1`); `anthropicMessagesPath` sends `messages` when the path ends in `/v1`, else `v1/messages`. The model is a hand-built `LLModel` with minimal capabilities (OpenAI also needs `OpenAIEndpoint.Completions`; Anthropic needs the model in `modelVersionsMap`).
- **Key storage:** never stored with the other settings.
  - Android: AES-256-GCM with a key in the Android Keystore (`AesGcmSecretCipher`, `KeystoreSecretStore`), ciphertext in a separate preferences file. If the Keystore key is lost or invalidated (lock-screen change, restore to another device) the ciphertext is discarded and the user re-enters the key; provider/base URL/model are kept.
  - iOS: Keychain via `KeychainSettings`. Items survive an app uninstall; the next save overwrites them.
- **Plain `http://`** to a non-local host (anything but `localhost`, `127.0.0.1`, `[::1]`, `10.0.2.2`) shows a warning but is allowed.
- **Web search (Firecrawl, optional):** a blank key means search is off and the analysis request is the same as without the feature.
  - Model and storage: `WebSearchSettings(firecrawlKey)` via `SettingsRepository.loadWebSearch()/saveWebSearch()`. The key lives only in the `SecretStore` (`search.firecrawl_api_key`), saved by the same Save button as the LLM settings; a blank key removes it. `ScoreAnalysisViewModel` reads it on every analyze and passes `WebSearchToolConfig.Firecrawl`.
  - API: Firecrawl v2 only (`POST /v2/search` with `limit: 5`, results in `data.web`); v1 returns HTTP 410 after 2026-12-10. Search costs 2 credits per 10 results, even with `limit: 1`.
  - Errors: one table, `firecrawlFailureOf` in `FirecrawlErrors.kt`. 401/402/403 = the key is refused: the analysis fails with `AnalysisFailure.WebSearchRejected(httpStatus)` (402 = out of credits). Anything else = `WebSearchUnavailableException`: the `web_search` tool tells the model to continue without it, and the report sets `webSearchSkipped`, which shows a warning. `RecordingWebSearchTool` keeps a rejection even when the Koog agent swallows the tool error.
  - Key test: `FirecrawlKeyTester` calls `GET /v2/team/credit-usage` (no search credits) and maps through the same table. `KeyCheck` runs it in `viewModelScope`, independent of the LLM form and its connection test.
  - Prompt: `PromptBuilder.buildSystemPrompt(rubric, webSearchAvailable)` adds `<web_search_policy>` only when a tool is attached.
- **Security model — bring your own key, personal/dev use only.** The app calls the provider directly from the device with the user's own key; there is no backend. That is acceptable for a personal/POC build. It is **not** acceptable for a public App Store / Play Store release that ships or provisions a shared key: anything in the binary or on the device can be extracted, so a shared key must sit behind a backend proxy that authenticates users and enforces quotas.

## 8. Feature: rubrics

- **Where:** `sharedLogic` `domain/Rubric.kt`, `data/rubric/` (entities, `RubricDao`, `VcmanDatabase`, `RubricRepository` + `RoomRubricRepository`, `RubricSeedCallback`), `data/SampleRubrics.kt`, `data/PromptBuilder.kt`, `data/ScoreEnvelope.kt`, `data/RubricScoreReconciler.kt`, and `presentation` (`RubricListViewModel`, `RubricEditorViewModel`, `RubricDraft`, `RubricEditorActions`, `RubricSummary`); UI in `sharedUI/ui/RubricListScreen.kt`, `RubricEditorScreen.kt`, `RubricText.kt`, plus the picker in `SetupScreen.kt`.
- **Model:** `Rubric(id, title, description, sections, updatedAtEpochMillis)` → `RubricSection(id, name, questions)` → `RubricQuestion(id, text, weight, guidance)`. Order is list order. IDs are `String`s from the injected `IdGenerator`. A question's max points = `weight × 10` (`rawScore` is 0–10).
- **Storage (Room 3, schema v1):** tables `rubric`, `rubric_section` (`rubric_id` FK, `ON DELETE CASCADE`, `position`) and `rubric_question` (`section_id` FK, `ON DELETE CASCADE`, `position`), read through `@Embedded` + `@Relation` and sorted by `position` in the mapper. `exportSchema = true`; the JSON in `sharedLogic/schemas/` is committed — a schema change needs a version bump and a migration. Entities never leave `data`.
  - `save` replaces the whole tree in one `withWriteTransaction`: update-or-insert the rubric, delete its sections (questions cascade), insert sections and questions again. It uses `@Update` then `@Insert`, not `@Upsert`: `@Upsert` detects the conflict from the SQLite exception message, which is null on the Android host-test stubs.
  - Seed: `RubricSeedCallback.onCreate` inserts `SampleRubrics.cryptoBenchScore` (5 sections V/C/M/A/N, max 30/29/10/10/25) with raw SQL built from the entity's table/column constants. `onCreate` runs only when the database file is created, so a deleted sample never comes back.
- **Validation (`RubricDraft.errors`, typed `RubricFieldError`):** blank title, blank section name, blank question text, weight not a number (`,` or `.` as decimal separator), weight ≤ 0 or > 100 (`QuestionDraft.MAX_WEIGHT`). Save is disabled while errors exist. A rubric with no sections or questions can be saved; it just cannot be analyzed. Errors map to text in `RubricText.kt`.
- **Editor:** `RubricEditorUiState` = `Loading` / `NotFound` / `LoadFailed` / `Editing(draft, isNew, isDirty, saveStatus)`. Questions are edited in a dialog; sections and questions move with up/down buttons (no drag). Back with unsaved changes asks to discard (`PlatformBackHandler`). Deleting a rubric from the list asks for confirmation.
- **Analysis:** `ScoreAnalysisViewModel.analyze(rubricId, subjectQuery, language)` loads the rubric from `RubricRepository` (missing → `AnalysisFailure.RubricNotFound`; 0 questions → `MissingFields(RubricQuestions)`) and calls `ScoreAnalysisService.analyze(rubric, …)`.
  - Prompt: `PromptBuilder.buildSystemPrompt(rubric, webSearchAvailable)` renders `<rubric>` / `<section name=…>` / `<question id=… weight=…>` (with `<guidance>` when present), XML-escaping user text. The JSON schema asks only for `{subjectName, overallSummary, scores: [{id, rawScore, comment, sourceUrl}]}`; `decodeScoreReport` parses that into `ScoreEnvelope`.
  - `RubricScoreReconciler` builds the report: sections, labels and weights come from the stored rubric; the model only gives `rawScore`, `comment`, `sourceUrl`. Empty `scores` → `AmbiguousSubject`; a question with no score or a `rawScore` outside 0–10 → `InvalidResponse`; unknown ids are ignored; for a duplicate id the first score wins; sections without questions are left out of the report.
- **Setup selection:** `SetupInput(rubricId, subject)` is kept with `rememberSaveable` (not across an app restart). If `rubricId` is null or no longer exists (e.g. deleted), the rubric with the newest `updatedAt` is selected. Analyze is disabled while loading, with no rubric, or when the selected rubric has 0 questions.

## 9. Feature: localization (i18n)

Languages: `en` (default and fallback) and `vi`. The UI follows the device language only (no in-app switcher); any other language falls back to `en`. Uses Compose Resources, no extra library.

- **Strings:** `sharedUI/src/commonMain/composeResources/values/strings.xml` (en) and `values-vi/strings.xml`, one file per locale. Read with `stringResource(Res.string.<key>)` (`vcman.sharedui.generated.resources.Res`).
- **No hard-coded user-facing text** in Composables; only `@Preview` and test data may use literals. Dynamic values use positional placeholders (`%1$s`, `%1$d`), never concatenation.
- **ViewModels never return display strings.** They emit typed data (`AnalysisFailure`, `RequiredFieldId`, `SettingsFieldError`, `ConnectionTestResult`, `RubricFieldError`); `sharedUI/ui/AnalysisFailureText.kt`, `SettingsText.kt` and `RubricText.kt` map it to resources with an exhaustive `when` (no `else`), so a new case will not build without a message. Provider labels use one format string (`settings_provider_option`) plus `brand`.
- **LLM answer language** = the `content_language_tag` resource, exposed by `rememberContentLanguage()` and passed as `LanguageTag` through `ScoreAnalysisViewModel.analyze` → `ScoreAnalysisService.analyze` → `PromptBuilder.buildUserPrompt`. Reports already received are not re-translated when the locale changes.
- **Score decimal separator** = the `decimal_separator` resource (`formatScore(value, separator)`); minimal formatting, not CLDR.
- **Vietnamese glossary:** rubric = "rubric", score = "điểm", weight = "trọng số". Always write Vietnamese with diacritics.
- **Add a key:** add it to `values` and every `values-xx`. **Add a language:** create `values-xx/strings.xml` with every key (including `decimal_separator` and `content_language_tag` = `xx`), then add `xx` to `CFBundleLocalizations` in `iosApp/iosApp/Info.plist` and `knownRegions` in `iosApp/iosApp.xcodeproj/project.pbxproj`. No Kotlin change needed.
- **Guard:** `StringResourcesCompletenessTest` (`sharedUI` `androidHostTest`) fails on missing/unknown keys, differing placeholders, blank strings or a wrong `content_language_tag`. Compose Resources silently falls back to `values`, so this test is the only check.
- **Locale tests:** exact-text assertions only in `androidHostTest` (`LocalizedUiTest`, Robolectric `@Config(qualifiers = ...)`); `commonTest` asserts locale-independent facts only.
- **Android `app_name`** is a brand name (`translatable="false"` in `androidApp/src/main/res/values/strings.xml`).

## 10. Tech stack

Exact versions come from `gradle/libs.versions.toml`. If this table disagrees, that file wins.

**Toolchain and platform**

| Component | Version |
|---|---|
| Kotlin | 2.4.20 |
| Android Gradle Plugin (KMP library plugin `com.android.kotlin.multiplatform.library`) | 9.1.1 |
| Gradle wrapper (configuration cache + build cache on in `gradle.properties`) | 9.5.1 |
| Android compileSdk / targetSdk / minSdk | 37 / 37 / 27 |
| JVM target (all modules) | 11 |
| KSP (`com.google.devtools.ksp`; runs the Room compiler for `android`, `iosArm64`, `iosSimulatorArm64`) | 2.3.14 |

**Shared libraries**

| Library | Where | Version |
|---|---|---|
| Compose Multiplatform | `sharedUI` | 1.12.1 |
| Material3 (Compose) | `sharedUI` | 1.12.0-alpha03 |
| Navigation Compose Multiplatform | `sharedUI` | 2.9.2 |
| AndroidX Lifecycle (KMP: `viewmodel`, `-viewmodel-compose`, `-runtime-compose`) | `sharedLogic`, `sharedUI` | 2.11.0 |
| AndroidX Activity (Compose) | `androidApp`, `sharedUI` `androidMain` (`BackHandler` in `PlatformBackHandler`) | 1.13.0 |
| Navigation Event Compose Multiplatform (`org.jetbrains.androidx.navigationevent:navigationevent-compose`); also pulled in by Compose Multiplatform `ui-backhandler`, so bump it together with `composeMultiplatform` | `sharedUI` `iosMain` (`NavigationBackHandler` in `PlatformBackHandler`) | 1.1.0 |
| Metro (`dev.zacsweers.metro` plugin + `runtime`, `metrox-viewmodel`, `metrox-viewmodel-compose`); compiler plugin, bump it together with `kotlin` | `sharedLogic`, `sharedUI` | 1.4.5 |
| Koog (`koog-agents`, `prompt-executor-{anthropic,openai}-client`) | `sharedLogic` | 1.3.0 |
| Ktor client (core, content-negotiation; engines okhttp / darwin) | `sharedLogic` | 3.3.3 |
| kotlinx.serialization (json) | `sharedLogic`, `sharedUI` | 1.11.0 |
| kotlinx.coroutines core | `sharedLogic` | **transitive, not declared** — 1.10.2 on `android`/`ios*` |
| multiplatform-settings (+ `-coroutines`; `-datastore` in `androidMain`) | `sharedLogic` | 1.3.0 |
| AndroidX DataStore Preferences | `sharedLogic` `androidMain` | 1.2.1 |
| Room 3 (`androidx.room3` plugin + `room3-runtime`, `room3-compiler` via KSP; schema JSON in `sharedLogic/schemas`) | `sharedLogic` | 3.0.3 |
| AndroidX SQLite bundled driver (`sqlite-bundled`) | `sharedLogic` | 2.7.1 |

**Testing**

| Library | Where | Version |
|---|---|---|
| kotlin-test | all `*Test` | = Kotlin |
| kotlinx-coroutines-test | `sharedLogic` `commonTest` | 1.11.0 |
| Ktor client mock | `sharedLogic` `commonTest` | 3.3.3 |
| multiplatform-settings-test (`MapSettings`) | `sharedLogic` `commonTest` | 1.3.0 |
| Compose UI test (`runComposeUiTest`) | `sharedUI` `commonTest` | 1.12.1 |
| Robolectric | `sharedUI` `androidHostTest` | 4.15.1 |
| `android-all-instrumented` (Robolectric's SDK 34 jar, resolved by Gradle from Google's Maven Central mirror via `exclusiveContent` in `settings.gradle.kts`; tests run with `robolectric.offline=true` because Maven Central rate-limits CI with HTTP 429). Bump it with Robolectric. | `sharedUI` `androidHostTest` | 14-robolectric-10818077-i7 |
| `sqlite-bundled-jvm` (host native SQLite so `BundledSQLiteDriver` runs on the host JVM) | `sharedLogic` `androidHostTest` | 2.7.1 |

## 11. Roadmap: limitations and modernization backlog

Nothing in this section exists in the code. Each item needs an issue, and anything that adds a dependency or plugin needs approval first (**Boundaries**). Pick the latest stable version and check it against Kotlin / Compose Multiplatform / AGP above before adding it to the catalog.

**Product gaps (POC scope)**

| Gap | Today | Next step |
|---|---|---|
| Web feature | Dropped: no `js` target, no `webApp`, no web UI | If web comes back, decide a React UI over a Kotlin/JS `sharedLogic` vs. a Compose `wasmJs` target (new target: ask first) |
| Analysis history | Rubrics persist in Room (section 8); the subject, the rubric choice and the report are in memory only (`rememberSaveable` survives process death, not an app restart) | Add history tables to `VcmanDatabase` (questions already have stable ids); consider diff-based rubric save or rubric versions first, since save replaces the tree |
| Public release | Bring-your-own-key only (section 7) | Backend proxy holding the key |

**Engineering backlog (ordered by value / effort)**

| # | Item | Why (industry standard) | Applies to |
|---|---|---|---|
| 1 | Declare `kotlinx-coroutines-core` in the catalog | Main code imports it directly; today its version drifts per target via Koog/Ktor/Lifecycle | `sharedLogic` |
| 2 | ktlint + Compose Rules (Gradle plugin, run in CI); detekt optional | Enforced formatting and Compose pitfalls; today only an IDE-level ktlint setting in `.idea/` | all Kotlin |
| 3 | Convention plugins in `build-logic` (included build) | Removes duplicated target/compiler/Android config across `sharedLogic` and `sharedUI` | build |
| 4 | Logging: Kermit | Multiplatform logging with crash-reporting hooks | `sharedLogic` |
| 5 | Turbine | Deterministic `Flow`/`StateFlow` assertions in `commonTest` | tests |
| 6 | Raise JVM target 11 → 17 | Matches Koog's bytecode and current AGP defaults; removes the inline-function workaround | all modules (ask first) |
| 7 | Swift-friendly API: SKIE or KMP-NativeCoroutines | Only if Swift code starts consuming `Flow`/`suspend` directly; today Swift only hosts Compose | `sharedUI`/iOS |

Already done and no longer on the backlog: Ktor + kotlinx.serialization (issue #7), multiplatform-settings (issue #40), Navigation Compose (issue #40), DI with Metro, web search with a Firecrawl key in Settings (issue #58), persistence with Room 3 + KSP + `sqlite-bundled` (stored rubrics), explicit back-handler dependencies for `PlatformBackHandler` (`activity-compose`, `navigationevent-compose`), GitHub Actions CI with separate Linux/macOS runners.

## 12. References

- Kotlin Multiplatform project structure / hierarchy: https://kotlinlang.org/docs/multiplatform/multiplatform-hierarchy.html
- `expect`/`actual` and platform APIs: https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html, https://kotlinlang.org/docs/multiplatform/multiplatform-connect-to-apis.html
- Gradle best practices: https://kotlinlang.org/docs/gradle-best-practices.html
- Coroutines in KMP: https://kotlinlang.org/docs/multiplatform-mobile-concurrency-and-coroutines.html
- Testing KMP: https://kotlinlang.org/docs/multiplatform/multiplatform-run-tests.html
- Android app architecture: https://developer.android.com/topic/architecture
- Library search: https://klibs.io

---
Last verified against the repo on 2026-11-27 (Kotlin 2.4.20, AGP 9.1.1, Compose Multiplatform 1.12.1, Koog 1.3.0, Metro 1.4.5, Ktor 3.3.3, kotlinx.serialization 1.11.0, Room 3.0.3, KSP 2.3.14, AndroidX SQLite 2.7.1).
