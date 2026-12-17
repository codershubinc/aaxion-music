# Aaxion Music UI & Theming Guardrails

All UI components added or modified in `aaxion-music` **must** strictly follow the **Aaxion Obsidian Flagship Design System** defined in `ui/theme/` and `ui/designsystem/GlassComponents.kt`. Do **not** invent ad-hoc button styles, menu backgrounds, dialog shapes, or hardcoded accent colors.

---

## 1. Mandatory Theme Tokens (`ui/theme/`)

- **Background Canvas:** Always use `AaxionBg` (`#000000` AMOLED true black) or `AmoledGlassBackground`.
- **Surfaces:** `Surface1` (`#0A0D12`) for cards, `Surface2` (`#121721`) for interactive pills, icon buttons, and popup menus, `SurfaceSheetSolid` for bottom sheets.
- **Borders & Dividers:** `GlassBrushes.specularBorder(...)` and `GlassHairline`.
- **Active Accent Color:** Always read **`LocalAccentColor.current`** (or `AaxionTheme.accent`) for buttons, active toggles, sliders, chips, progress bars, and menu highlights. Artwork-extracted colors may be used **only** for ambient background auras and vinyl glow rings.

## 2. Mandatory Design System Components (`ui/designsystem/GlassComponents.kt`)

- Popup / context menus -> `GlassContextMenu(...)` + `GlassMenuDivider()`
- Icon buttons -> `GlassPillIconButton(...)`
- Primary / secondary action buttons -> `GlassButton(...)`
- Cards -> `GlassCard(...)` / `InsetGroupedGlassCard(...)`
- Dialogs / sheets -> `GlassDialog(...)` / `GlassModalBottomSheet(...)`
- Persistent toggles (such as `isQueueVisible`) must be passed synchronously before opening overlays so there is zero frame-1 state flip or unwanted exit animation.
