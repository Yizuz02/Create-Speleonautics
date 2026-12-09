#!/usr/bin/env python3
"""Convert the harness's Blockbench Java Block/Item export to a NeoForge model."""

import json
from pathlib import Path


SOURCE_DIR = Path(__file__).resolve().parent
SOURCE_MODEL = SOURCE_DIR / "twin_thruster_harness.json"
RUNTIME_MODEL = SOURCE_DIR.parent / (
    "resources/assets/speleonautics/models/block/twin_thruster_harness/block.json"
)


def convert(source):
    textures = source["textures"]
    children = {}
    for element in source["elements"]:
        rotation = element.get("rotation", {})
        if rotation.get("rescale"):
            raise ValueError("Turn off Rescale on rotated cubes before exporting the harness.")

        origin = tuple(rotation.get("origin", (8, 8, 8)))
        if "axis" in rotation:
            angles = tuple(rotation["angle"] if axis == rotation["axis"] else 0 for axis in "zyx")
        else:
            angles = tuple(rotation.get(axis, 0) for axis in "zyx")

        # NeoForge applies the quaternion entries in Blockbench's ZYX Euler order.
        key = (origin, angles)
        if key not in children:
            children[key] = {
                "textures": textures,
                "render_type": "minecraft:cutout",
                "transform": {
                    "origin": [round(coordinate / 16, 6) for coordinate in origin],
                    "rotation": [{axis: angle} for axis, angle in zip("zyx", angles) if angle],
                },
                "elements": [],
            }
        geometry = {name: value for name, value in element.items() if name != "rotation"}
        children[key]["elements"].append(geometry)

    if not children:
        raise ValueError("The Blockbench export contains no cubes.")

    model = {
        "credit": source.get("credit", "Made with Blockbench"),
        "loader": "neoforge:composite",
        "ambientocclusion": False,
        "textures": textures,
        # The placed hitbox and worn exhaust use this vertical alignment.
        "transform": {"translation": [0, round(0.15 / 16, 6), 0], "origin": "center"},
        "children": {f"part_{index}": child for index, child in enumerate(children.values())},
    }
    if "particle" not in textures:
        raise ValueError("Set a particle texture in Blockbench before exporting the harness.")
    return model


def main():
    try:
        source = json.loads(SOURCE_MODEL.read_text(encoding="utf-8"))
        model = convert(source)
    except (OSError, KeyError, ValueError) as error:
        raise SystemExit(f"Could not convert {SOURCE_MODEL.name}: {error}") from error

    RUNTIME_MODEL.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {RUNTIME_MODEL}")


if __name__ == "__main__":
    main()
