# Pitaka Architecture

Pitaka is an offline-first, single-module (`:app`) Android app built with Jetpack Compose, Room, and Kotlin Coroutines/Flow following Google's recommended Android app architecture (MVVM + Unidirectional Data Flow).

## Layer Overview & Dependency Direction

```text
ui  ──▶  domain/usecase  ──▶  data/repository  ──▶  data/local (Room) / preferences / backup
 │              │                     │
 └──────────────┴─────────────────────┴──▶  domain/model & domain/calculator (pure Kotlin)
```

- **`domain/model` & `domain/calculator`**: Pure Kotlin models, enums, exceptions, and money/date calculators (`Money`, `AmountExpressionEvaluator`, `BillRecurrenceCalculator`, `OfflineEntryParser`, `BalanceTrendCalculator`). Never import Room, Android, or Compose here.
- **`domain/usecase`**: Holds real cross-repository or non-trivial business logic (`ObserveHomeOverviewUseCase`, `ObserveHistoryUseCase`, `ObserveSavingsOverviewUseCase`, `ObserveBudgetOverviewUseCase`, `ObserveInsightsUseCase`, `PerformUndoUseCase`). Don't add thin pass-through use cases; ViewModels may call repositories directly for simple single-repository reads/writes.
- **`data`**: Owns persistence and platform integrations:
  - `data/local`: Room `PitakaDatabase` (`pitaka.db`, version `8`, exported schemas in `app/schemas`), DAOs (including `LabelDao`), `@Entity` classes (`WalletEntity`, `TransactionEntity`, `LabelEntity`, `TransactionLabelCrossRef`, `CategoryBudgetEntity`, etc.), `LedgerTypeConverters`, `PitakaMigrations` (`1→2` through `7→8`), `StarterDataSeeder`, and `mapper/LedgerMappers.kt` (converts Room entities/DAO rows into `domain/model` types).
  - `data/repository`: Focused repositories split by responsibility (`WalletRepository`, `TransactionRepository`, `LabelRepository`, `BudgetRepository`, `SavingsRepository`, `BillRepository`, `DebtRepository`, `RoutineRepository`, `SettingsRepository`, `BackupRepository`). Multi-table money mutations always run inside a single `database.withTransaction { ... }` block and enforce `SavingsAllocationGuard.assertWithinBalance(...)`.
  - `data/backup`, `data/preferences`, `data/reminders`, `data/security`: JSON/CSV backup & restore, SharedPreferences, WorkManager bill reminders, and BiometricPrompt helper.
- **`ui`**: Organized by feature (`home`, `history` / Ledger, `plan`, `stats`, `dues`, `savings`, `routines`, `insights`, `wallets` including `WalletDetailScreen`, `quickadd`, `settings`), plus `ui/app` (root 4-tab + center `+` navigation shell, `AppViewModel`, `AppLockGate`, `UiFeedbackBus`), shared `ui/components`, and `ui/theme`.
  - Each feature owns an immutable `*UiState`, a `*ViewModel`, and stateless Composables (`*Screen.kt`, optional `*Sheets.kt`).
  - Composables render immutable `domain/model` + `*UiState` and emit user events upward; they never import Room entities, DAOs, or repositories.
  - Cross-screen confirmation slips, snackbars, and undo triggers flow through `UiFeedbackBus` and are collected once at the root in `PitakaApp`.
- **`di/AppContainer.kt`**: Manual dependency injection container created once in `PitakaApplication`, providing lazy repositories, use cases, `UiFeedbackBus`, and a single `ViewModelProvider.Factory`. Manual DI keeps builds fast and unit/Robolectric tests simple without Hilt code-generation overhead.

## Where New Code Belongs

| What you're adding | Put it in |
|---|---|
| A new data type used by UI or calculators | `domain/model/` |
| Pure math, formatting, or recurrence rule | `domain/calculator/` |
| Business logic combining multiple repositories or transforming datasets | `domain/usecase/` |
| Room table, DAO query, or entity-to-domain mapping | `data/local/` (`entity/`, `dao/`, `mapper/`) + explicit `Migration` in `PitakaMigrations.ALL` |
| Persistence read/write for a domain area | Matching `data/repository/*Repository.kt` |
| A new screen or modal workflow | `ui/<feature>/` with `<Feature>UiState.kt`, `<Feature>ViewModel.kt`, `<Feature>Screen.kt` (and register in `AppContainer.viewModelFactory`) |
| Reusable UI control or design token | `ui/components/` or `ui/theme/` |
| Unit or Compose UI test | Mirror the source path under `app/src/test/java/com/pitaka/app/` |

## Data Safety Rules

- Never change `applicationId` (`com.pitaka.app`), `PitakaDatabase` package (`com.pitaka.app.data.local`), or `DATABASE_NAME` (`pitaka.db`).
- Never enable `fallbackToDestructiveMigration()`; every schema change requires an explicit `Migration` and exported schema JSON.
- All monetary values are stored and calculated in integer centavos (`Long`).
