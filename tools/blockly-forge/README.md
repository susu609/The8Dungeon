# Blockly tool for Forge 1.20.1

Drag-and-drop editor that writes Java event handlers in the style of this
mod (`@Mod.EventBusSubscriber`, package `net.susu609.the8dungeon`), and
shows the existing classes of the repo as the same kind of blocks.

## Use

Open `index.html` in a browser. Blockly 13.5.1 loads from unpkg, so the
first load needs internet. Nothing here is part of the mod jar.

1. The class block is one Java file. Set its name and package.
2. Put event handlers and functions inside the class block, and action
   blocks inside those. Imports are added for you.
3. Copy or download the code and put it at the path shown above it, then
   run `./gradlew compileJava`.

Work is saved in the browser only (`localStorage`). Use Export to keep a
JSON copy; Import adds the files of such a JSON.

A message with a translation key also needs that key in
`src/main/resources/assets/susu609/lang/en_us.json` and `vi_vn.json`.
"Open folder" reads a clone of this repo and warns about missing keys and
class names already in use.

## Existing classes

"Open folder", then pick a class under "Classes" (the box also finds event
names). It opens as class > events and functions > statements; expressions
stay text. An untouched class prints exactly its source, an edited one keeps
the formatting of every block you did not change. Big classes open folded.

- Blocks from every toolbox group can go inside existing methods. They take
  `entity`, `world`, `x`, `y`, `z` from the method's event or parameters.
- Right-click a block for "Go to ..." and "Open ...".
- A dot after the file name means it differs from the repo. Unchanged classes
  are not saved in the browser. The page never writes to the repo: copy the
  code back.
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
- `repo-index.js`, `repo-link.js`, `snapshot.js`: the link to this repo.

All but `repo-link.js` and `workspace.js` also load in Node (`require`).

## Credits

The block definitions and templates in `mc-data.js` come from
[MCreator](https://github.com/MCreator/MCreator) by Pylo and its Forge
1.20.1 generator. MCreator is GPL-3.0 with exceptions; check its license
before distributing this folder separately.
