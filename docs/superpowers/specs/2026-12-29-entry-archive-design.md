# Entry Archive and Permanent Delete Design

**Date:** 2026-12-29
**App:** Pitaka (`com.pitaka.app`)

## Intent & Why

Users need a safer middle ground than immediate permanent deletion when removing ledger entries. When removing an entry, they should be able to choose either **Archive** (reversible removal tucked out of active views) or **Delete** (existing direct removal with brief Undo). Inside a dedicated **Archived entries** view, users can **Restore** archived entries or **Delete permanently** (individually or all at once) when ready to wipe them for good.

## Goals, Non-Goals & Constraints

- **Goals:**
  - Offer both **Archive** and **Delete** choices for active entries across Ledger (`EditTransactionSheet`, `EditTransferSheet`, swipe-left) and Home (`RecentEntryActionSheet`, swipe-left).
  - Exclude archived entries from wallet balances, monthly totals, budgets, insights, streaks, widgets, recent activity, Wallet Detail, and CSV exports while keeping them intact in Room, JSON backups, and Cloud Sync.
  - Provide a dedicated **Archived entries** screen reachable from the Ledger header (with a live entry count badge when non-empty) supporting **Restore**, **Delete permanently** (with confirmation), and **Delete all** (with confirmation).
  - Support Undo immediately after archiving an entry or transfer.
  - Clean up attached receipt photos on disk only upon permanent deletion (never on archive).
- **Non-Goals:**
  - Auto-purging archived entries after N days.
  - Archiving entries linked to paid bills, utang records/payments, confirmed routines, or savings-goal-allocated transfers (these remain managed through their existing delete flows so linked balances never drift out of sync).
- **Constraints:**
  - Follow `DESIGN.md` semantic tokens only (no hard-coded hex in screens), `PitakaShapes`, tabular amounts, >= 48dp touch targets, `heightIn(min = ...)` for large font scale, reduced-motion support, and WCAG AA contrast in both Light and Dark modes.
  - No em dashes (`—`) in UI copy or docs; no middle-dot telemetry chains.
  - Explicit Room schema migration `v8 -> v9` (`ALLOW_DESTRUCTIVE_MIGRATION = false`), preserving all existing user records.
  - Backward-compatible `TransactionBackupDto` (`isArchived: Boolean = false` default) so older backups and cloud snapshots restore cleanly.

## Approaches Considered

1. **Excluded-while-archived boolean flag on `transactions` (`isArchived: Boolean = false`) (Chosen):**
   - Archiving sets `isArchived = 1` atomically on the transaction (or all legs of a transfer group). Active queries filter `isArchived = 0`; Archive screen observes `isArchived = 1`.
   - Wallet balances, monthly summaries, budgets, insights, streaks, and widgets update immediately on archive and restore, and permanent delete inside Archive wipes the row(s) and receipt files with no unexpected balance shift.
   - Matches Pitaka's existing `isArchived` pattern on `WalletEntity` and `SavingsGoalEntity`.
2. **Hide-only archive (archived entries still count in wallet balances):**
   - Rejected because archiving an accidental or unwanted entry would not fix the user's balance until permanent delete, causing a surprise balance jump later.
3. **Separate `archived_transactions` table:**
   - Rejected because it duplicates foreign keys, labels, backup tables, and 3-way sync merge logic for the same entity shape.

## Behavior & UX Summary

### 1. Archiving vs Deleting Active Entries
- **Edit entry (`EditTransactionSheet`)**: Archivable standalone entries show **Archive entry** alongside **Delete entry**. Linked entries (paid bill, utang record/payment, transfer single leg) keep **Delete entry** with clear explanatory copy.
- **Edit transfer (`EditTransferSheet`)**: Shows **Archive transfer** alongside **Delete transfer**. Transfers linked to savings goal allocations return a clear error explaining they cannot be archived separately.
- **Home recent entry sheet (`RecentEntryActionSheet`)**: Shows **View in Ledger**, **Archive entry** (for archivable entries), and **Delete entry**.
- **Swipe-left on Ledger & Home rows**: Resets the row cleanly and opens a compact **Remove entry?** / **Remove transfer?** bottom sheet offering **Archive** (when archivable), **Delete**, and **Cancel**. Linked non-archivable rows explain why Archive is unavailable and offer **Delete**.
- **Feedback & Undo**: Archiving emits `"Entry archived"` / `"Transfer archived"` with an **Undo** action that restores the archived entry or transfer group.

### 2. Archived Entries Screen (`RootDestination.ARCHIVED_ENTRIES`)
- Reached from an Archive icon button in the Ledger top bar (with a count badge when `archivedCount > 0`). System back returns to Ledger.
- **States**: Loading (`"Loading archived entries…"`), Empty (`"No archived entries"` explaining how entries appear here), Error banner (`LiveRegionMode.Polite`), and Populated list grouped by date.
- **Summary strip**: Shows exact archived count and states clearly that archived entries are excluded from balances and totals until restored.
- **Per-entry actions**: Each archived single entry or transfer displays its details and exposes **Restore** and **Delete permanently** (plus tapping a single entry opens a detail sheet with receipt preview if attached).
- **Permanent delete**: Always behind an `AlertDialog` confirmation (`"Delete entry permanently?"` / `"Delete transfer permanently?"` / `"Delete all archived entries?"`), with no Undo, deleting rows and any attached receipt photos.

### 3. Data, Backup, and Sync
- **Migration `v8 -> v9`**: Adds `isArchived INTEGER NOT NULL DEFAULT 0` and index `index_transactions_isArchived_occurredAtMillis` to `transactions`.
- **Backup & Sync**: `TransactionBackupDto` includes `isArchived: Boolean = false`. `PitakaBackupManager.exportBackupData()` exports both active and archived rows; `exportTransactionsCsv()` exports active rows only. `LedgerSnapshotMerger` preserves `isArchived` and normalizes transfer groups so all legs of a `transferGroupId` share the same `isArchived` state.
