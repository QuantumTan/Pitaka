# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Everyday Filipino individuals managing daily cash, e-wallets (GCash, Maya), bank accounts, savings ("Alkansya"), recurring bills, and informal personal debts ("Utang") in Philippine Pesos (₱) on Android phones.

## Product Purpose

Pitaka is an offline-first personal finance and ledger app that lets users see total money at a glance (Everyday vs. Savings), log expenses/income/transfers in seconds using a built-in expression keypad, track bills and person-grouped utang with partial repayments and "BAYAD" settlement, and grow savings goals without cloud lock-in or ads.

## Positioning

Unlike generic Western budgeting dashboards or ad-heavy expense trackers, Pitaka is rooted in authentic Filipino everyday money rituals: the printed resibo slip, the ruled kwaderno utang notebook with stamped "BAYAD" settlements, the fillable bamboo/coin alkansya vessel, and Philippine peso banknote/wallet craft.

## Operating Context

Used multiple times per day on Android phones (one-handed thumb operation in transit, markets, cafes, and at home in both bright daylight and dim evening lighting). Quick Add is high-frequency and must stay instant; Home, Savings, History, Bills & Utang, and Wallets are explored frequently and reward tactile feedback and clarity.

## Capabilities and Constraints

- Native Android Jetpack Compose + Material 3 (`compileSdk 36`, `minSdk 26`, `targetSdk 36`, Room v1 offline database).
- All existing features, flows, Room schemas, ViewModel state/events, biometric/PIN lock, Hide in Recents, and JSON/CSV backup & restore must stay fully functional.
- Both Light and Dark themes must work at full contrast (>= 4.5:1 body text, >= 3:1 large text / non-text UI) with manual System/Light/Dark switching.
- Reduced-motion (`ANIMATOR_DURATION_SCALE == 0f`) and TalkBack semantics / 48dp touch targets must be respected.
- No fake metrics, placeholder statistics, or fabricated transactions; real Room data only.

## Brand Commitments

- Keep and boldly reimagine Pitaka's Filipino cultural identity (Alkansya, Resibo, Kwaderno, BAYAD stamp, Peso notes) into an extravagant, tactile, deeply animated visual world with custom typography, custom Canvas/shader art, and physical motion.
- Expressive and tactile everywhere, instant where it counts: rich interactive visuals (tactile wallet deck, animated liquid/coin Alkansya, rolling odometer balances, interactive spending charts, floating animated dock, BAYAD stamp slam, spring press physics + haptics), while keeping Quick Add lightning-fast for daily use.
- Full-app scope: Home, History, Bills & Utang, Savings, Wallets, Quick Add, Settings, App Shell/Navigation, and App Lock screen.

## Evidence on Hand

- Working Android codebase with Room ledger engine, `PitakaViewModel`, starter wallets/categories, and Robolectric Compose UI test suite (`app/src/test/java/com/pitaka/app/`).

## Product Principles

- Tactile Filipino craft over generic SaaS card stacks: every major surface should feel like a physical, purposeful object in the Pitaka world rather than identical bordered rectangles.
- Purposeful physics over decorative noise: springs, haptics, rolling digits, stamp slams, and liquid vessels respond to real user actions and data changes.
- Speed under daily repetition: Quick Add and routine taps stay instant and thumb-ergonomic even as rare/meaningful moments celebrate.
- First-class Light and Dark craft: both daytime paper/craft warmth and nighttime ink/vault richness are designed intentionally.

## Accessibility & Inclusion

- Minimum 48x48dp touch targets, WCAG AA contrast in both Light and Dark themes, TalkBack content descriptions and merged semantics on custom Canvas visuals, and graceful reduced-motion fallbacks.
