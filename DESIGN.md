# Pitaka Design System

Clean, white-space-first money app. The numbers are the loudest thing on every screen; everything else is quiet.

## Principles
- **Amounts first.** Each screen has one obvious total (hero amount) and one obvious main action (blue).
- **Group with space and thin dividers, not boxes.** Content sits directly on the screen background. Rows are separated by 1dp dividers (`PitakaDivider`). No cards around lists, no shadows, no borders around sections.
- **One accent.** Electric blue is reserved for actions, links and selected states. Colour elsewhere only carries meaning: category icons, money in (green), overdue / destructive (red), due soon (amber).
- **No decoration.** No gradients, textures, guilloché, receipt edges, stamps, rotated badges, eyebrow labels (small uppercase text above headings), or monospace labels. Sentence case everywhere.
- **Say less.** Remove helper text that repeats the label. Keep text that prevents a mistake (e.g. "Not counted as income").

## Colour (semantic tokens only, never hard-coded hex in screens)
| Role | Light | Dark | Token |
|---|---|---|---|
| Screen background | `#FFFFFF` | `#111318` | `colorScheme.background` |
| Sheets | `#FFFFFF` | `#1B1E24` | `colorScheme.surfaceContainerLow` (use `PitakaModalSheet`) |
| Dialogs | `#FFFFFF` | `#22262D` | `colorScheme.surfaceContainerHigh` (AlertDialog default) |
| Text | `#11141A` | `#ECEEF2` | `onSurface` / `onBackground` |
| Secondary text | `#5B6270` | `#A4AAB6` | `onSurfaceVariant` (>= 4.9:1 on every surface) |
| Divider | `#E6E8EC` | `#323842` | `extended.divider` / `outlineVariant` |
| Field / control edge | `#7A818F` | `#767E8C` | `outline` (>= 3.2:1 on every surface) |
| Quiet tile on screen | `#F3F4F7` | `#1B1E24` | `extended.fill` |
| Chips, keypad keys, segment track | `#EDEFF3` | `#2B3038` | `extended.control` |
| Accent | `#1F56F5` | `#86A8FF` | `primary` / `onPrimary` |
| Money in, paid, reached | `#09763E` | `#5CCB8E` | `extended.positive` (+ `positiveContainer`) |
| Overdue, error, delete | `#C8261C` | `#FF8A80` | `extended.negative` = `colorScheme.error` |
| Due soon, low balance | `#A35200` | `#F2B35B` | `extended.warning` |
| Category icons | 8 tones | softer tints | `extended.categoryToneFor(name)`, `walletTone(kind)` |

Dark mode is designed, not inverted: neutral grey background, each raised layer (sheet → dialog → control) one step lighter, blue and category colours desaturated and lightened so they don't glare. Expenses are shown in normal text colour, not red.

## Type
Figtree only (`res/font/figtree_*`).
- Screen title: `headlineMedium` Bold 28sp (`ScreenTitle`).
- Section title: `titleMedium` Bold 17sp (`SectionHeader`).
- Row title: `bodyLarge` 16sp Medium. Supporting text: `bodySmall` 13sp.
- Amounts (`PitakaAmountStyles`, tabular figures): `hero` 40sp, `keypadDisplay` 44sp, `section` 20sp, `row` 16sp, `compact` 13sp.
- Never fix heights on text containers; use `heightIn(min = …)` so large font sizes grow instead of clipping.

## Layout
- Horizontal screen padding `ScreenPadding` (20dp). Section spacing 24–32dp. Rows ≥ 64dp (`PitakaListRow`).
- Touch targets ≥ 48dp. Main button 52dp (`PrimaryButton`), full width, at the bottom of sheets in the thumb zone.
- Bottom bar: flat, background colour, thin top divider, blue selected item. Blue "Add" button bottom-right above it.
- Shapes: small 10dp (chips, keys, fields), medium 14dp (buttons, tiles), sheets 28dp top corners.

## Components (`ui/components`)
`ScreenTitle`, `SectionHeader`, `PitakaDivider`, `PitakaListRow`, `LabelValueRow`, `EmptyState`, `PrimaryButton`, `SecondaryButton`, `PitakaModalSheet`, `CategoryIcon`, `WalletIcon`, `ToneIcon`, `PitakaChip`, `PitakaSlidingSegmentBar`, `DebtPersonRow`, `PaidLabel`, `SavedEntryBar`, `ThemeModeDialog`, `RollingPesoText`, `tactilePress`.

## Motion
Short and functional: 200–250ms ease-out enter, ~165ms exit. Rolling digits on totals. Everything collapses to instant when the system animation scale is 0.
