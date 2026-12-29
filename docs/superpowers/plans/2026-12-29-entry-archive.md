# Entry Archive and Permanent Delete Implementation Plan

> **For agentic workers:** Implement this plan task-by-task using TDD (red-green-refactor). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add entry archiving, restoring, and permanent deletion inside a dedicated Archived Entries screen, with Archive vs Delete choices across Ledger and Home.

**Architecture:** Add `isArchived: Boolean = false` to `TransactionEntity` via Room migration `v8 -> v9`, filter active ledger/balance/analytics/CSV queries by `isArchived = 0`, and expose atomic archive, restore, and permanent delete operations in `TransactionRepository`. Surface the Archive/Delete choice in Edit sheets, Home action sheet, and swipe-left choice sheets, and push a new `ArchivedEntriesScreen` from the Ledger header.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Room (KSP schema export), Coroutines/Flow, kotlinx.serialization, JUnit4 + Robolectric + Compose UI Test.

**Spec:** [2026-12-29-entry-archive-design.md](../specs/2026-12-29-entry-archive-design.md)

## Global Constraints

- Explicit Room migration `v8 -> v9` with `ALLOW_DESTRUCTIVE_MIGRATION = false`; never lose user data.
- `TransactionBackupDto.isArchived` defaults to `false` for backward compatibility with existing backups and cloud snapshots.
- Semantic theme tokens from `DESIGN.md` only (no hard-coded hex colors in screens), >= 48dp touch targets, `heightIn(min = ...)` for large font scale, reduced motion honored, WCAG AA contrast in Light and Dark themes.
- No em dashes (`—`) and no middle-dot telemetry chains in UI copy.
- Do not touch or revert existing uncommitted KKB/utang note changes in the working tree.

## Review Focus

1. **Savings goal over-allocation on archive/restore:** Archiving an inflow into a Savings wallet or restoring an outflow from a Savings wallet must enforce `SavingsAllocationGuard.assertWithinBalance` and roll back on `SavingsGoalOverAllocatedException` (pinned in Task 2).
2. **Linked entries rejected on archive:** Attempting to archive a paid bill transaction, utang payment, `DEBT_LENT`/`DEBT_BORROWED`, confirmed routine transaction, or transfer with linked savings goal allocations must throw `IllegalArgumentException` and leave `isArchived = false` (pinned in Task 2).
3. **Permanent delete safety & receipt cleanup:** Permanent delete must only remove rows with `isArchived = 1`, must never create an undo snapshot, and must delete attached receipt files on disk only after the DB commit (pinned in Task 2).
4. **Transfer group archive consistency in Cloud Sync merge:** If a 3-way merge produces mixed `isArchived` flags across legs of a `transferGroupId`, `LedgerSnapshotMerger` must normalize all legs in that group to a single `isArchived` state (pinned in Task 3).
5. **Swipe reset and back navigation:** Swiping left on a Ledger or Home row must reset the row back to its settled position while opening the Archive/Delete choice sheet (cancelling leaves the entry untouched); pressing system Back on `ArchivedEntriesScreen` must return to Ledger without finishing the activity (pinned in Task 5 & Task 6).

---

## File Map

- Modify: `app/src/main/java/com/pitaka/app/data/local/entity/TransactionEntity.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/PitakaDatabase.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/PitakaMigrations.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/TransactionDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/WalletDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/CategoryDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/LabelDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/mapper/LedgerMappers.kt`
- Modify: `app/src/main/java/com/pitaka/app/domain/model/TransactionModels.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/repository/TransactionRepository.kt`
- Modify: `app/src/main/java/com/pitaka/app/domain/usecase/PerformUndoUseCase.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/backup/PitakaBackupManager.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/sync/LedgerSnapshotMerger.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryUiState.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryViewModel.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryScreen.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryEditSheets.kt`
- Create: `app/src/main/java/com/pitaka/app/ui/history/ArchivedEntriesScreen.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/home/HomeViewModel.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/app/PitakaApp.kt`
- Create: `app/src/test/java/com/pitaka/app/data/local/PitakaMigration8To9Test.kt`
- Create: `app/src/test/java/com/pitaka/app/ui/history/ArchivedEntriesScreenTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/local/PitakaDatabaseSafetyTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/repository/TransactionRepositoryTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/backup/PitakaBackupManagerTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/sync/LedgerSnapshotMergerTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/history/HistoryViewModelTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/history/HistoryScreenTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/home/HomeViewModelTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/home/HomeScreenTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/app/PitakaBackNavigationTest.kt`

---

### Task 1: Schema v9, Migration 8 -> 9, and Active/Archived DAO Queries

**Files:**
- Modify: `app/src/main/java/com/pitaka/app/data/local/entity/TransactionEntity.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/PitakaDatabase.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/PitakaMigrations.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/TransactionDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/WalletDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/CategoryDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/dao/LabelDao.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/local/mapper/LedgerMappers.kt`
- Modify: `app/src/main/java/com/pitaka/app/domain/model/TransactionModels.kt`
- Create: `app/src/test/java/com/pitaka/app/data/local/PitakaMigration8To9Test.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/local/PitakaDatabaseSafetyTest.kt`

**Interfaces:**
- Produces:
  - `TransactionEntity.isArchived: Boolean = false` (`@ColumnInfo(defaultValue = "0")`, indexed with `occurredAtMillis`)
  - `PitakaDatabase.DATABASE_VERSION = 9`, `PitakaMigrations.MIGRATION_8_9`
  - `RecentTransaction` / `RecentTransactionRow` optional `billOccurrenceId: String? = null`, `debtPaymentId: String? = null`
  - `TransactionDao.observeArchived(): Flow<List<HistoryTransactionRow>>`
  - `TransactionDao.setArchivedById(id: String, isArchived: Boolean)`
  - `TransactionDao.setArchivedByTransferGroup(transferGroupId: String, isArchived: Boolean)`
  - `TransactionDao.getAllArchived(): List<TransactionEntity>`
  - `TransactionDao.deleteAllArchived()`
  - Active queries in `TransactionDao`, `WalletDao`, `CategoryDao`, and `LabelDao` filter `t.isArchived = 0` while `getAll()`, `countAll()`, `countByCategoryId()`, `getById()`, and `getByTransferGroup()` continue to see all rows.

- [ ] **Step 1: Write failing migration and safety tests**
  - Create `PitakaMigration8To9Test` constructing a real v8 SQLite DB matching `8.json`, migrating via `PitakaMigrations.ALL`, verifying existing transactions get `isArchived = false` and new archived rows can be queried separately from active rows.
  - Update `PitakaDatabaseSafetyTest` to assert `9.json` exists with `isArchived` column, `PitakaMigrations.ALL.size == 8`, and `MIGRATION_8_9` runs `8 -> 9`.
- [ ] **Step 2: Run tests to verify they fail**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.data.local.PitakaMigration8To9Test" --tests "com.pitaka.app.data.local.PitakaDatabaseSafetyTest"`
  - Expected: FAIL (compile error / version mismatch before schema update).
- [ ] **Step 3: Implement schema v9, `MIGRATION_8_9`, DAO filters, and `RecentTransaction` linked fields**
  - Add `@ColumnInfo(defaultValue = "0") val isArchived: Boolean = false` and `Index(value = ["isArchived", "occurredAtMillis"])` to `TransactionEntity`.
  - Bump `PitakaDatabase.DATABASE_VERSION = 9`, add `MIGRATION_8_9` to `PitakaMigrations.ALL`.
  - Filter `isArchived = 0` on active queries in `TransactionDao` (`observeInRange`, `observeAll`, `observeOccurredAtMillisBefore`, `getAllForCsv`, `observeSavingsWalletTransactions`, `observeRecent`, `observeMonthlyTotals`, `observeCategoryExpenses`, `countInRange`, `getPeriodActivity`, `getCategoryExpensesInRange`), `WalletDao` (active/archived balance joins + `getBalanceCentavos`), `CategoryDao` (`observeByDirection` join), and `LabelDao` (`observeLabelsWithUsageCount` join).
  - Add `observeArchived()`, `setArchivedById()`, `setArchivedByTransferGroup()`, `getAllArchived()`, and `deleteAllArchived()` to `TransactionDao`.
  - Add `billOccurrenceId: String? = null` and `debtPaymentId: String? = null` to `RecentTransactionRow`, `RecentTransaction`, `observeRecent`, and `LedgerMappers`.
- [ ] **Step 4: Run migration and safety tests to verify they pass**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.data.local.PitakaMigration8To9Test" --tests "com.pitaka.app.data.local.PitakaDatabaseSafetyTest"`
  - Expected: PASS (and fresh `app/schemas/.../9.json` exported cleanly by Room KSP).

---

### Task 2: Repository Archive, Restore, and Permanent Delete Logic

**Files:**
- Modify: `app/src/main/java/com/pitaka/app/data/repository/TransactionRepository.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/repository/TransactionRepositoryTest.kt`

**Interfaces:**
- Consumes: Task 1 DAO methods.
- Produces on `TransactionRepository`:
  - `fun observeArchivedTransactions(): Flow<List<TransactionRecord>>`
  - `suspend fun archiveTransaction(transactionId: String): Boolean` (returns `true` if archived, `false` if not found/already archived; handles standalone entries and unallocated transfer groups atomically)
  - `suspend fun archiveTransferGroup(transferGroupId: String): Boolean`
  - `suspend fun restoreArchivedTransaction(transactionId: String): Boolean`
  - `suspend fun restoreArchivedTransferGroup(transferGroupId: String): Boolean`
  - `suspend fun permanentlyDeleteArchivedTransaction(transactionId: String): Boolean`
  - `suspend fun permanentlyDeleteArchivedTransferGroup(transferGroupId: String): Boolean`
  - `suspend fun permanentlyDeleteAllArchived(): Int` (returns count of permanently deleted entries, counting each transfer group as 1)

- [ ] **Step 1: Write failing repository unit tests in `TransactionRepositoryTest`**
  - `archiveAndRestoreSingleTransaction_excludesFromBalancesTotalsRecentAndRestoresCleanly`
  - `archiveAndRestoreTransferGroup_archivesBothLegsAndFeeAtomically`
  - `archiveTransaction_rejectsLinkedBillUtangRoutineAndAllocatedTransfer` (Review Focus #2)
  - `archiveAndRestore_enforcesSavingsAllocationGuard` (Review Focus #1)
  - `permanentlyDeleteArchivedTransactionAndAll_deletesOnlyArchivedRowsAndReceiptsWithoutUndo` (Review Focus #3)
- [ ] **Step 2: Run tests to verify they fail**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.data.repository.TransactionRepositoryTest"`
  - Expected: FAIL (unresolved methods).
- [ ] **Step 3: Implement archive, restore, and permanent delete methods in `TransactionRepository`**
  - In `archiveTransaction` / `archiveTransferGroup`: validate inside `database.withTransaction` that row(s) are not linked to `billOccurrenceId`, `debtPaymentId`, `DEBT_LENT`/`DEBT_BORROWED`, `routineDao.getOccurrenceByTransactionId(id)`, or `savingsGoalDao.getAllocationsByTransferGroup(groupId)`; mark `isArchived = 1`; call `savingsGuard.assertWithinBalance` on affected wallets; never delete receipts.
  - In `restoreArchivedTransaction` / `restoreArchivedTransferGroup`: set `isArchived = 0` inside `database.withTransaction` and enforce `savingsGuard.assertWithinBalance` on affected wallets.
  - In `permanentlyDeleteArchivedTransaction` / `permanentlyDeleteArchivedTransferGroup` / `permanentlyDeleteAllArchived`: verify `isArchived == true` inside `database.withTransaction`, delete row(s) without creating an undo snapshot, and invoke `onDeleteReceiptFile` for deleted receipt filenames after commit.
- [ ] **Step 4: Run `TransactionRepositoryTest` to verify all pass**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.data.repository.TransactionRepositoryTest"`
  - Expected: PASS.

---

### Task 3: Backup, CSV Export, Cloud Sync Merge, and Undo Support

**Files:**
- Modify: `app/src/main/java/com/pitaka/app/domain/usecase/PerformUndoUseCase.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/backup/PitakaBackupManager.kt`
- Modify: `app/src/main/java/com/pitaka/app/data/sync/LedgerSnapshotMerger.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/backup/PitakaBackupManagerTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/data/sync/LedgerSnapshotMergerTest.kt`

**Interfaces:**
- Consumes: Task 2 `TransactionRepository` methods.
- Produces:
  - `UndoAction.RestoreArchivedTransaction(val transactionId: String)`
  - `UndoAction.RestoreArchivedTransferGroup(val transferGroupId: String)`
  - `TransactionBackupDto.isArchived: Boolean = false`
  - `LedgerSnapshotMerger` normalizes mixed `isArchived` legs within any `transferGroupId`.

- [ ] **Step 1: Write failing backup and sync merge tests**
  - In `PitakaBackupManagerTest`: `backupAndRestore_preservesArchivedTransactionsAndExcludesThemFromCsv` (also verifies old JSON without `isArchived` defaults to `false`).
  - In `LedgerSnapshotMergerTest`: `mergeThreeWay_preservesArchivedFlagAndNormalizesMixedTransferGroupArchiveState` (Review Focus #4).
- [ ] **Step 2: Run tests to verify they fail**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.data.backup.PitakaBackupManagerTest" --tests "com.pitaka.app.data.sync.LedgerSnapshotMergerTest"`
  - Expected: FAIL.
- [ ] **Step 3: Implement Undo actions, backup DTO field, and transfer-group archive normalization in `LedgerSnapshotMerger`**
  - Add `RestoreArchivedTransaction` and `RestoreArchivedTransferGroup` to `UndoAction` and dispatch them in `PerformUndoUseCase`.
  - Add `val isArchived: Boolean = false` to `TransactionBackupDto` and map it in `exportBackupData` and `validateBackupData`.
  - In `LedgerSnapshotMerger` section `3h`, after ensuring transfer groups have both legs, normalize `isArchived` across all legs of each group using the `TRANSFER_OUT` leg's `isArchived` value so half-archived transfers never survive merge.
- [ ] **Step 4: Run backup and sync tests to verify they pass**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.data.backup.PitakaBackupManagerTest" --tests "com.pitaka.app.data.sync.LedgerSnapshotMergerTest" --tests "com.pitaka.app.data.sync.SyncPayloadCodecTest"`
  - Expected: PASS.

---

### Task 4: HistoryViewModel & HomeViewModel Archive Flows

**Files:**
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryUiState.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryViewModel.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/home/HomeViewModel.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/history/HistoryViewModelTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/home/HomeViewModelTest.kt`

**Interfaces:**
- Consumes: Task 2 & Task 3.
- Produces:
  - `HistoryUiState.archivedCount: Int = 0`
  - `ArchivedEntriesUiState(val entries: List<HistoryEntry>, val dateGroups: List<HistoryDateGroup>, val expenseCategories: List<Category>, val incomeCategories: List<Category>, val isLoading: Boolean)`
  - `HistoryViewModel.archivedUiState: StateFlow<ArchivedEntriesUiState>`
  - `HistoryViewModel.archiveTransaction(transactionId: String): Result<Unit>`
  - `HistoryViewModel.archiveTransferGroup(transferGroupId: String): Result<Unit>`
  - `HistoryViewModel.restoreArchivedTransaction(transactionId: String): Result<Unit>`
  - `HistoryViewModel.restoreArchivedTransferGroup(transferGroupId: String): Result<Unit>`
  - `HistoryViewModel.permanentlyDeleteArchivedTransaction(transactionId: String): Result<Unit>`
  - `HistoryViewModel.permanentlyDeleteArchivedTransferGroup(transferGroupId: String): Result<Unit>`
  - `HistoryViewModel.permanentlyDeleteAllArchived(): Result<Unit>`
  - `HomeViewModel.archiveTransaction(transactionId: String): Result<Unit>`

- [ ] **Step 1: Write failing ViewModel tests**
  - In `HistoryViewModelTest`: test archiving single & transfer entries updates `archivedCount` and `archivedUiState` and emits `RestoreArchivedTransaction` / `RestoreArchivedTransferGroup` Undo actions; test restoring returns entries to Ledger; test permanent delete single, transfer, and delete-all emit feedback without undo and remove entries permanently.
  - In `HomeViewModelTest`: test `archiveTransaction` removes entry from recent activity, updates balance, and emits `RestoreArchivedTransaction` Undo action that restores it.
- [ ] **Step 2: Run ViewModel tests to verify they fail**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.ui.history.HistoryViewModelTest" --tests "com.pitaka.app.ui.home.HomeViewModelTest"`
  - Expected: FAIL.
- [ ] **Step 3: Implement `HistoryUiState`, `ArchivedEntriesUiState`, `HistoryViewModel`, and `HomeViewModel` archive flows**
  - Observe `transactionRepository.observeArchivedTransactions()` combined with `txLabelsFlow`, transform with `ObserveHistoryUseCase.transformAndFilter(rows, HistoryFilter(), zoneId, labelsByTxId)` so transfers count as 1 entry, populate `archivedCount` on `HistoryUiState` and expose `archivedUiState`.
  - Wire archive, restore, permanent delete, and delete-all suspend methods with clear feedback messages via `feedbackBus`.
- [ ] **Step 4: Run ViewModel tests to verify they pass**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.ui.history.HistoryViewModelTest" --tests "com.pitaka.app.ui.home.HomeViewModelTest"`
  - Expected: PASS.

---

### Task 5: Archive vs Delete UI Flows (Ledger, Edit Sheets, Home, Swipe Choice)

**Files:**
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryEditSheets.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/history/HistoryScreen.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/home/HomeScreen.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/history/HistoryScreenTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/home/HomeScreenTest.kt`

**Interfaces:**
- Consumes: Task 4 ViewModel callbacks.
- Produces:
  - `HistoryScreen`: optional `onArchiveTransaction`, `onArchiveTransferGroup`, `onOpenArchivedEntries` callbacks (with safe defaults for callers/tests), Archive icon button + count badge in header, swipe-left on single and transfer rows opening `EntryRemoveChoiceSheet` (Archive vs Delete vs Cancel).
  - `EditTransactionSheet` & `EditTransferSheet`: optional `onArchive` callback showing **Archive entry** / **Archive transfer** alongside **Delete entry** / **Delete transfer** (hidden with clear explanation on bill/utang-linked entries).
  - `HomeScreen`: optional `onArchiveTransaction` callback; swipe-left opens `EntryRemoveChoiceSheet` (Archive vs Delete vs Cancel); `RecentEntryActionSheet` shows **Archive entry** alongside **View in Ledger** and **Delete entry**.

- [ ] **Step 1: Write/update failing Compose UI tests in `HistoryScreenTest` and `HomeScreenTest`**
  - Update existing swipe-left tests in `HistoryScreenTest` and `HomeScreenTest` to assert that swiping left opens the Archive/Delete choice sheet, resets the row cleanly without sticking, and triggers `onArchiveTransaction` or `onDeleteTransaction` depending on selection (and leaves entry untouched on Cancel) (Review Focus #5).
  - Add tests for Ledger header Archive button + badge count, `EditTransactionSheet` Archive button (shown for standalone, hidden for linked bill/utang), `EditTransferSheet` Archive transfer button, and `RecentEntryActionSheet` Archive entry button.
- [ ] **Step 2: Run UI tests to verify they fail**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.ui.history.HistoryScreenTest" --tests "com.pitaka.app.ui.home.HomeScreenTest"`
  - Expected: FAIL.
- [ ] **Step 3: Implement `EntryRemoveChoiceSheet` and Archive/Delete controls in `HistoryEditSheets.kt`, `HistoryScreen.kt`, and `HomeScreen.kt`**
  - Keep all copy plain, concise, free of em dashes, >= 48dp touch targets, `heightIn(min = ...)` for large fonts, semantic color tokens only.
  - Ensure `SwipeToDismissBox` resets to `Settled` when opening the choice sheet and supports custom accessibility actions for both Archive and Delete.
- [ ] **Step 4: Run `HistoryScreenTest` and `HomeScreenTest` to verify they pass**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.ui.history.HistoryScreenTest" --tests "com.pitaka.app.ui.home.HomeScreenTest"`
  - Expected: PASS.

---

### Task 6: Dedicated `ArchivedEntriesScreen` & `PitakaApp` Navigation Wiring

**Files:**
- Create: `app/src/main/java/com/pitaka/app/ui/history/ArchivedEntriesScreen.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/app/PitakaApp.kt`
- Create: `app/src/test/java/com/pitaka/app/ui/history/ArchivedEntriesScreenTest.kt`
- Modify: `app/src/test/java/com/pitaka/app/ui/app/PitakaBackNavigationTest.kt`

**Interfaces:**
- Consumes: Task 4 `ArchivedEntriesUiState` and `HistoryViewModel` restore/permanent-delete methods; Task 5 `onOpenArchivedEntries`.
- Produces:
  - `ArchivedEntriesScreen` composable with loading, empty, error, and date-grouped archived entries states, per-row **Restore** and **Delete permanently** (confirmed), entry detail preview sheet (including receipt zoom), and header **Delete all** (confirmed).
  - `RootDestination.ARCHIVED_ENTRIES` wired in `PitakaApp` so Ledger -> Archive pushes cleanly and Back returns to Ledger.

- [ ] **Step 1: Write failing tests in `ArchivedEntriesScreenTest` and `PitakaBackNavigationTest`**
  - In `ArchivedEntriesScreenTest`: test loading state, empty state, populated single + transfer entries in both Light and Dark mode, tapping **Restore** invokes restore callback (and surfaces error banner on failure), tapping **Delete permanently** requires confirmation before calling delete callback, and tapping **Delete all** requires confirmation before calling delete-all callback.
  - In `PitakaBackNavigationTest`: `backFromArchivedEntriesOpenedFromLedgerReturnsToLedgerWithoutExiting` (Review Focus #5).
- [ ] **Step 2: Run tests to verify they fail**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.ui.history.ArchivedEntriesScreenTest" --tests "com.pitaka.app.ui.app.PitakaBackNavigationTest"`
  - Expected: FAIL.
- [ ] **Step 3: Create `ArchivedEntriesScreen.kt` and wire `RootDestination.ARCHIVED_ENTRIES` in `PitakaApp.kt`**
  - Build `ArchivedEntriesScreen` matching Pitaka's `DESIGN.md` tokens, `ScreenTitle(title = "Archived entries", onBack = onBack, ...)`, unboxed summary strip, date headers, `PitakaListRow` + `FlowRow` actions (`Restore`, `Delete permanently`), detail sheet for inspecting notes/receipts, and confirmation `AlertDialog`s for permanent delete and delete all.
  - Wire `RootDestination.ARCHIVED_ENTRIES`, `onOpenArchivedEntries`, `historyViewModel` archive callbacks, and `homeViewModel.archiveTransaction` in `PitakaApp.kt`.
- [ ] **Step 4: Run `ArchivedEntriesScreenTest` and `PitakaBackNavigationTest` to verify they pass**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.ui.history.ArchivedEntriesScreenTest" --tests "com.pitaka.app.ui.app.PitakaBackNavigationTest"`
  - Expected: PASS.

---

### Task 7: Full Verification Gate & Vault Sync

**Files:**
- Modify: `.vault/_Context.md`
- Modify: `.vault/Memory-Bank/Lessons-and-Gotchas.md` (if any gotchas surfaced)

- [ ] **Step 1: Run complete unit + Robolectric test suite and debug APK assemble**
  - Run: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
  - Expected: 0 test failures, BUILD SUCCESSFUL.
- [ ] **Step 2: Verify antislop Delivery Gate**
  - Check Light & Dark themes, zero em dashes, WCAG AA semantic tokens, >= 48dp touch targets, empty/loading/error states, zero dead controls, and clean `git status --short`.
- [ ] **Step 3: Sync `.vault/_Context.md` (strictly under 60 lines)**
