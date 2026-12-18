# Pitaka Design System

Tactile Filipino personal ledger and money craft. Physical money objects (the bifold Pitaka passbook, Peso wallet materials, fillable Alkansya vessel, Kwaderno utang ledger with BAYAD stamp, and thermal tear-off Resibo slip) anchor each screen while numbers stay immediately legible.

Dial: ENERGY 3 / RHYTHM 3 / MOTION 3

## Principles
- **Amounts first, craft second, noise never.** Every screen has one clear focal amount and one primary action. Craft geometry only appears where a surface represents a real physical money object (Passbook spine, Cash banknote notches, Bank EMV mark, E-wallet contactless arc, Alkansya coin vessel, Resibo serrated tear-off edge, BAYAD ink stamp).
- **Varied section rhythm (RHYTHM 3).** Alternate between one hero physical object, unboxed editorial strips separated by `PitakaDivider`, swipeable material decks, and clean open ledger lists. Never wrap every section in identical bordered cards or bento grids.
- **One primary accent + semantic peso colors.** Pitaka Cobalt (`primary`) is reserved for actions, links, and active states. Color elsewhere carries meaning: money in / paid / reached (`positive`, including `BayadStamp`), overdue / destructive (`negative`), due soon / low balance (`warning`), and Alkansya terracotta (`alkansyaClay` / `alkansyaHero`).
- **Purposeful physics (MOTION 3).** Springs, sliding thumbs, morphing controls, liquid meniscus settle, stamp slams, and rolling digits respond to real user actions and data changes. Zero infinite decorative loops. Everything collapses cleanly when `ANIMATOR_DURATION_SCALE == 0f`.
- **Say less, stay honest.** Every displayed metric comes from real Room data. No placeholder stats, no em dashes, no middle-dot telemetry chains, no buzzwords.

## Colour (semantic tokens only, never hard-coded hex in screens)
| Role | Light (Warm Ledger Paper) | Dark (Vault Obsidian) | Token |
|---|---|---|---|
| Screen background | `#FAF8F3` | `#0E1117` | `colorScheme.background` |
| Raised surface / cards | `#FFFFFF` | `#161B24` | `extended.fill` / `surfaceContainerLow` |
| Dialogs | `#FFFFFF` | `#1F2633` | `colorScheme.surfaceContainerHigh` |
| Primary text | `#14171F` | `#F2F3F7` | `onSurface` / `onBackground` |
| Secondary text | `#545C6C` | `#A4ACBC` | `onSurfaceVariant` (>= 5.4:1 on every surface) |
| Chart axis / muted ink | `#6B7280` | `#8A94A6` | `extended.chartMutedInk` (>= 4.5:1 AA across all palettes) |
| Ledger divider | `#E4DFD3` | `#272F40` | `extended.divider` / `outlineVariant` |
| Control / field edge | `#6F7582` | `#758096` | `outline` (>= 3.3:1 on every surface) |
| Tactile well / track | `#EFECE4` | `#262E3D` | `extended.control` |
| Primary accent | `#1E52E8` | `#86A8FF` | `primary` / `onPrimary` |
| Money in, paid, reached, BAYAD | `#0B6F3B` | `#5CCB8E` | `extended.positive` (+ `positiveContainer`) |
| Overdue, error, delete | `#BE281E` | `#FF8A80` | `extended.negative` = `colorScheme.error` |
| Due soon, low balance | `#9B4E00` | `#F2B35B` | `extended.warning` (+ `warningContainer`) |
| Resibo paper / ink / border | `#FFFDF7` / `#171B24` / `#DCD6C8` | `#1D222D` / `#F2F3F7` / `#333C4F` | `extended.resiboPaper` / `resiboInk` / `resiboBorder` |
| Alkansya clay tint / vessel | `#8C4122` / `#7C3A1E` | `#E8A482` / `#6B321A` | `extended.alkansyaClay` / `walletCardColors(SAVINGS)` |
| Hero badge backdrop | Hero `footerSurface` | Hero `footerSurface` | `hero.badgeSurface` (>= 6.5:1 AA with hero accents) |

### Curated Theme Palettes (`ThemePalette`)
Five WCAG AA verified palettes (`COBALT` default, `EMERALD`, `CLAY`, `INDIGO`, `PLUM`) customize `primary` / `primaryContainer`, subtle surface warmth (`background`, `control`, `divider`, dark elevation containers), and `brandHero` (including `badgeSurface` plus `positiveAccent`, `negativeAccent`, and `warningAccent` highlights on hero surfaces). Semantic peso colors (`positive`, `negative`, `warning`), `chartMutedInk`, and all four physical wallet materials (`CASH`, `EWALLET` via `ewalletHero`, `BANK` via `vaultHero`, `SAVINGS` via `alkansyaHero`) stay consistent across palettes.

## Type
Bricolage Grotesque (`PitakaDisplayFamily`) for expressive headings, wordmark, and hero amounts; Figtree (`PitakaSansFamily`) for UI copy and list rows. All amounts use tabular figures (`fontFeatureSettings = "tnum"`). Never fix heights on text containers; use `heightIn(min = ...)` so large font scales grow cleanly.

## Layout & Shape Hierarchy
- Horizontal screen padding: `ScreenPadding` (20dp). Section spacing: 22 to 30dp. Rows >= 64dp (`PitakaListRow`).
- Touch targets >= 48dp. Primary button 52dp (`PrimaryButton`).
- Deliberate radius scale (`PitakaShapes`): `extraSmall` 6dp (stamps, inline tags), `small` 12dp (chips, keys, fields, sliding thumb), `medium` 16dp (buttons, search bars, tiles), `large` 22dp (hero physical objects, dialogs), `extraLarge` 28dp (bottom sheets). Avoid uniform pill shapes across unrelated elements.

## Components (`ui/components` + `ui/savings`)
- **Brand & Icons:** `PitakaLogoMark`, `PitakaPesoIcon` (custom Philippine Peso vector mark), `CategoryIcon`, `WalletIcon`, `ToneIcon`.
- **Ledger & Layout:** `ScreenTitle`, `SectionHeader`, `PitakaDivider`, `PitakaListRow`, `LabelValueRow`, ruled `EmptyState` (minimal ledger-ruled layout), `PitakaLoadingState`, `PrimaryButton`, `SecondaryButton`, `PitakaModalSheet`, `ThemeModeDialog`, `PitakaDatePickerDialog`.
- **Tactile Money Objects & Controls:** `PitakaChip`, `PitakaSlidingSegmentBar`, `DebtPersonRow`, `PaidLabel`, `BayadStamp`, thermal tear-off `SavedEntryBar` (printed Resibo slip with serrated tear-off bottom edge, `LiveRegionMode.Polite`, and non-gesture dismiss), `AlkansyaVessel` (`ui/savings`), `walletMaterialCraft`, `passbookSpineCraft`.
- **Charts & Motion:** `CategoryProportionRibbon`, `CategorySpendBarList`, `IncomeExpenseBarChart`, `DailySpendBarChart`, `CategoryPieChart`, `CategoryDonutChart`, `RollingPesoText`, `tactilePress`, `rememberMorphCornerRadius`.
