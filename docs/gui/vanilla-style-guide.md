# GUI Style Guide (vanilla 1.20.1)

Reference screens: `InventoryScreen`, `MerchantScreen`, `RecipeBookComponent`,
`AbstractContainerScreen`, `Button`, `CreativeModeInventoryScreen` (scroller).
Pilot: `CharacterScreen`. Other screens follow only after the pilot is approved.

## 1. Pixel grid

- 1 GUI pixel = 1 unit of `GuiGraphics`; GUI Scale multiplies it. Use integer
  coordinates only; never scale the pose by non-integers for 2D chrome.
- Slot pitch 18 (16 item + 1px border each side). Item at slot + 1.
- Container padding 7-8 px from the panel edge to the first slot/label.
- Button height 20; small buttons 20x20. Line height 9 (font) + 1-3 gap.
- Gaps between groups: 4 px; between panels: 4 px.

## 2. Colors (`CharacterTheme`)

| Role                    | Value                 | Source                                 |
|-------------------------|-----------------------|----------------------------------------|
| Panel face              | `C6C6C6`              | inventory.png                          |
| Bevel light / dark      | `FFFFFF` / `555555`   | inventory.png                          |
| Outline                 | `000000`              | inventory.png                          |
| Slot face / shadow      | `8B8B8B` / `373737`   | inventory.png                          |
| Label on panel          | `404040`, no shadow   | `AbstractContainerScreen.renderLabels` |
| Text on dark background | `FFFFFF`, with shadow | `Screen` titles                        |
| Slot hover              | `80FFFFFF` at z 300   | `renderSlotHighlight`                  |

- Accent colors only for meaning: green = gain/selected, red = loss/blocked,
  gold = cost. Never tint a whole panel.
- No gradients except the vanilla `renderBackground` dim and tooltip frame.

## 3. Components

- Panels: `CharacterTheme.panel` (cut corners, 2px bevel) or vanilla textures.
- Slots: `CharacterTheme.recessed` 18x18 + `renderItem` + `renderItemDecorations`.
- Buttons: vanilla `Button.builder` first; custom `AbstractButton` only when a
  slot/card is needed. Hover/selection switch instantly (no easing).
- Selection: check mark (`CharacterTheme.check`) + green frame; no fill.
- Scroll: mouse wheel + vanilla-like 12x15 thumb in a recessed track.
- Tooltips: `GuiGraphics.renderTooltip` (vanilla frame). Items use
  `Screen.getTooltipFromItem`, then extra lines (cost, reason).

## 4. Information hierarchy

- On screen: title, budget, icon/name, selected state. Nothing else.
- In tooltip: description, cost detail, why a choice is blocked, how to act
  (click to select/remove), warnings (reset confirmation).
- Truncate with `...` rather than wrap inside widgets.

## 5. GUI Scale checklist

- Test at scale 1, 2, 3, 4 and Auto at 854x480 and 1920x1080.
- Layout is computed in `init()` from `width/height`; nothing cached across resize.
- Scissor regions use GUI coordinates (`enableScissor`), not window pixels.
