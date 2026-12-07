# GUI preview (headless screenshots)

Renders mod screens in a real Forge 1.20.1 client under
Xvfb + Mesa llvmpipe and saves PNGs, so GUI changes can be
checked without a monitor.

    sh tools/gui-preview/run.sh          # en_us (default)
    sh tools/gui-preview/run.sh vi_vn

Output: `build/gui-preview/shots/<shot>-gui<scale>.png`
(window 1920x1080, GUI scale 1..4). The client quits by itself
(~1 min after Gradle is warm).

- `gui-preview.gradle` is applied only with `-PguiPreview`; it adds
  the `guipreview` source set (never in the mod jar) and the
  `runGuiPreview` run with its own game dir `build/gui-preview/run`.
- `GuiPreview.java` lists the shots (screen + fake data + cursor).
  Add a `Shot` to cover a new screen.
- No world is loaded: container screens are wrapped so `tick()`
  (which needs `mc.player`) is not called.
