# Blockly tool for Forge 1.20.1

Drag-and-drop editor that writes Java event handlers in the style of this
mod (`@Mod.EventBusSubscriber`, package `net.susu609.the8dungeon`), and
shows the existing classes of the repo as the same kind of blocks.

## Use

In IntelliJ IDEA choose the run configuration "Blockly" and press Run. The
page opens at http://localhost:8610/ with the classes of this project and works
until Stop is pressed. Blockly 13.5.1 loads from unpkg, so the first load needs
internet. Nothing here is part of the mod jar.

Without IDEA, open `index.html` as a file in Chrome or Edge and use "Open
folder". It copies the path of the mod to paste into the window that opens.
Some computers forbid pages to change folders; then use the run configuration.

1. Start it in one of these two ways.
2. Open a class from the project tree (or press Shift twice to search), or
   make one with +. Edit its blocks.
3. "Save" (Ctrl+S) writes the Java file. IDEA shows it at once; build and
   commit there.

Files edited in IDEA are taken over within a few seconds. If both sides
changed a class, Save asks first. Until it is saved, work is kept in the
browser only (`localStorage`); Export makes a JSON copy, Import reads it.
Other browsers, and the page inside claude.ai, can only read the folder: copy
the code by hand there.

A message with a translation key also needs that key in
`src/main/resources/assets/susu609/lang/en_us.json` and `vi_vn.json`.
The page warns about missing keys and class names already in use.

## Existing classes

A class opens as class > events and functions > statements; expressions
stay text. An untouched class prints exactly its source, an edited one keeps
the formatting of every block you did not change. Big classes open folded.

- Blocks from every toolbox group can go inside existing methods. They take
  `entity`, `world`, `x`, `y`, `z` from the method's event or parameters.
- Right-click a block for "Go to ..." and "Open ...".
- Changed classes are blue and new ones green, as in IDEA.
- Import also takes a pasted Java class.

## Files

- `index.html`, `workspace.js`: page, file list, toolbox, code panel.
- `blocks.js`: class, event, function and message blocks.
- `core-blocks.js`: flow, logic, math, text, time, variables, event values.
- `mc-blocks.js`: turns MCreator procedure templates into blocks and code.
- `generator.js`: the Java generator.
- `java-parse.js`: Java source to blocks. `java-blocks.js`: those blocks and
  their code.
- `events-data.js`, `events-api.js`, `mc-data.js`, `imports-data.js`:
  generated tables; do not edit by hand.
- `command-blocks.js`: commands. `own-blocks.js`: blocks of this project, kept
  in `my-blocks.json`.
- `java-api.js`: classes and methods for suggestions; generated.
- `java-complete.js`, `suggest.js`, `problems.js`, `java-colours.js`: typing
  help, checks and colours.
- `elements.js`, `idea.js`: the class list and the IDEA-like window.
- `templates.js`, `new-element.js`, `template.js`: templates of new classes;
  `node template.js list` uses them from the command line.
- `repo-index.js`, `repo-link.js`, `snapshot.js`: the link to this repo.
  `project.js`: reads and writes the project folder.
- `BlocklyServer.java`, `blockly.gradle`, `.run/Blockly.run.xml`: the run
  configuration. The server answers this computer only, and only for the mod's
  classes, its two lang files and `my-blocks.json`.
- `ide.js`, `mcp.js`, `mcp-tools.js`: only used by the IDEA plugin.

The block, parser and generator files also load in Node (`require`).

## Credits

The block definitions and templates in `mc-data.js` come from
[MCreator](https://github.com/MCreator/MCreator) by Pylo and its Forge
1.20.1 generator. MCreator is GPL-3.0 with exceptions; check its license
before distributing this folder separately.
