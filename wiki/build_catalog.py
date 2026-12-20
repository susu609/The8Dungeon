#!/usr/bin/env python3
"""Build a portable Wiki catalog from the checked-out game's source and assets."""
from __future__ import annotations

import argparse
import base64
import json
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = Path("src/main/java/net/susu609/the8dungeon")
MAIN = Path("src/main/resources/assets/susu609")
GENERATED = Path("src/generated/resources/assets/susu609")
REPO = "https://github.com/susu609/The8Dungeon"


def read(path: Path) -> str:
    return (ROOT / path).read_text(encoding="utf-8")


def read_json(path: Path) -> dict:
    return json.loads(read(path))


def clean_java(source: str) -> str:
    return re.sub(r"/\*.*?\*/|//[^\n]*", "", source, flags=re.S)


def enum_constants(source: str) -> str:
    return re.search(
        r"\benum\s+\w+\s*\{(.*?);", clean_java(source), re.S
    ).group(1)


def required(matches, label: str):
    if not matches:
        raise SystemExit(f"No {label} found. Check the source format.")
    return matches


def title(id_: str) -> str:
    return id_.replace("_", " ").title()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-ref", help="Source commit SHA; defaults to Git HEAD.")
    parser.add_argument("--entity-icons", type=Path, default=Path("wiki/entity-icons"),
                        help="Directory containing rendered entity PNGs, relative to repo root or absolute.")
    parser.add_argument("--require-entity-icons", action="store_true",
                        help="Fail if any RoomMob or Jammed Chest sprite is missing.")
    args = parser.parse_args()
    ref = args.source_ref or subprocess.check_output(
        ["git", "rev-parse", "HEAD"], cwd=ROOT, text=True
    ).strip()
    if not re.fullmatch(r"[0-9a-f]{40}", ref):
        raise SystemExit("The source ref must be a full 40-character commit SHA.")

    lang = read_json(MAIN / "lang/en_us.json")
    rune_lang = read_json(GENERATED / "lang_fragments/rune_en_us.json")
    assets: dict[str, str] = {}
    entries: list[dict] = []

    def image(path: Path, key: str) -> str:
        if key not in assets:
            data = (ROOT / path).read_bytes()
            if not data.startswith(b"\x89PNG\r\n\x1a\n"):
                raise SystemExit(f"Expected PNG image: {path}")
            assets[key] = "data:image/png;base64," + base64.b64encode(data).decode("ascii")
        return key

    def entity_icon(id_: str, *, required_icon: bool = False) -> dict:
        path = args.entity_icons / f"{id_}.png"
        if (ROOT / path).is_file():
            return {"icon": image(path, f"entity-{id_}")}
        if args.require_entity_icons and required_icon:
            raise SystemExit(f"Missing rendered entity icon: {path}")
        return {}

    def add(category, id_, name, detail, source, **extra):
        entries.append({
            "id": f"{category}:{id_}", "category": category, "name": name,
            "detail": detail, "source": str(source), **extra
        })

    logo = image(MAIN / "textures/gui/title/mod_title.png", "logo")
    rune_path = JAVA / "rune/RuneRegistry.java"
    rune_code = clean_java(read(rune_path))
    rune_defs = required(re.findall(r'register\s*\(\s*"([a-z0-9_]+)"\s*,\s*r\s*->\s*r\s*\.name\s*\(\s*"([^"]+)"\s*\)', rune_code), "Rune registrations")
    all_rune_ids = re.findall(r'register\s*\(\s*"([a-z0-9_]+)"', rune_code)
    if [id_ for id_, _ in rune_defs] != all_rune_ids:
        raise SystemExit("Unrecognized Rune declaration. Update the extractor.")
    expected_lang = {f"rune.susu609.{id_}" for id_, _ in rune_defs}
    if set(rune_lang) != expected_lang:
        raise SystemExit("Rune registry and generated language fragment differ. Run datagen.")
    for id_, name in rune_defs:
        model_path = GENERATED / f"models/item/rune/{id_}.json"
        model = read_json(model_path)
        halo = model["children"]["halo"]["textures"]["halo"].split(":", 1)[1]
        core = model["children"]["core"]["textures"]["layer0"].split(":", 1)[1]
        group = title(halo.rsplit("/", 1)[1])
        core_key = image(GENERATED / f"textures/{core}.png", f"rune-{id_}")
        halo_key = image(GENERATED / f"textures/{halo}.png", f"halo-{group.lower()}")
        add("runes", id_, rune_lang[f"rune.susu609.{id_}"], f"{group} Rune",
            rune_path, group=group, icon=core_key, halo=halo_key)

    roles_path = JAVA / "dungeon/DungeonLayout.java"
    roles = required(re.search(r"enum\s+Role\s*\{([^}]+)\}", clean_java(read(roles_path))).group(1).split(","), "room roles")
    for role in roles:
        id_ = role.strip().lower()
        add("dungeon", id_, f"{title(id_)} Room", "Dungeon room role", roles_path)
    preset_path = JAVA / "dungeon/RoomPreset.java"
    for id_, x, z in required(re.findall(r"\b(R\d+X\d+)\s*\(\s*(\d+)\s*,\s*(\d+)\s*\)", enum_constants(read(preset_path))), "room presets"):
        add("dungeon", id_.lower(), f"{x} × {z} Room", "Room size · blocks including walls", preset_path)

    mob_path = JAVA / "dungeon/RoomMob.java"
    mob_code = enum_constants(read(mob_path))
    mobs = required(re.findall(r"(?m)^\s*([A-Z][A-Z0-9_]+)\s*\(", mob_code), "room mobs")
    pool_path = JAVA / "dungeon/MobPool.java"
    pools = enum_constants(read(pool_path))
    elite = set(re.findall(r"Role\.ELITE\s*,\s*\d+\s*,\s*(\w+)", pools))
    bosses = set(re.findall(r"Role\.BOSS\s*,\s*\d+\s*,\s*(\w+)", pools))
    for mob in mobs:
        id_ = mob.lower()
        name = lang.get(f"entity.susu609.{id_}", "Small Spider" if id_ == "spider_small" else title(id_))
        group = "Boss" if mob in bosses else "Elite" if mob in elite else "Room enemy"
        add("enemies", id_, name, group, mob_path, group=group, **entity_icon(id_, required_icon=True))

    class_path = JAVA / "character/CharacterClass.java"
    for id_, bonus in required(re.findall(r'\b[A-Z_]+\s*\(\s*"([a-z_]+)"\s*,\s*(-?\d+)\s*\)', enum_constants(read(class_path))), "classes"):
        key = f"class.susu609.{id_}"
        add("character", id_, lang.get(key, title(id_)), lang.get(key + ".desc", f"Creation bonus: {bonus}"), class_path, group="Class")
    trait_path = JAVA / "character/CharacterTrait.java"
    for id_, cost in required(re.findall(r'\b[A-Z_]+\s*\(\s*"([a-z_]+)"\s*,\s*(-?\d+)\s*,', enum_constants(read(trait_path))), "traits"):
        key = f"trait.susu609.{id_}"
        add("character", id_, lang.get(key, title(id_)), f"{lang.get(key+'.desc', 'Trait')}  ·  {cost} CP", trait_path, group="Trait")
    stat_path = JAVA / "init/ModAttributesRegistry.java"
    for abbr, id_ in required(re.findall(r'\b([A-Z]+)\s*=\s*registerStat\("([a-z_]+)"\)', read(stat_path)), "primary stats"):
        add("character", id_, title(id_), f"{abbr} · Primary attribute", stat_path, group="Stat")

    item_path = JAVA / "init/ModItemsRegistry.java"
    for id_ in required(re.findall(r'ITEMS\.register\s*\(\s*"([a-z_]+)"', clean_java(read(item_path))), "mod items"):
        name = lang.get(f"item.susu609.{id_}", lang.get(f"block.susu609.{id_}", title(id_)))
        extra = {}
        if id_ == "torch_off":
            extra["icon"] = image(MAIN / "textures/block/torch_off.png", "torch-off")
        add("items", id_, name, "Registered mod item", item_path, group="Mod item", **extra)
    starter_path = JAVA / "character/StarterItem.java"
    for id_, count, cost in required(re.findall(r'\b[A-Z_]+\s*\(\s*"([a-z_]+)"\s*,\s*Items\.[A-Z_]+\s*,\s*(\d+)\s*,\s*(\d+)\s*\)', enum_constants(read(starter_path))), "starter items"):
        add("items", f"starter-{id_}", title(id_), f"Starter selection · ×{count} · {cost} CP", starter_path, group="Starter item")

    event_path = JAVA / "dungeon/EventType.java"
    for id_, weight in required(re.findall(r'\b([A-Z_]+)\s*\(\s*ModEntitiesRegistry\.[A-Z_]+\s*,\s*(\d+)\s*\)', enum_constants(read(event_path))), "events"):
        add("events", id_.lower(), title(id_), f"Dungeon event · selection weight {weight}", event_path,
            **entity_icon(id_.lower(), required_icon=id_ == "JAMMED_CHEST"))

    effect_path = JAVA / "init/ModMobEffectsRegistry.java"
    for id_ in required(re.findall(r'EFFECTS\.register\s*\(\s*"([a-z_]+)"', clean_java(read(effect_path))), "status effects"):
        add("effects", id_, lang.get(f"effect.susu609.{id_}", title(id_)), "Registered status effect", effect_path)

    if len({entry["id"] for entry in entries}) != len(entries):
        raise SystemExit("Duplicate catalog IDs.")
    gradle = read(Path("build.gradle"))
    version = re.search(r'(?m)^\s*version\s*=\s*["\']([^"\']+)["\']', gradle).group(1)
    mc, forge = re.search(r'(?m)^\s*version\s*=\s*"([\d.]+)-([\d.]+)"', gradle).groups()
    data = dict(sourceRef=ref, repo=REPO, version=version, minecraft=mc, forge=forge, logo=logo, assets=assets, entries=entries)
    target = ROOT / "wiki/catalog.js"
    target.write_text("/* Generated by build_catalog.py. Do not edit by hand. */\nwindow.WIKI_DATA = " + json.dumps(data, ensure_ascii=False, separators=(",", ":")) + ";\n", encoding="utf-8")
    print(f"Wrote {target.relative_to(ROOT)}: {len(entries)} entries, {len(assets)} embedded game textures.")


if __name__ == "__main__":
    main()
