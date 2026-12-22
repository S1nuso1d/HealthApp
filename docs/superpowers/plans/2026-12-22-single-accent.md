# Single accent Implementation Plan

> For agentic workers: implement small independent tasks, then integrate and verify.

**Goal:** User-selectable accent with exact classic fallback and retained semantic meaning.

**Architecture:** persisted device-local `AccentAppearance`, derived light/dark tonal roles through shared Material theme and existing area/card/hero helpers. Resolve direct decorative tokens using composable helpers; retain status colors and category cues. Profile selector exposes custom presets and preview.

**Tech Stack:** existing Kotlin + Compose + DataStore + JVM tests, no dependencies.

**Spec:** docs/superpowers/specs/2026-12-22-single-accent-design.md

## Global constraints
- Original checkout and database untouched; no production, push, or integration enable.
- Classic default, no background change unless enabled; preserved navigation and holiday style.
- Contrast requirements: 4.5:1 for text, 3:1 marks where relevant; dark/light and extreme colors.
- Preserve status semantics, BMI zones, named categories and error states.

## Tasks
- [x] Core agent: `data.preferences.AccentAppearance(enabled:Boolean=false, seedArgb:Long=0xFF167D76)` and resilient persistence; `ThemePreferences.accentAppearance`, `setAccentEnabled`, `setAccentColor`; `deriveAccentPalette(seedArgb:Long,dark:Boolean)`; `accentOr(classic:Color)` and `accentContainerOr(classic:Color)`; Material/area/card/hero scheme. Tests: classic fallback, invalid values, light/dark and extreme color contrast.
- [x] UI agent: separate profile personalization sheet, preset swatches with accessible selection, custom #RRGGBB validation, preview and restore classic. No overlapping core files. Check draft invalid edge cases.
- [x] Screen agents: dashboard/sleep/activity, nutrition/water, secondary screens and shared components independently; theme decorative hardcoded accents via helpers; no semantic status replacements. Mark any deliberately retained colors; check stale remember/cache keys and chart distinctions.
- [ ] Integration: verify `git diff --check`, Graphify update, JDK21 QA `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug`, record SHA and actual test totals; install only exact connected QA package and verify visual/setting persistence if available. Clearly label unverified physical cases. Update project status/backlog/changelog.

Review focus: invalid hex, extreme black/white seed, classic restored after toggling, dark contrast including hero text, colors cached during live choice, status semantics. No real health data access.