#!/bin/sh
# Builds the8dungeon-blockly-idea.zip: sh build.sh <page folder> <IDEA folder> <blockly.min.js> <version>
set -e
here=$(cd "$(dirname "$0")" && pwd)
page=$1 idea=$2 blockly=$3 version=$4
out=$here/build
rm -rf "$out"
mkdir -p "$out/classes/web" "$out/the8dungeon-blockly/lib"
javac -proc:none --release 17 -d "$out/classes" -cp "$idea/lib/*" $(find "$here/src" -name '*.java')
cp -r "$here/resources/." "$out/classes/"
sed -i "s/@VERSION@/$version/" "$out/classes/META-INF/plugin.xml"
# The page, without its tools for Node, and with Blockly beside it.
for f in $(grep -o 'src="[a-z-]*\.js"' "$page/index.html" | cut -d'"' -f2); do cp "$page/$f" "$out/classes/web/"; done
cp "$blockly" "$out/classes/web/blockly.min.js"
sed 's#https://unpkg.com/blockly@13.5.1/##' "$page/index.html" > "$out/classes/web/index.html"
(cd "$out/classes/web" && ls | grep -v files.txt > files.txt)
(cd "$out/classes" && jar cf "$out/the8dungeon-blockly/lib/the8dungeon-blockly.jar" .)
(cd "$out" && jar cMf "$here/the8dungeon-blockly-idea-$version.zip" the8dungeon-blockly)
