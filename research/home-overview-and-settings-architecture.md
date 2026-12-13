# Home Overview & Categorized Settings Architecture

## Background & Comparative Diagnosis

Comparing the previous single-screen workspace root (`RexWorkspace`) against [RexPocket](https://github.com/leizhiyuan/rexpocket) exposed three structural UX/UI bottlenecks in the baseline app:

1. **Fragmented Topology Discovery**: Viewing all connected servers, their sessions, tabs, and background agent states required opening four separate modal drawers (`ServersSheet`, `TabPaneSwitcher`, `AllPanesPage`, `ActivitySheet`). Cold launches without an active connection dropped into an empty terminal chrome shell.
2. **Single-Session Window Horizon**: `AppState.windows` in `rexling-jni` only carried window/tab structure for `selectedSession`. Background sessions had flat pane entries (`pane_catalog_task`) without window grouping or empty-tab visibility.
3. **Monolithic Preferences Wall**: `PreferencesSheet.kt` rendered 1,260 lines of controls on a single scrolling surface with multi-sentence explanatory subtitles under nearly every switch and radio group, increasing scan time and pushing frequently used items out of thumb reach.

## Architectural Decisions

### 1. Leaf Catalog Module in `rexling-jni` (`jni/src/catalog.rs`)

```mermaid
flowchart LR
    subgraph Before["Before (Cyclic Dependency)"]
        direction TB
        E1["engine.rs"] <-->|"program_title / activity"| A1["activity.rs"]
    end
    subgraph After["After (Acyclic Layering)"]
        direction TB
        E2["engine.rs"] --> C2["catalog.rs (leaf)"]
        A2["activity.rs"] --> C2
        E2 --> A2
        C2 --> RC["rexling_core::control & transport"]
    end
```

- Extracted `program_candidates`, `program_title`, `program_directory`, `missing_terminal`, and passive cross-session topology scanning (`catalog::scan`) into `jni/src/catalog.rs`.
- This broke the `activity <-> engine` cyclic dependency previously reported by `deslop-please` while enriching passive `session.view` snapshots with ordered `"windows"` metadata (`window`, `label`, `index`) and per-pane window bindings (`window`, `windowLabel`, `windowIndex`).
- Because `catalog::scan` uses passive `session.attach_all` + `session.view` + `terminal(..., "process"/"title")` calls, the Home overview renders live tabs across every connected host and background session without claiming PTY ownership (`session.own_block`) or resizing desktop terminals.

### 2. Two-Keyline Home Overview (`HomeScreen.kt` & `HomeCatalog.kt`)

- **Keyline Grid**: Leading marks (`ServerGlyph`, session labels, `ProgramStack` tiles) align on `16dp`; all primary titles, inline Tailnet/port-forward telemetry chips, error retry banners, and card hairlines align on `64dp`.
- **Presentation-Only Offline Cache (`HomeTopologyCache`)**: Extends the `WorkspacePresentation` invariant to the multi-host tree. Disconnected or reconnecting servers display last-known session and tab chrome marked `cached`, never fabricating live control, working shaders, or unread alerts.
- **Rexling Visual Craft Preserved on Home**: Tab rows render `ProgramStack` vector/skeuomorphic tiles with shared zero-allocation `RainbowMarquee` shaders on working panes, tail-preserving `MonoUi` working directories (`~/…/app/rexling`), and inline Tailnet route badges (`Direct`, `Peer relay`, `DERP · <REGION>`) derived from `NetworkSettings.status` peer state.
- **Frosted Thumb-Zone Dock**: Bottom-left `Settings` circle (`56dp`), bottom-right `Omnisearch + Host Filter` pill (`All` / `Online` / `Selected`) paired with an `Eye` button (single-tap filters active/unread tabs in-place; long-press opens `ActivitySheet` for full history and `Mark seen`).

### 3. Paginated, Searchable Settings Hub (`PreferencesSheet.kt`)

- Replaced the single scroll wall with grouped category cards (`General`, `Remote hosts`, `Appearance`, `Terminal & layout`, `Keyboard & shortcuts`, `Network`, `SSH keys`, `Port forwarding`, `About`) and concise trailing state summaries.
- Removed redundant secondary prose subtitles so layout grouping and trailing values communicate state directly.
- Added a bottom thumb-zone `Search settings…` pill indexing all nested toggles and sub-drawers in English and Chinese.

### 4. Lossless Terminal Panel Integration (`MainActivity.kt` & `AppOverlays.kt`)

- Shared modal state (`SettingsNav` stack, `ServersSheet`, `ServerEditor`, `QrScannerDialog`, `PortForwardSheet`, `NetworkSheet`, `ActivitySheet`, session dialogs) lives in `AppOverlayController` (`AppOverlays.kt`), avoiding state duplication across `AppRoute.HOME` and `AppRoute.PANEL`.
- Tapping any tab on Home transitions into `RexWorkspace` with 100% of existing panel logic preserved (floating tab bar, `TabStackFan`, docked `TabRail`, multi-pane split layout, floating pane dock, three-segment keyboard toolbar, `NeovimShortcutWheel`, predictive echo, and undo close), while keeping a one-tap `<` Back button and system Back handler to return to Home without dropping live WebSocket streams.
