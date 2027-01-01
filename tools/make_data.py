#!/usr/bin/env python3
"""Writes the models, texts, loot, recipes and world generation files of every version of the game.

Usage: python3 tools/make_data.py            (from anywhere)
       python3 tools/make_data.py --check    only looks whether what is there fits together

Everything is described once, down below. The small functions at the top know how each version wants to have it written.
What make_textures.py draws in three dimensions is not touched here, see BY_HAND.
"""
import json
import pathlib
import re
import shutil
import struct
import sys
import zipfile

from texts import BOOKS, LANGUAGES, SONGS

ROOT = pathlib.Path(__file__).resolve().parent.parent
M = "tilldeath"
SHARED = ROOT / f"shared/src/main/resources/assets/{M}"
LINES = {"1.20.1": 20, "1.21.1": 21, "26.x": 26}
BY_HAND = re.compile(r"block/(organ|organ_pipe_\w+|candelabra|mourning_altar|prize_rose|prize_rose_cut|potting_table|flower_stall|neon_tube|neon_tube_lit|turntable)\.json|item/wither_rose_crown\.json")
FLOWERS = {"ghost_orchid": "cyan_dye", "bat_flower": "black_dye", "bleeding_heart": "pink_dye", "spider_lily": "red_dye"}
# What is in a stew made of them, and for how many seconds. The same as in Content.
STEWS = {"ghost_orchid": ("glowing", 10), "bat_flower": ("night_vision", 15), "bleeding_heart": ("regeneration", 7), "spider_lily": ("poison", 8)}
V = 26  # the version being written right now
OUT = ROOT


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent="\t", ensure_ascii=False) + "\n")


def mc(name):
    return name if ":" in name else "minecraft:" + name


def ours(name):
    return f"{M}:{name}"


# ---- Models. All versions read the same ones: old ones pass by items/, new ones by what they have no use for.


def asset(path, value):
    write(SHARED / (path + ".json"), value)


def item_file(name, model):
    asset(f"items/{name}", {"model": {"type": "minecraft:model", "model": model}})


def flat(name, parent="minecraft:item/generated", folder="item", **rest):
    asset(f"models/item/{name}", {"parent": parent, "textures": {"layer0": ours(f"{folder}/{name}")}, **rest})
    item_file(name, ours(f"item/{name}"))


def block_item(name, model=None):
    asset(f"models/item/{name}", {"parent": model or ours(f"block/{name}")})
    item_file(name, model or ours(f"block/{name}"))


def cube(name):
    asset(f"models/block/{name}", {"parent": "minecraft:block/cube_all", "textures": {"all": ours(f"block/{name}")}})
    whole(name)


def whole(name):
    """One model, whatever state it is in."""
    asset(f"blockstates/{name}", {"variants": {"": {"model": ours(f"block/{name}")}}})
    block_item(name)


def turned(model, x=0, y=0):
    out = {"model": model}
    if x:
        out["x"] = x
    if y:
        out["y"] = y
    if x or y:
        out["uvlock"] = True
    return out


def stairs_and_slab(kind, of):
    texture = ours(f"block/{of}")
    sides = {"bottom": texture, "top": texture, "side": texture}
    for suffix, parent in {"_stairs": "stairs", "_stairs_inner": "inner_stairs", "_stairs_outer": "outer_stairs", "_slab": "slab", "_slab_top": "slab_top"}.items():
        asset(f"models/block/{kind}{suffix}", {"parent": f"minecraft:block/{parent}", "textures": sides})
    stairs = ours(f"block/{kind}_stairs")
    variants = {}
    for facing, y in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
        for half, x in {"bottom": 0, "top": 180}.items():
            low = half == "bottom"
            variants[f"facing={facing},half={half},shape=straight"] = turned(stairs, x, y)
            for shape in ("inner", "outer"):
                variants[f"facing={facing},half={half},shape={shape}_right"] = turned(f"{stairs}_{shape}", x, y if low else (y + 90) % 360)
                variants[f"facing={facing},half={half},shape={shape}_left"] = turned(f"{stairs}_{shape}", x, (y + 270) % 360 if low else y)
    asset(f"blockstates/{kind}_stairs", {"variants": variants})
    asset(f"blockstates/{kind}_slab", {"variants": {
        "type=bottom": {"model": ours(f"block/{kind}_slab")}, "type=top": {"model": ours(f"block/{kind}_slab_top")}, "type=double": {"model": ours(f"block/{of}")},
    }})
    block_item(f"{kind}_stairs")
    block_item(f"{kind}_slab")


def wall(name, of):
    texture = {"wall": ours(f"block/{of}")}
    for part, parent in {"post": "template_wall_post", "side": "template_wall_side", "side_tall": "template_wall_side_tall", "inventory": "wall_inventory"}.items():
        asset(f"models/block/{name}_{part}", {"parent": f"minecraft:block/{parent}", "textures": texture})
    parts = [{"when": {"up": "true"}, "apply": {"model": ours(f"block/{name}_post")}}]
    for height, part in {"low": "side", "tall": "side_tall"}.items():
        for way, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
            parts.append({"when": {way: height}, "apply": turned(ours(f"block/{name}_{part}"), 0, y) | {"uvlock": True}})
    asset(f"blockstates/{name}", {"multipart": parts})
    block_item(name, ours(f"block/{name}_inventory"))


WAYS = {"north": 0, "east": 90, "south": 180, "west": 270}


def facing(model, y, **rest):
    return {"model": ours(f"block/{model}"), **rest} | ({"y": y} if y else {})


def face(texture, *uv, **rest):
    return {"uv": list(uv), "texture": texture, **rest}


def club():
    """All that glows in the dark, and the curtain in front of it"""
    full = (0, 0, 16, 16)
    asset("models/block/dance_floor_glowing", {"parent": "minecraft:block/block", "textures": {"particle": "#top", "side": ours("block/dance_floor_side"), "bottom": ours("block/dance_floor_bottom")}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {way: face("#side", *full, cullface=way) for way in WAYS} | {"down": face("#bottom", *full, cullface="down")}},
        {"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, "light_emission": 15, "faces": {"up": face("#top", *full, cullface="up")}}]})
    for hue in range(4):
        asset(f"models/block/dance_floor_{hue}", {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": ours(f"block/dance_floor_{hue}"), "side": ours("block/dance_floor_side"), "bottom": ours("block/dance_floor_bottom")}})
        asset(f"models/block/dance_floor_{hue}_lit", {"parent": ours("block/dance_floor_glowing"), "textures": {"top": ours(f"block/dance_floor_{hue}_lit")}})
    asset("models/block/dance_floor_hot", {"parent": ours("block/dance_floor_glowing"), "textures": {"top": ours("block/dance_floor_hot")}})
    asset("blockstates/dance_floor", {"variants": {
        f"hue={hue},light={light}": {"model": ours("block/dance_floor_" + look.format(hue))} for hue in range(4) for light, look in {"off": "{}", "stepped": "{}_lit", "on": "{}_lit", "flare": "hot", "hot": "hot"}.items()}})
    block_item("dance_floor", ours("block/dance_floor_0_lit"))

    along = {"x": {"x": 90, "y": 90}, "y": {}, "z": {"x": 90}}
    asset("blockstates/neon_tube", {"variants": {f"axis={axis},lit={lit}": {"model": ours("block/neon_tube" + end), **turn} for axis, turn in along.items() for lit, end in {"false": "", "true": "_lit"}.items()}})
    block_item("neon_tube", ours("block/neon_tube_lit"))

    signs = {}
    for motif in ("moon", "heart", "bat", "boot"):
        for lit, end in {"false": "", "true": "_lit"}.items():
            name = f"neon_sign_{motif}"
            shine = {"shade": False, "light_emission": 15} if end else {}
            # The tube stands away from the wall a little, and the wall gets some of the light.
            asset(f"models/block/{name}{end}", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False, "textures": {"particle": ours(f"block/{name}{end}"), "tube": ours(f"block/{name}{end}"), "wall": ours(f"block/{name}_back{end}")}, "elements": [
                {"from": [0, 0, 15.9], "to": [16, 16, 15.9], **shine, "faces": {"north": face("#wall", *full)}},
                {"from": [0, 0, 14.8], "to": [16, 16, 15.2], **shine, "faces": {"north": face("#tube", *full), "south": face("#tube", 16, 0, 0, 16)}}]})
            for way, y in WAYS.items():
                signs[f"facing={way},lit={lit},motif={motif}"] = facing(name + end, y)
    asset("blockstates/neon_sign", {"variants": signs})
    asset("models/item/neon_sign", {"parent": "minecraft:item/generated", "textures": {"layer0": ours("block/neon_sign_moon_lit")}})
    item_file("neon_sign", ours("item/neon_sign"))

    # Where the cloth comes forward: the same columns of the picture on both sides
    folds = ((1, 5), (6, 11), (12, 15))
    def cloth(texture, rail):
        ends = {"up": face("#cloth", 0, 0, 16, 2)} if rail else {}
        parts = [{"from": [0, 0, 7], "to": [16, 16, 9], "faces": {"north": face("#cloth", *full), "south": face("#cloth", *full), "west": face("#cloth", 0, 0, 2, 16), "east": face("#cloth", 14, 0, 16, 16), "down": face("#cloth", 0, 14, 16, 16), **ends}}]
        for a, b in folds:
            for side, lo, hi, near, far in (("north", 16 - b, 16 - a, 6, 7), ("south", a, b, 9, 10)):
                first, last = ((b - 1, b), (a, a + 1)) if side == "north" else ((a, a + 1), (b - 1, b))
                parts.append({"from": [lo, 0, near], "to": [hi, 16, far], "faces": {
                    side: face("#cloth", a, 0, b, 16), "west": face("#cloth", first[0], 0, first[1], 16), "east": face("#cloth", last[0], 0, last[1], 16), "down": face("#cloth", a, 15, b, 16), **({"up": face("#cloth", a, 0, b, 1)} if rail else {})}})
        return {"parent": "minecraft:block/block", "textures": {"particle": ours("block/velvet_curtain"), "cloth": texture}, "elements": parts}

    asset("models/block/velvet_curtain", cloth(ours("block/velvet_curtain"), False))
    asset("models/block/velvet_curtain_top", cloth(ours("block/velvet_curtain_top"), True))
    drawn = ours("block/velvet_curtain_drawn")
    asset("models/block/velvet_curtain_drawn", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {"particle": drawn, "cloth": drawn}, "elements": [
        {"from": [0, 14, 6], "to": [16, 16, 10], "faces": {way: face("#cloth", *((0, 0, 16, 2) if way in ("north", "south") else (6, 0, 10, 2))) for way in WAYS} | {"up": face("#cloth", 0, 0, 16, 2), "down": face("#cloth", 0, 3, 16, 5)}},
        *({"from": [0, 0, z], "to": [16, 14, z], "faces": {"north": face("#cloth", 0, 2, 16, 16), "south": face("#cloth", 0, 2, 16, 16)}} for z in (6.6, 9.4))]})
    asset("models/block/velvet_curtain_gone", {"textures": {"particle": ours("block/velvet_curtain")}})
    looks = {("false", "false"): "", ("false", "true"): "_top", ("true", "true"): "_drawn", ("true", "false"): "_gone"}
    asset("blockstates/velvet_curtain", {"variants": {f"facing={way},open={open_},top={top}": facing("velvet_curtain" + look, y) for way, y in WAYS.items() for (open_, top), look in looks.items()}})
    block_item("velvet_curtain", ours("block/velvet_curtain_top"))

    for end in ("", "_on"):
        asset(f"models/block/speaker{end}", {"parent": "minecraft:block/orientable", "textures": {"front": ours(f"block/speaker_front{end}"), "side": ours("block/speaker_side"), "top": ours("block/speaker_top")}})
    asset("blockstates/speaker", {"variants": {f"facing={way},powered={on}": facing("speaker" + end, y) for way, y in WAYS.items() for on, end in {"false": "", "true": "_on"}.items()}})
    block_item("speaker")


def models():
    for folder in ("blockstates", "models", "items", "lang"):
        for path in sorted((SHARED / folder).rglob("*")):
            if path.is_file() and not BY_HAND.fullmatch(f"{path.parent.name}/{path.name}"):
                path.unlink()
    for name in ("mourning_bricks", "cracked_mourning_bricks", "chiseled_mourning_bricks", "mourning_tiles", "rose_glass", "vesper_glass", "wrought_iron", "greenhouse_glass"):
        cube(name)
    asset("models/block/greenhouse_glass_plain", {"parent": "minecraft:block/cube_all", "textures": {"all": ours("block/greenhouse_glass_plain")}})
    asset("blockstates/greenhouse_glass", {"variants": {"": [{"model": ours("block/greenhouse_glass_plain"), "weight": 5}, {"model": ours("block/greenhouse_glass")}]}})
    stairs_and_slab("mourning_brick", "mourning_bricks")
    stairs_and_slab("wrought_iron", "wrought_iron")
    wall("mourning_brick_wall", "mourning_bricks")

    pillar = {"end": ours("block/mourning_pillar_top"), "side": ours("block/mourning_pillar")}
    asset("models/block/mourning_pillar", {"parent": "minecraft:block/cube_column", "textures": pillar})
    asset("models/block/mourning_pillar_horizontal", {"parent": "minecraft:block/cube_column_horizontal", "textures": pillar})
    lying = ours("block/mourning_pillar_horizontal")
    asset("blockstates/mourning_pillar", {"variants": {"axis=x": {"model": lying, "x": 90, "y": 90}, "axis=y": {"model": ours("block/mourning_pillar")}, "axis=z": {"model": lying, "x": 90}}})
    block_item("mourning_pillar")

    whole("candelabra")
    whole("mourning_altar")
    for name in ("organ", "potting_table", "flower_stall", "turntable"):
        asset(f"blockstates/{name}", {"variants": {f"facing={way}": facing(name, y) for way, y in WAYS.items()}})
        block_item(name)
    asset("blockstates/prize_rose", {"variants": {"cut=false": {"model": ours("block/prize_rose")}, "cut=true": {"model": ours("block/prize_rose_cut")}}})
    block_item("prize_rose")
    for name in FLOWERS:
        for model, parent, slot in ((name, "cross", "cross"), (f"potted_{name}", "flower_pot_cross", "plant")):
            asset(f"models/block/{model}", {"parent": f"minecraft:block/{parent}", "render_type": "minecraft:cutout", "textures": {slot: ours(f"block/{name}")}})
            asset(f"blockstates/{model}", {"variants": {"": {"model": ours(f"block/{model}")}}})
        flat(name, folder="block")
    for look in ("sprout", "bloom", "wilted", "tame"):
        asset(f"models/block/creeping_rose_{look}", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": ours(f"block/creeping_rose_{look}")}})
    asset("blockstates/creeping_rose", {"variants": {
        f"age={age},tame={tame}": {"model": ours(f"block/creeping_rose_{'tame' if age == 'bloom' and tame == 'true' else age}")} for age in ("sprout", "bloom", "wilted") for tame in ("false", "true")}})
    parts = {(True, True): "single", (True, False): "foot", (False, False): "middle", (False, True): "top"}
    word = lambda is_so: "true" if is_so else "false"
    asset("blockstates/organ_pipe", {"variants": {
        f"foot={word(foot)},sounding={word(sounding)},top={word(top)}": {"model": ours(f"block/organ_pipe_{part}" + ("_sounding" if sounding else ""))}
        for (foot, top), part in parts.items() for sounding in (False, True)}})
    block_item("organ_pipe", ours("block/organ_pipe_single"))
    club()

    for name in ("widows_ring", "wedding_band", "funeral_invitation", "letter_of_complaint", "widow_spawn_egg", "organist_spawn_egg", "florist_spawn_egg", "platform_boots", "phone_number", "club_flyer", "nightshade_spawn_egg", *(f"music_disc_{song}" for song in SONGS)):
        flat(name)
    flat("lace_parasol", "minecraft:item/handheld")
    # Taller than whoever carries it
    held = {"rotation": [0, -90, 55], "translation": [0, 6.5, 0.5], "scale": [1.4, 1.4, 0.85]}
    seen = {"rotation": [0, -90, 25], "translation": [1.13, 4.2, 1.13], "scale": [0.95, 0.95, 0.68]}
    mirrored = lambda one: one | {"rotation": [0, 90, -one["rotation"][2]]}
    for name in ("widows_scythe", "florists_shears"):
        flat(name, "minecraft:item/handheld", display={
            "thirdperson_righthand": held, "thirdperson_lefthand": mirrored(held), "firstperson_righthand": seen, "firstperson_lefthand": mirrored(seen)})
    item_file("wither_rose_crown", ours("item/wither_rose_crown"))
    flat("nightshades_sickle", "minecraft:item/handheld")

    # Older versions look for the picture of what is worn by its name.
    write(ROOT / f"26.x/common/src/client/resources/assets/{M}/equipment/platform.json", {"layers": {who: [{"texture": ours("platform")}] for who in ("humanoid", "humanoid_baby")}})

    for code, texts in LANGUAGES.items():
        asset(f"lang/{code}", texts)


# ---- Loot


def when(kind, **rest):
    return {("type" if V == 26 else "condition"): mc(kind), **rest}


def does(kind, **rest):
    return {("type" if V == 26 else "function"): mc(kind), **rest}


def between(lo, hi):
    return {"type": "minecraft:uniform", "min": lo, "max": hi}


def conditions(node, terms):
    if terms:
        node |= {"condition": terms[0] if len(terms) == 1 else when("all_of", terms=terms)} if V == 26 else {"conditions": terms}
    return node


def functions(node, steps):
    if steps:
        node |= {"modifier" if V == 26 else "functions": steps}
    return node


def item(name, lo=1, hi=None, weight=1, terms=(), steps=()):
    node = {"type": "minecraft:item", "name": mc(name)}
    if weight != 1:
        node["weight"] = weight
    count = [does("set_count", count=lo if hi is None or hi == lo else between(lo, hi))] if (lo, hi) not in ((1, None), (1, 1)) else []
    return functions(conditions(node, list(terms)), count + list(steps))


def nothing(weight):
    return {"type": "minecraft:empty", "weight": weight}


def worn(lo, hi):
    return does("set_damage", damage=between(lo, hi))


def enchanted(levels):
    rest = {"treasure": True} if V == 20 else {"options": "#minecraft:on_random_loot"}
    return does("enchant_with_levels", levels=between(*levels), **rest)


def disc(song, weight=1):
    return item(ours(f"music_disc_{song}"), weight=weight)


def book(name, weight=1):
    title, author, pages = BOOKS[name]
    pages = [{"translate": f"book.{M}.{name}.{i}"} for i in range(1, len(pages) + 1)]
    called = {"translate": f"book.{M}.{name}", "italic": False}
    as_text = lambda value: json.dumps(value, separators=(",", ":"))
    content = {"title": title, "author": author, "generation": 0}
    if V == 26:
        step = does("set_components", components={"minecraft:custom_name": called, "minecraft:written_book_content": content | {"pages": pages}})
    elif V == 21:
        step = does("set_components", components={"minecraft:custom_name": as_text(called), "minecraft:written_book_content": content | {"pages": [as_text(p) for p in pages]}})
    else:
        step = does("set_nbt", tag=json.dumps(content | {"pages": [as_text(p) for p in pages], "display": {"Name": as_text(called)}}, ensure_ascii=False))
    return item("written_book", weight=weight, steps=[step])


def pool(*entries, rolls=1, terms=()):
    return conditions({"rolls": rolls if isinstance(rolls, (int, float)) else between(*rolls), "entries": list(entries)}, list(terms))


def loot(path, kind, *pools):
    value = {"type": mc(kind)}
    if pools:
        value["pools"] = list(pools)
    value["random_sequence"] = ours(path)
    write(OUT / f"data/{M}/{'loot_tables' if V == 20 else 'loot_table'}/{path}.json", value)


def more():
    count = between(0, 1)
    return does("looting_enchant", count=count) if V == 20 else does("enchanted_count_increase", count=count, enchantment="minecraft:looting")


ROCKS = ("mourning_bricks", "cracked_mourning_bricks", "chiseled_mourning_bricks", "mourning_pillar", "mourning_tiles", "mourning_brick_stairs", "mourning_brick_wall")
IRON = ("wrought_iron", "wrought_iron_stairs")
GLASS = ("rose_glass", "vesper_glass", "greenhouse_glass")
CLUB = ("dance_floor", "neon_tube", "neon_sign", "velvet_curtain", "speaker", "turntable")


def block_loot():
    # Glass as well: whoever paid for a rose window may move it.
    for name in (*ROCKS, *IRON, *GLASS, *FLOWERS, "candelabra", "organ", "organ_pipe", "mourning_altar", "prize_rose", "potting_table", "flower_stall", *CLUB):
        loot(f"blocks/{name}", "block", pool(item(ours(name)), terms=[when("survives_explosion")]))
    for name in FLOWERS:
        loot(f"blocks/potted_{name}", "block", *(pool(item(one), terms=[when("survives_explosion")]) for one in ("flower_pot", ours(name))))
    for slab in ("mourning_brick_slab", "wrought_iron_slab"):
        slab_loot(slab)


def slab_loot(slab):
    double = when("match_block", blocks=ours(slab), state={"type": "double"}) if V == 26 else when("block_state_property", block=ours(slab), properties={"type": "double"})
    loot(f"blocks/{slab}", "block", pool(item(ours(slab), steps=[conditions(does("set_count", count=2), [double]), does("explosion_decay")])))


def creature_loot():
    loot("entities/widow", "entity",
         pool(item(ours("widows_ring"))), pool(item(ours("widows_scythe"))), pool(item("wither_rose", 2, 4, steps=[more()])),
         pool(disc("requiem"), disc("dirge"), disc("toccata"), disc("nocturne")),
         pool(item("gold_ingot", 4, 9, 4), item("diamond", 2, 4, 2), item("ender_pearl", 2, 5, 3), rolls=2))
    loot("entities/organist", "entity")
    loot("entities/florist", "entity")
    # She does not die of it, so this is what she leaves lying around when she has had enough.
    loot("gameplay/florist_yields", "chest",
         pool(item(ours("florists_shears"))), pool(item("wither_rose", 4, 8)), pool(disc("deadheading", 2), disc("potpourri")),
         pool(*(item(ours(name), 2, 5) for name in FLOWERS), rolls=2),
         pool(item("emerald", 4, 9, 4), item("diamond", 2, 4, 2), item("gold_ingot", 4, 9, 3), rolls=2))
    loot("entities/nightshade", "entity")
    # One for each hand
    sickle = ours("nightshades_sickle")
    loot("gameplay/nightshade_yields", "chest",
         pool(item(sickle)), pool(item(sickle)), pool(item(ours("platform_boots"))), pool(disc("curfew", 2), disc("belladonna")), pool(item(ours("club_flyer"), 1, 2)),
         pool(item(ours("dance_floor"), 8, 16, 3), item(ours("neon_tube"), 3, 6, 3), item(ours("neon_sign"), 1, 2, 2), item(ours("velvet_curtain"), 6, 12, 2), item(ours("speaker"), 1, 2, 2), rolls=2),
         pool(item("emerald", 4, 9, 4), item("diamond", 2, 4, 2), item("gold_ingot", 4, 9, 3), rolls=2))
    # She has come a long way for it, and has not brought another pair of boots.
    loot("gameplay/nightshade_rematch", "chest",
         pool(item(ours("club_flyer")), disc("curfew"), disc("belladonna"), item("name_tag")),
         pool(item("emerald", 3, 7, 4), item("diamond", 1, 3, 2), item("gold_ingot", 3, 7, 3), rolls=2))


def chests():
    letter = ours("funeral_invitation")
    # The Organist's own room, up in the tower. The diary says how to stop her.
    loot("chests/cathedral_study", "chest", pool(book("diary")), pool(
        item("book", 1, 3, 8), item("paper", 2, 7, 8), item("candle", 1, 4, 7), item("black_candle", 1, 3, 5), item("ink_sac", 1, 4, 6), item("feather", 1, 4, 6), item("amethyst_shard", 1, 4, 6),
        item("wither_rose", 1, 2, 4), item("honey_bottle", 1, 2, 3), item("clock", weight=2), rolls=(4, 7)),
        pool(item("book", steps=[enchanted((15, 30))]), nothing(1)),
        pool(disc("vesper", 3), disc("nocturne", 2), disc("dirge", 2), nothing(4)))
    # Whatever the guests left behind, and whatever the wedding left over
    loot("chests/cathedral_vestry", "chest", pool(
        item("candle", 2, 6, 8), item("red_carpet", 2, 6, 4), item("black_wool", 1, 4, 5), item("gold_nugget", 5, 16, 7), item("gold_ingot", 2, 6, 6), item("cake", weight=3), item("bread", 2, 5, 5),
        item("honey_bottle", 1, 3, 4), item("golden_carrot", 2, 5, 4), item("experience_bottle", 2, 6, 5), item("emerald", 1, 4, 4), item("name_tag", weight=2), rolls=(4, 7)),
        pool(item(ours("lace_parasol"), steps=[worn(0.4, 0.95)]), nothing(1)), pool(item(letter), nothing(2)),
        pool(item(ours("candelabra"), 1, 2), nothing(1)))
    # What eleven husbands were buried with
    loot("chests/cathedral_crypt", "chest", pool(book("register")), pool(item(letter)), pool(
        item("diamond", 1, 4, 6), item("gold_ingot", 3, 9, 8), item("iron_ingot", 3, 8, 7), item("emerald", 2, 5, 5), item("golden_apple", 1, 2, 4), item("experience_bottle", 3, 9, 5),
        item("echo_shard", 1, 2, 3), item("netherite_scrap", weight=2), item("totem_of_undying"), item("bone", 2, 9, 6), item("wither_rose", 1, 3, 4), rolls=(5, 8)),
        pool(item("book", steps=[enchanted((25, 39))]), item("diamond_sword", steps=[enchanted((20, 39))]), item("diamond_helmet", steps=[enchanted((20, 39))])),
        pool(disc("requiem"), disc("toccata"), nothing(2)))
    complaint = ours("letter_of_complaint")
    # What one needs for work
    loot("chests/greenhouse_workshop", "chest", pool(
        item("bone_meal", 4, 12, 9), item("soul_sand", 3, 8, 7), item("wither_rose", 1, 3, 6), *(item(ours(name), 1, 3, 4) for name in FLOWERS), item("flower_pot", 1, 4, 5), item("string", 2, 6, 5),
        item("clay_ball", 3, 9, 4), item("moss_block", 2, 6, 4), item("torchflower_seeds", 1, 2, 3), item("pitcher_pod", 1, 2, 3), item(ours("wrought_iron"), 3, 9, 6), item(ours("greenhouse_glass"), 4, 12, 6),
        item("iron_ingot", 2, 6, 6), item("soul_lantern", 1, 3, 4), item("shears", weight=3, steps=[worn(0.3, 0.9)]), rolls=(5, 8)),
        pool(item("spore_blossom"), item(ours("prize_rose")), nothing(1)))
    # What one keeps to oneself. The journal says what she is afraid of.
    loot("chests/greenhouse_desk", "chest", pool(book("almanac")), pool(
        item("emerald", 2, 6, 8), item("gold_ingot", 2, 7, 7), item("paper", 2, 7, 6), item("ink_sac", 1, 4, 5), item("honey_bottle", 1, 2, 4), item("glow_berries", 3, 9, 5), item("experience_bottle", 2, 6, 5),
        item("diamond", 1, 3, 4), item("amethyst_shard", 2, 6, 4), item("golden_apple", 1, 2, 2), item("netherite_scrap", weight=2), rolls=(4, 7)),
        pool(item(complaint), nothing(1)), pool(item("book", steps=[enchanted((20, 35))]), nothing(1)), pool(disc("potpourri"), nothing(3)))
    flyer = ours("club_flyer")
    brew = lambda what, weight: item("potion", weight=weight, steps=[does("set_potion", id=mc(what))])
    # Whoever could not wait for their turn. The rules hang out upstairs, so that nobody can say they had not known.
    loot("chests/club_crypt", "chest", pool(book("house_rules")), pool(
        item("bone", 2, 7, 8), item("rotten_flesh", 2, 6, 5), item("gold_nugget", 4, 14, 7), item("iron_ingot", 1, 5, 7), item("arrow", 4, 16, 8), item("leather_boots", weight=3, steps=[worn(0.1, 0.5)]),
        item("iron_sword", weight=3, steps=[worn(0.1, 0.5)]), item("emerald", 1, 3, 4), item("cobweb", 1, 3, 4), item("amethyst_shard", 2, 5, 4), rolls=(4, 7)),
        pool(item(flyer, 1, 2), nothing(1)), pool(disc("belladonna"), nothing(4)))
    # Nothing in here that a goth would call food
    loot("chests/club_bar", "chest", pool(
        item("glass_bottle", 2, 8, 8), item("honey_bottle", 1, 3, 6), item("glow_berries", 3, 9, 7), item("sweet_berries", 4, 12, 7), item("sugar", 2, 7, 5), item("nether_wart", 2, 6, 4), item("cookie", 3, 9, 6),
        brew("night_vision", 4), brew("swiftness", 4), brew("healing", 4), brew("strength", 2), item("experience_bottle", 2, 6, 5), item("golden_apple", weight=2), rolls=(5, 8)),
        pool(item(ours("neon_tube"), 1, 4), item(ours("velvet_curtain"), 2, 6), nothing(1)))
    # The takings
    loot("chests/club_office", "chest", pool(book("house_rules"), nothing(2)), pool(item(flyer, 2, 4)), pool(
        item("emerald", 2, 7, 8), item("gold_ingot", 2, 8, 8), item("diamond", 1, 4, 5), item("iron_ingot", 3, 8, 6), item("paper", 2, 7, 4), item("glow_ink_sac", 1, 4, 5), item("name_tag", weight=3),
        item("experience_bottle", 3, 8, 5), item("echo_shard", 1, 2, 2), item("netherite_scrap", weight=2), rolls=(5, 8)),
        pool(item("book", steps=[enchanted((20, 35))]), item("diamond_boots", steps=[enchanted((20, 35))]), nothing(1)), pool(disc("curfew"), disc("belladonna"), nothing(3)))
    # Once a day, from somebody who has never been able to give anybody anything
    loot("gameplay/organist_present", "chest", pool(
        item("cookie", 3, 8, 10), item("cake", weight=6), item("bread", 2, 5, 7), item("golden_carrot", 2, 5, 7), item("honey_bottle", 1, 2, 6), item("glow_berries", 3, 9, 6), item("candle", 1, 4, 6),
        item("poppy", 1, 3, 6), item("wither_rose", 1, 2, 5), item("book", 1, 2, 5), item("amethyst_shard", 2, 6, 6), item("lapis_lazuli", 3, 9, 5), item("experience_bottle", 2, 7, 6), item("emerald", 2, 5, 5),
        item("ender_pearl", 1, 3, 5), item("golden_apple", 1, 2, 4), item("diamond", 1, 2, 3), item(letter, weight=3), item(ours("lace_parasol"), weight=2), item(ours("candelabra"), weight=3),
        disc("wedding", 3), disc("vesper", 2), item("totem_of_undying")))


# ---- Recipes, each with the small advancement that puts it into the recipe book


def ingredient(name):
    if V == 26:
        return name
    return {"tag": name[1:]} if name.startswith("#") else {"item": name}


def recipe(name, value, needs, folder="misc"):
    if V == 26 and value.get("category") == "misc":
        del value["category"]
    write(OUT / f"data/{M}/{'recipes' if V == 20 else 'recipe'}/{name}.json", value)
    if V == 20:
        has = {"tag": needs[1:]} if needs.startswith("#") else {"items": [needs]}
    else:
        has = {"items": needs}
    write(OUT / f"data/{M}/{'advancements' if V == 20 else 'advancement'}/recipes/{folder}/{name}.json", {
        "parent": "minecraft:recipes/root",
        "criteria": {
            "has_it": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [has]}},
            "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipes" if V == 26 else "recipe": ours(name)}},
        },
        "requirements": [["has_the_recipe", "has_it"]],
        "rewards": {"recipes": [ours(name)]},
    })


def result(name, count=1):
    out = {"item" if V == 20 else "id": mc(name)}
    return out | {"count": count} if count != 1 else out


def shaped(name, pattern, key, needs, count=1, category="misc"):
    key = {k: v if v.startswith("#") else mc(v) for k, v in key.items()}
    recipe(name, {"type": "minecraft:crafting_shaped", "category": category, "key": {k: ingredient(v) for k, v in key.items()}, "pattern": pattern, "result": result(ours(name), count)}, key[needs])


def shapeless(name, ingredients, needs, count=1, category="misc"):
    recipe(name, {"type": "minecraft:crafting_shapeless", "category": category, "ingredients": [ingredient(mc(i)) for i in ingredients], "result": result(ours(name), count)}, mc(needs))


def smelted(name, from_, makes, experience, category):
    recipe(name, {"type": "minecraft:smelting", "category": category, "cookingtime": 200, "experience": experience, "ingredient": ingredient(from_), "result": makes if V == 20 else {"id": makes}}, from_)


def cut(makes, count=1, of="mourning_bricks"):
    value = {"type": "minecraft:stonecutting", "ingredient": ingredient(ours(of))}
    recipe(f"{makes}_from_stonecutting", value | ({"result": ours(makes), "count": count} if V == 20 else {"result": {"id": ours(makes), "count": count}}), ours(of))


def recipes():
    bricks = {"#": ours("mourning_bricks")}
    shaped("mourning_bricks", ["###", "#D#", "###"], {"#": "polished_blackstone_bricks", "D": "purple_dye"}, "#", count=8, category="building")
    shaped("mourning_tiles", ["##", "##"], bricks, "#", count=4, category="building")
    shaped("mourning_pillar", ["#", "#"], bricks, "#", count=2, category="building")
    shaped("chiseled_mourning_bricks", ["#", "#"], {"#": ours("mourning_brick_slab")}, "#", category="building")
    shaped("mourning_brick_stairs", ["#  ", "## ", "###"], bricks, "#", count=4, category="building")
    shaped("mourning_brick_slab", ["###"], bricks, "#", count=6, category="building")
    shaped("mourning_brick_wall", ["###", "###"], bricks, "#", count=6)
    smelted("cracked_mourning_bricks", ours("mourning_bricks"), ours("cracked_mourning_bricks"), 0.1, "blocks")
    for name in ("mourning_tiles", "mourning_pillar", "chiseled_mourning_bricks", "mourning_brick_stairs", "mourning_brick_wall"):
        cut(name)
    cut("mourning_brick_slab", 2)

    shaped("rose_glass", ["###", "#R#", "###"], {"#": "glass", "R": "poppy"}, "R", count=8, category="building")
    shaped("vesper_glass", ["###", "#A#", "###"], {"#": "glass", "A": "amethyst_shard"}, "A", count=8, category="building")
    shaped("candelabra", ["CCC", "III", " I "], {"C": "#minecraft:candles", "I": "iron_ingot"}, "C")
    shaped("organ_pipe", ["C C", "C C", "CNC"], {"C": "copper_ingot", "N": "note_block"}, "N", count=4)
    shaped("organ", ["PPP", "QNQ", "DDD"], {"P": ours("organ_pipe"), "Q": "quartz", "N": "note_block", "D": "dark_oak_planks"}, "P")
    shaped("mourning_altar", ["CGC", "###", "###"], {"C": "#minecraft:candles", "G": "gold_ingot", "#": ours("mourning_bricks")}, "#")
    shaped("lace_parasol", ["SWS", "WMW", " T "], {"S": "string", "W": "black_wool", "M": "phantom_membrane", "T": "stick"}, "M", category="equipment")
    shapeless("funeral_invitation", ["paper", "wither_rose", "ender_pearl", "ink_sac"], "wither_rose")

    iron = {"#": ours("wrought_iron")}
    shaped("wrought_iron", ["IBI", "B B", "IBI"], {"I": "iron_ingot", "B": "polished_blackstone"}, "B", count=8, category="building")
    shaped("wrought_iron_stairs", ["#  ", "## ", "###"], iron, "#", count=4, category="building")
    shaped("wrought_iron_slab", ["###"], iron, "#", count=6, category="building")
    cut("wrought_iron_stairs", of="wrought_iron")
    cut("wrought_iron_slab", 2, of="wrought_iron")
    shaped("greenhouse_glass", ["###", "#I#", "###"], {"#": "glass", "I": ours("wrought_iron")}, "I", count=8, category="building")
    shaped("potting_table", ["P P", "DDD", "I I"], {"P": "flower_pot", "D": "dark_oak_planks", "I": ours("wrought_iron")}, "I")
    shaped("prize_rose", ["RRR", "IBI", "III"], {"R": "wither_rose", "B": "bone_block", "I": ours("wrought_iron")}, "R")
    # Anybody can complain. It takes no more than a flower, and what sticks to one's boots down there.
    shapeless("letter_of_complaint", ["paper", "ink_sac", "poppy", "soul_sand"], "soul_sand")

    shaped("dance_floor", ["GGG", "ARA", "BBB"], {"G": "glass", "A": "amethyst_shard", "R": "redstone", "B": "polished_blackstone"}, "A", count=8, category="building")
    shaped("neon_tube", ["GGG", "DID", "GGG"], {"G": "glass", "D": "glowstone_dust", "I": "amethyst_shard"}, "D", count=4, category="building")
    shaped("neon_sign", ["TT", "TI"], {"T": ours("neon_tube"), "I": "iron_ingot"}, "T")
    shaped("velvet_curtain", ["NNN", "WWW", "WWW"], {"N": "gold_nugget", "W": "purple_wool"}, "W", count=6, category="building")
    shaped("speaker", ["PCP", "PNP", "PCP"], {"P": "dark_oak_planks", "C": "copper_ingot", "N": "note_block"}, "N", count=2, category="redstone")
    shaped("turntable", ["JCJ", "PNP", "PPP"], {"J": "jukebox", "C": "comparator", "N": "note_block", "P": "dark_oak_planks"}, "J")
    # Printed at night, on somebody else's machine
    shapeless("club_flyer", ["paper", "glow_ink_sac", "purple_dye"], "glow_ink_sac")
    for name, dye in FLOWERS.items():
        recipe(f"{dye}_from_{name}", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [ingredient(ours(name))], "result": result(dye)}, ours(name))
    if V == 26:
        # Older versions ask every small flower what it does. Here each of them needs a recipe.
        for name, (effect, seconds) in STEWS.items():
            stew = result("suspicious_stew") | {"components": {"minecraft:suspicious_stew_effects": [{"id": mc(effect), "duration": seconds * 20}]}}
            recipe(f"suspicious_stew_from_{name}", {"type": "minecraft:crafting_shapeless", "group": "suspicious_stew", "ingredients": ["minecraft:bowl", "#minecraft:mushrooms", "#minecraft:mushrooms", ours(name)], "result": stew}, ours(name), "food")


# ---- Advancements. The code hands out all but the first, see Game.award.


def advancement(name, parent, icon, frame="task", hidden=False):
    icon = mc(icon)
    show = {
        "icon": {"item": icon} if V == 20 else {"id": icon},
        "title": {"translate": f"advancements.{M}.{name}.title"},
        "description": {"translate": f"advancements.{M}.{name}.description"},
        "frame": frame,
    }
    if hidden:
        show["hidden"] = True
    out = {}
    criteria = {"done": {"trigger": "minecraft:impossible"}}
    if parent is None:
        show |= {"background": ours("block/mourning_bricks") if V == 26 else ours("textures/block/mourning_bricks.png"), "announce_to_chat": False, "show_toast": False}
        criteria = {name: {"trigger": "minecraft:changed_dimension", "conditions": {"to": mc(where)}} for name, where in {"done": "the_end", "nether": "the_nether"}.items()}
        # Each version has its own way to ask where somebody is.
        under = when("entity_properties", entity="this", predicate={"minecraft:location" if V == 26 else "location": {"biome" if V == 20 else "biomes": "minecraft:dark_forest"}})
        criteria["forest"] = {"trigger": "minecraft:location", "conditions": {"player": under if V == 26 else [under]}}
    else:
        out["parent"] = ours(f"vows/{parent}")
    write(OUT / f"data/{M}/{'advancements' if V == 20 else 'advancement'}/vows/{name}.json", out | {"display": show, "criteria": criteria, "requirements": [list(criteria)]})


def advancements():
    advancement("root", None, ours("candelabra"))
    advancement("uninvited", "root", ours("funeral_invitation"))
    advancement("choke", "uninvited", ours("organ_pipe"))
    advancement("widow", "uninvited", ours("widows_scythe"), "goal")
    advancement("courting", "widow", "wither_rose")
    advancement("married", "courting", ours("widows_ring"), "goal")
    advancement("vow", "married", ours("wedding_band"), "challenge", hidden=True)
    advancement("trespassing", "root", ours("letter_of_complaint"))
    advancement("pruned", "trespassing", ours("prize_rose"))
    advancement("florist", "trespassing", ours("florists_shears"), "goal")
    advancement("open_for_business", "florist", ours("flower_stall"))
    advancement("unimpressed", "open_for_business", "dandelion")
    advancement("past_the_bouncer", "root", ours("neon_sign"))
    advancement("your_turn", "past_the_bouncer", ours("nightshades_sickle"))
    advancement("no_returns", "past_the_bouncer", "arrow")
    advancement("nightshade", "past_the_bouncer", ours("platform_boots"), "goal")
    advancement("made_for_walking", "nightshade", "leather_boots")
    advancement("speed_dial", "nightshade", ours("phone_number"))
    advancement("rematch", "nightshade", ours("club_flyer"), "challenge", hidden=True)


# ---- Tags


def tag(kind, path, *values, space="minecraft"):
    if V == 20:
        kind = {"block": "blocks", "item": "items"}.get(kind, kind)
    write(OUT / f"data/{space}/tags/{kind}/{path}.json", {"values": [v if isinstance(v, dict) or ":" in v else ours(v) for v in values]})


def tags():
    def both(path, *values, **rest):
        tag("block", path, *values, **rest)
        tag("item", path, *values, **rest)

    both("stairs", "mourning_brick_stairs", "wrought_iron_stairs")
    both("slabs", "mourning_brick_slab", "wrought_iron_slab")
    both("small_flowers", *FLOWERS)
    tag("block", "flower_pots", *(f"potted_{name}" for name in FLOWERS))
    both("walls", "mourning_brick_wall")
    tag("block", "mineable/pickaxe", *ROCKS, *IRON, "mourning_brick_slab", "wrought_iron_slab", "candelabra", "organ_pipe", "mourning_altar", "prize_rose", "dance_floor")
    tag("block", "mineable/axe", "organ", "potting_table", "flower_stall", "speaker", "turntable")
    tag("block", "needs_stone_tool", "organ_pipe")
    tag("block", "impermeable", *GLASS)
    if V == 26:
        # Where rain stops, and where things may stand. Stairs, slabs and walls are in it already.
        tag("block", "blocks_motion_no_leaves", *(name for name in ROCKS if not name.endswith(("stairs", "wall"))), *GLASS, "wrought_iron", "candelabra", "organ", "organ_pipe", "mourning_altar", "prize_rose", "potting_table", "flower_stall", "dance_floor", "neon_tube", "speaker", "turntable")

    tag("item", "swords", "widows_scythe", "florists_shears", "nightshades_sickle")
    if V > 20:
        tag("item", "enchantable/durability", "lace_parasol")
        tag("item", "foot_armor", "platform_boots")
    discs = [f"music_disc_{song}" for song in SONGS]
    tag("item", "music_discs", *discs, space="minecraft" if V == 20 else "c")
    # Three of these, no two of them alike, and she is won over.
    everyones = ["#minecraft:music_discs"] if V == 20 else ["#minecraft:creeper_drop_music_discs", *discs, {"id": "#c:music_discs", "required": False}]
    tag("item", "organist_likes", *map(mc, (
        "wither_rose", "poppy", "rose_bush", "torchflower", "cake", "cookie", "pumpkin_pie", "honey_bottle", "glow_berries", "chorus_fruit", "golden_apple", "amethyst_shard", "amethyst_cluster", "echo_shard",
        "book", "writable_book", "enchanted_book")), "#minecraft:candles", "candelabra", *FLOWERS, *everyones, space=M)
    tag("worldgen/biome", "has_cathedral", "minecraft:end_highlands", "minecraft:end_midlands", space=M)
    tag("worldgen/structure", "invited_to", "cathedral", space=M)
    tag("worldgen/biome", "has_greenhouse", "minecraft:soul_sand_valley", space=M)
    tag("worldgen/structure", "complained_about", "greenhouse", space=M)
    tag("worldgen/biome", "has_club", "minecraft:dark_forest", {"id": "minecraft:pale_garden", "required": False}, space=M)
    tag("worldgen/structure", "advertised_on", "club", space=M)


# ---- The land, and what is played there


def land():
    # Nobody but the family. Otherwise the pews fill up with Endermen.
    alone = {"monster": {"bounding_box": "full", "spawns": []}}
    write(OUT / f"data/{M}/worldgen/structure/cathedral.json", {
        "type": ours("cathedral"), "biomes": "#" + ours("has_cathedral"), "spawn_overrides": alone, "step": "surface_structures", "terrain_adaptation": "none"})
    write(OUT / f"data/{M}/worldgen/structure_set/cathedrals.json", {
        "placement": {"type": "minecraft:random_spread", "salt": 1311198204, "spacing": 26, "separation": 12, "exclusion_zone": {"other_set": "minecraft:end_cities", "chunk_count": 6}},
        "structures": [{"structure": ours("cathedral"), "weight": 1}]})
    # Last of all, so that nothing else grows through the roof. The ground makes room for it by itself.
    write(OUT / f"data/{M}/worldgen/structure/greenhouse.json", {
        "type": ours("greenhouse"), "biomes": "#" + ours("has_greenhouse"), "spawn_overrides": alone, "step": "top_layer_modification", "terrain_adaptation": "beard_box"})
    write(OUT / f"data/{M}/worldgen/structure_set/greenhouses.json", {
        "placement": {"type": "minecraft:random_spread", "salt": 920417733, "spacing": 12, "separation": 5, "exclusion_zone": {"other_set": "minecraft:nether_complexes", "chunk_count": 6}},
        "structures": [{"structure": ours("greenhouse"), "weight": 1}]})
    # Nobody gets in who is not on the list, and the mansion is a different crowd.
    write(OUT / f"data/{M}/worldgen/structure/club.json", {
        "type": ours("club"), "biomes": "#" + ours("has_club"), "spawn_overrides": alone, "step": "surface_structures", "terrain_adaptation": "none"})
    write(OUT / f"data/{M}/worldgen/structure_set/clubs.json", {
        "placement": {"type": "minecraft:random_spread", "salt": 1707283946, "spacing": 16, "separation": 7, "exclusion_zone": {"other_set": "minecraft:woodland_mansions", "chunk_count": 8}},
        "structures": [{"structure": ours("club"), "weight": 1}]})


def seconds(path):
    """How long an Ogg Vorbis file is: the number of the last sample, by samples per second."""
    data = path.read_bytes()
    rate = struct.unpack_from("<I", data, data.index(b"\x01vorbis") + 12)[0]
    return round(struct.unpack_from("<q", data, data.rindex(b"OggS") + 6)[0] / rate, 2)


def songs():
    if V == 20:
        return  # Song.java knows how long they are.
    for song in SONGS:
        file = SHARED / f"sounds/disc/{song}.ogg"
        write(OUT / f"data/{M}/jukebox_song/{song}.json", {
            "sound_event": ours(f"disc.{song}"), "description": {"translate": f"jukebox_song.{M}.{song}"},
            "length_in_seconds": seconds(file if file.exists() else SHARED / f"sounds/music/{song}.ogg"), "comparator_output": 13})


# ---- Does it all fit together?


class Game:
    """What one version of the game brings along, as far as it can be seen in what Gradle has unpacked."""

    def __init__(self, line):
        self.names = set()
        for jar in sorted((ROOT / line).glob("*/build/moddev/artifacts/*.jar")):
            if not jar.stem.endswith("-sources"):
                self.names.update(zipfile.ZipFile(jar).namelist())

    def __bool__(self):
        return any(name.startswith("assets/minecraft/models/item/") for name in self.names)

    def has(self, *paths):
        return any(path in self.names for path in paths)


NARROW = {"i": 2, "l": 3, "t": 4, "I": 4, "f": 5, "k": 5, " ": 4, "!": 2, "'": 2, ".": 2, ",": 2, ":": 2, ";": 2, "|": 2, '"': 4, "(": 4, ")": 4, "“": 5, "”": 5, "„": 5}


def wide(text):
    return sum(NARROW.get(c, 6) for c in text)


def lines_of(page):
    count = 0
    for paragraph in page.split("\n"):
        x, count = 0, count + 1
        for word in paragraph.split(" "):
            if x and x + wide(word) > 114:
                x, count = 0, count + 1
            x += wide(word) + 4
    return count


def check():
    bad, waiting = [], set()
    java = {path.stem: path.read_text() for path in (ROOT / "shared/src/main/java").rglob("*.java")}
    content = java["Content"]
    flowers = set(re.findall(r'\bflower\(to, "(\w+)"', content))
    # Nobody can carry these around.
    bare = set(re.findall(r'BARE\.put\("(\w+)", \w+\)', content)) | {f"potted_{name}" for name in flowers}
    blocks = set(re.findall(r'(?<!Game\.)\bblock\("(\w+)"', content)) | flowers
    songs_known = [s.lower() for s in re.findall(r"^\t([A-Z]+)\(0x", java["Song"], re.M) if s != "SILENCE"]
    items = blocks | set(re.findall(r'\bitem\("(\w+)"', content)) | set(re.findall(r'Make\.egg\("(\w+)"', content)) | {f"music_disc_{s}" for s in songs_known}
    games = {line: Game(line) for line in LINES}
    if sorted(songs_known) != sorted(SONGS):
        bad.append(f"songs: Song.java has {songs_known}")

    def load(path):
        try:
            return json.loads(path.read_text())
        except (OSError, ValueError) as problem:
            bad.append(f"{path.relative_to(ROOT)}: {problem}")
            return {}

    def walk(node, key=None):
        if isinstance(node, dict):
            for k, v in node.items():
                yield from walk(v, k)
        elif isinstance(node, list):
            for v in node:
                yield from walk(v, key)
        else:
            yield key, node

    # What things look like
    def model(name, whence):
        space, _, path = name.rpartition(":")
        if space == M:
            if not (SHARED / f"models/{path}.json").exists():
                (waiting.add(f"models/{path}.json") if BY_HAND.fullmatch("/".join(path.split("/")[-2:]) + ".json") else bad.append(f"{whence}: no model {name}"))
        else:
            for line, game in games.items():
                if game and not game.has(f"assets/minecraft/models/{path}.json"):
                    bad.append(f"{whence}: {line} has no model {name}")

    for path in SHARED.rglob("*.json"):
        value, whence = load(path), str(path.relative_to(SHARED))
        if whence.startswith(("blockstates", "items")):
            for key, text in walk(value):
                if key == "model":
                    model(text, whence)
        elif whence.startswith("models"):
            if "parent" in value:
                model(value["parent"], whence)
            for texture in value.get("textures", {}).values():
                texture = texture.get("sprite", "") if isinstance(texture, dict) else texture
                if texture.startswith(M + ":") and not (SHARED / f"textures/{texture.split(':')[1]}.png").exists():
                    waiting.add(f"textures/{texture.split(':')[1]}.png")
    for name in blocks | bare:
        if not (SHARED / f"blockstates/{name}.json").exists():
            bad.append(f"no blockstate for {name}")
    for name in items:
        for path in (f"items/{name}.json", f"models/item/{name}.json"):
            if not (SHARED / path).exists():
                bad.append(f"no {path}")

    # What people read
    keys = {f"block.{M}.{name}" for name in blocks | bare} | {f"item.{M}.{name}" for name in items - blocks} | {f"entity.{M}.widow", f"entity.{M}.organist", f"entity.{M}.florist", f"entity.{M}.nightshade", f"itemGroup.{M}"}
    for file, code in java.items():
        keys |= {key for key in re.findall(r'"([\w.]+\.tilldeath\.[\w.]*\w)"', code)}
        if re.search(r"extends (Gadget|Blade|Keepsake|Finery|Footwear)\b", code) and file != "Keepsake":
            for name in re.findall(rf'item\("(\w+)", p -> new {file}\b', content):
                keys.add(f"item.{M}.{name}.about")
    keys |= {f"item.{M}.{name}.about" for name in re.findall(r'item\("(\w+)", p -> new Keepsake\b', content)}
    keys |= {f"song.{M}.{s}" for s in (*SONGS, "silence")} | {f"subtitles.{M}.{s}" for s in ("music", "choke", "wake", "key", "florist_music", "snip", "bloom", "club_music", "parry", "glint", "stomp", "boots", "neon", "scratch", "thump", "bell")}
    keys |= {f"song.{M}.{s.strip().lower()}.fight" for s in re.search(r"BATTLE = List\.of\((.*?)\)", java["Song"])[1].split(",")}
    keys |= {f"song.{M}.{s.strip().lower()}.home" for s in re.search(r"HOME = List\.of\((.*?)\)", java["Song"])[1].split(",")}
    keys |= {f"jukebox_song.{M}.{s}" for s in SONGS} | {f"item.{M}.music_disc_{s}.desc" for s in SONGS}
    keys |= {f"entity.{M}.widow.rises.{i}" for i in range(int(re.search(r'widow\.rises\." \+ this\.random\.nextInt\((\d)\)', java["Widow"])[1]))}
    keys |= {f"block.{M}.mourning_altar.{what}" for what in re.findall(r'\btell\(player, "(\w+)"\)', java["AltarBlock"])}
    keys |= {f"block.{M}.potting_table.{what}" for what in re.findall(r'\bnote\(player, "(\w+)"\)', java["PottingTable"])}
    keys |= {f"block.{M}.turntable.{what}" for what in re.findall(r'\bnote\(player, "(\w+)"\)', java["Turntable"])}
    keys |= {f"block.{M}.prize_rose.name.{i}" for i in range(int(re.search(r"NAMES = (\d+)", java["PrizeRose"])[1]))} | {f"block.{M}.prize_rose.{what}" for what in ("label", "cut")}
    keys |= {f"item.{M}.funeral_invitation.way.{i}" for i in range(8)}
    keys |= {f"item.{M}.{name}.{what}" for name in re.findall(r'item\("(\w+)", p -> new Invitation\b', content) for what in ("nowhere", "here", "way")}
    said = [(what, int(count)) for what, count in re.findall(r'this\.say\(\w+, "(\w+)", (\d)\)', java["Florist"])]
    said += [(what, 0) for pair in re.findall(r'\? "(\w+)" : "(\w+)", 0\)', java["Florist"]) for what in pair]
    said += [(what, 0) for what in re.findall(r'\bline\("([\w.]+)"[,)]', java["Florist"])]
    said += [(what, int(count)) for what, count in re.findall(r'\bline\("(\w+)\." \+ this\.random\.nextInt\((\d)\)', java["Florist"])]
    said += [(f"rises.{what}", int(count)) for what, count in re.findall(r'"(\w+)\." \+ this\.random\.nextInt\((\d)\);', java["Florist"])] + [("rises.bare", 0)]
    keys |= {f"entity.{M}.florist.{what}{end}" for what, count in said for end in ([f".{i}" for i in range(count)] if count else [""])}
    hers = [(what, int(count)) for call, count in re.findall(r"\bsay\(\w+, (.*), (\d)\);", java["Nightshade"]) for what in re.findall(r'"([\w.]+)"', re.sub(r"Game\.has\(.*?\)", "", call))]
    hers += [(what, 0) for what in re.findall(r'\bline\("([\w.]+\w)"\)', java["Nightshade"])] + [(f"round.{i}", 0) for i in (2, 3)]
    keys |= {f"entity.{M}.nightshade.{what}{end}" for what, count in hers for end in ([f".{i}" for i in range(count)] if count else [""])}
    for whole_call, count in re.findall(r"this\.say\(\w+, (.*), (\d)\);", java["Organist"]):
        for what in re.findall(r'"([\w.]+)"', whole_call):
            for name in [f"{what}{i}" for i in (1, 2, 3)] if what.endswith("_") else [what]:
                keys |= {f"entity.{M}.organist.{name}.{i}" for i in range(int(count))} if int(count) else {f"entity.{M}.organist.{name}"}
    for line, v in LINES.items():
        for path in (ROOT / line / "common/src/main/resources/data").rglob("*.json"):
            keys |= {text for key, text in walk(load(path)) if key == "translate"}
            keys |= set(re.findall(r'\\"translate\\":\\"([\w.]+)', path.read_text())) | set(re.findall(r'\\\\\\"translate\\\\\\":\\\\\\"([\w.]+)', path.read_text()))
    keys.discard(f"song.{M}.playing.")
    for code in LANGUAGES:
        texts = load(SHARED / f"lang/{code}.json")
        bad += [f"{code}: no text for {key}" for key in sorted(keys - texts.keys()) if not key.endswith(".")]
        bad += [f"{code}: not the same keys as en_us: {key}" for key in sorted(texts.keys() ^ LANGUAGES["en_us"].keys())]
        for key, text in texts.items():
            if text.count("%s") != LANGUAGES["en_us"].get(key, text).count("%s"):
                bad.append(f"{code}: {key} has another number of %s")
            if re.match(rf"book\.{M}\.\w+\.\d", key):
                if lines_of(text) > 14:
                    bad.append(f"{code}: {key} does not fit on a page ({lines_of(text)} lines)")
            elif text.startswith(("“", "„")) or key.endswith((".hint", ".label", ".cut", ".bare", ".about", ".holds", ".choked", ".way", ".here", ".nowhere", ".taken", ".empty", ".silent", ".early", ".asleep", ".comes")):
                if wide(text) > 440:
                    bad.append(f"{code}: {key} is too long for one line ({wide(text)})")
            elif key.endswith((".fight", ".home")) and wide(text) + wide(texts[key.rsplit(".", 1)[0]]) > 420:
                bad.append(f"{code}: {key} is too long for one line")
        if unused := {key for key in texts if key not in keys and not re.match(rf"(structure|tag\.item)\.{M}", key)} - {f"item.{M}.music_disc_{s}" for s in SONGS}:
            bad += [f"{code}: nobody asks for {key}" for key in sorted(unused)]

    # What the versions make of it
    for line, v in LINES.items():
        game, data = games[line], ROOT / line / "common/src/main/resources/data"
        kinds = {"loot": "loot_tables" if v == 20 else "loot_table", "advancement": "advancements" if v == 20 else "advancement", "recipe": "recipes" if v == 20 else "recipe"}
        item_tags, block_tags = ("items", "blocks") if v == 20 else ("item", "block")
        if not game:
            print(f"{line}: the game itself is not here, so its own names are not checked")

        def known(name, whence, kinds_of_tag=(item_tags,)):
            optional = isinstance(name, dict)
            if optional:
                name = name["id"]
            space, _, path = name.lstrip("#").rpartition(":")
            if name.startswith("#"):
                here = any((data / space / "tags" / kind / f"{path}.json").exists() for kind in kinds_of_tag)
                if not here and not optional and game and not game.has(*(f"data/{space}/tags/{kind}/{path}.json" for kind in kinds_of_tag)):
                    bad.append(f"{line} {whence}: no tag {name}")
            elif space == M:
                if path not in items and not (path in bare and "tags" in whence):
                    bad.append(f"{line} {whence}: no item {name}")
            elif game and not game.has(*(f"assets/minecraft/{folder}/{path}.json" for folder in ("items", "models/item", "blockstates"))):
                bad.append(f"{line} {whence}: no item {name}")

        for path in data.rglob("*.json"):
            value, whence = load(path), str(path.relative_to(data))
            kind = path.relative_to(data).parts[1]
            if kind == kinds["loot"]:
                for key, text in walk(value):
                    if key in ("name", "block", "blocks"):
                        known(text, whence)
                    elif key == "options":
                        known(text, whence, ("enchantment",))
                parts = value.get("pools", [])
                foreign = {"function", "functions", "conditions"} if v == 26 else {"modifier", "modifiers"}
                if foreign & set(re.findall(r'"(\w+)":', path.read_text())):
                    bad.append(f"{line} {whence}: written for another version")
                if any(not one["entries"] for one in parts):
                    bad.append(f"{line} {whence}: an empty pool")
            elif kind == kinds["recipe"]:
                # What is in a stew is not an item.
                made = value["result"] if isinstance(value["result"], str) else {k: x for k, x in value["result"].items() if k != "components"}
                for key, text in walk({k: x for k, x in value.items() if k in ("key", "ingredient", "ingredients")} | {"result": made}):
                    if isinstance(text, str):
                        known(("#" if key == "tag" else "") + text, whence)
                if "pattern" in value and set("".join(value["pattern"])) - {" "} != set(value["key"]):
                    bad.append(f"{line} {whence}: pattern and key do not agree")
            elif kind == kinds["advancement"]:
                if "display" in value:
                    known(next(iter(value["display"]["icon"].values())), whence)
                for recipe_name in value.get("rewards", {}).get("recipes", []):
                    if not (data / M / kinds["recipe"] / f"{recipe_name.split(':')[1]}.json").exists():
                        bad.append(f"{line} {whence}: no recipe {recipe_name}")
                parent = value.get("parent", "")
                if parent.startswith(M) and not (data / M / kinds["advancement"] / f"{parent.split(':')[1]}.json").exists():
                    bad.append(f"{line} {whence}: no parent {parent}")
            elif kind == "tags" and "worldgen" not in whence:
                of = path.relative_to(data).parts[2]
                for one in value["values"]:
                    known(one, whence, (of,))
                if game and path.relative_to(data).parts[0] == "minecraft" and not game.has(f"data/{whence}"):
                    bad.append(f"{line} {whence}: the game has no such tag")
            elif kind == "jukebox_song" and value["sound_event"] != ours(f"disc.{path.stem}"):
                bad.append(f"{line} {whence}: wrong sound")
        for table in [f"blocks/{b}" for b in blocks | bare - {"creeping_rose"}] + [f"entities/{who}" for who in ("widow", "organist", "florist", "nightshade")] + re.findall(r'"(gameplay/\w+)"', java["Organist"] + java["Florist"] + java["Nightshade"]) + [f"chests/{t}" for t in re.findall(r'this\.chest\(.*"(\w+)"\)', java["Cathedral"] + java["Greenhouse"] + java["Club"])]:
            if not (data / M / kinds["loot"] / f"{table}.json").exists():
                bad.append(f"{line}: no loot table {table}")
        for name in re.findall(r'Game\.award\(\w+, "(\w+)"\)', "".join(java.values())):
            if not (data / M / kinds["advancement"] / f"vows/{name}.json").exists():
                bad.append(f"{line}: no advancement {name}")
        for path in re.findall(r'TagKey\.create\(Registries\.(\w+), Game\.id\("(\w+)"\)', "".join(java.values())):
            kind = {"ITEM": item_tags, "BLOCK": block_tags, "STRUCTURE": "worldgen/structure", "BIOME": "worldgen/biome"}[path[0]]
            if not (data / M / "tags" / kind / f"{path[1]}.json").exists():
                bad.append(f"{line}: no tag {path}")

    if waiting:
        print("still to be drawn:", *sorted(waiting), sep="\n  ")
    print(*bad, sep="\n") if bad else print(f"{len(items)} items, {len(keys)} texts in {len(LANGUAGES)} languages: all fits together")
    return not bad


def main():
    global V, OUT
    if "--check" not in sys.argv:
        models()
        for line, V in LINES.items():
            OUT = ROOT / line / "common/src/main/resources"
            shutil.rmtree(OUT / "data", ignore_errors=True)
            for part in (block_loot, creature_loot, chests, recipes, advancements, tags, land, songs):
                part()
            print(line, sum(1 for _ in (OUT / "data").rglob("*.json")), "files")
        print("shared", sum(1 for _ in SHARED.rglob("*.json")), "files")
    sys.exit(0 if check() else 1)


main()
