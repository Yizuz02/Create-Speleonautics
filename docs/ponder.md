# Speleonautics Ponder guide

Use Create’s Ponder scenes as the reference for framing, timing, and player input cues. In Create 6.0.10, **Using Mechanical Belts** stages each shaft click and reveals the finished belt. **Using Mechanical Belts for Logistics** moves a real stack along the conveyor. **Compacting Items with the Mechanical Press** introduces the machine, then adds the Basin and heat as the lesson calls for them.

## Layout and framing

- Start with Create’s alternating White Concrete and Snow Block floor at Y=0. Place the machine one block above it when its working height allows. Check the floor in the schematic itself. `showBasePlate()` reveals existing blocks.
- Start with a 5 × 5 baseplate for compact machines. Give a larger build the room it needs, then frame the controls, input, or output that the current step teaches. Use cave stone and other themed blocks in the build when they clarify the setting or demonstrate the mechanic.
- Reveal components in the order the player uses them. Keep a clear view of the shaft, face, slot, or entity the player interacts with. Rotate or pan when the next relevant action is out of view and give the camera time to settle before its caption.
- Use a real span when distance is the lesson. Keep the moving item and the local belt geometry legible as the camera follows. End at a recognizable destination so the trip has a visible result.

## Kinetic power

- **Never use a Creative Motor in a Speleonautics Ponder scene.** Keep it out of schematics, scripted block placements, and item displays.
- When the power source is outside the lesson, start the visible drivetrain at a shaft or cogwheel. Animate it with Create’s `setKineticSpeed`, keeping the shaft directions and gear ratios consistent with the build.
- When the power source is part of the lesson, show one players can build in Survival. Use a Hand Crank for a brief manual action, a Water Wheel, Windmill Bearing, or Steam Engine for sustained rotation, or the featured addon’s engine when its operation matters.

The **Create No Bounds** instance audit inspected 338 installed upstream Ponder schematics, including embedded mods. The counts below show schematics containing `create:creative_motor`. A storyboard can reveal only part of a schematic.

| Installed mod | Schematics with a Creative Motor | Power examples in its Ponders |
| --- | ---: | --- |
| Create 6.0.10 | 17 of 178 | The belt connection and transport scenes script shaft and cogwheel speeds. Other scenes show Water Wheels, Windmill Bearings, Steam Engines, and Hand Cranks. Creative Motors appear in some logistics and machine tutorials and in their own scenes. |
| Create Aeronautics 1.3.3 | 4 of 17 | Several scenes use Portable Engines. The gyroscopic propeller island uses a Steam Engine and levitite blending uses a Hand Crank. Creative Motors appear in air-pressure and helicopter scenes. |
| Simulated 1.3.3 | 1 of 36 | Rope scenes use Hand Cranks and symmetric sails use a Windmill Bearing. Other scenes use Portable Engines. The docking connector schematic contains a Creative Motor. |
| Offroad 1.3.3 | 0 of 4 | |
| Bits ’N Tracks 3.0.4 | 1 of 6 | Three scenes use Portable Engines. The flanged cogwheel powering schematic contains a Creative Motor. |
| Bits ’N Bobs 2.3.5 | 0 of 10 | |
| Create Big Cannons 5.11.7 | 0 of 29 | Eight schematics contain Hand Cranks, including cannon loaders, mounts, and breeches. |
| Create Diesel Generators 1.3.16 | 0 of 10 | The diesel engine scenes show the addon’s own engines. |
| Create Nuclear 2.0.2 | 0 of 5 | |
| Gadgets & Gizmos / Create Thrusters 2.0.0 Pre-Release 5 | 0 of 18 | |

For the shaft-only approach, see `assets/create/ponder/belt/connect.nbt` and `assets/create/ponder/belt/transport.nbt`, scripted in Create’s `BeltScenes` class. For visible power sources, see Aeronautics’ `assets/aeronautics/ponder/gyroscopic_propeller_bearing/island.nbt` and Simulated’s `assets/simulated/ponder/symmetric_sail/windmill.nbt` in the installed JARs.

## Captions and controls

- Give the scene an action-oriented title. Start with the main outcome and spend the rest of the scene showing how to reach it.
- Pair a short caption with the exact item, button, or interaction in the world. Anchor caption lines and click overlays to the visible model surface, especially for partial blocks such as shafts and belts. Use Ponder’s native click overlays and outlines. Use green for a valid connection or successful action and red for a blocked action or failure.
- Give each caption one action or rule. Leave it visible long enough to read at the intended GUI scale. Show machines running long enough to see the inputs move and the output appear.
- Add keyframes at meaningful steps such as first interaction, activation, a result, or a troubleshooting example. Localize the title and captions under `speleonautics.ponder.<scene_id>` and keep the numbered captions in script order.
- Demonstrate the normal interaction and common failure conditions accurately. Label configurable values as defaults. If a scene uses a staged prop for clarity, place it and animate it in the same order as the real interaction.

## Scene code and assets

- Register scenes against the item or block a player will Ponder. Prefer existing Create tags for familiar machinery and guard scenes that require an optional addon.
- Keep original schematic assets under `assets/speleonautics/ponder/`. Put the storyboard next to the feature’s other scenes or in `com.speleonautics.ponder`. Keep the important schematic positions named in Java.
- Use Create’s scene helpers for kinetic speed, belts, and machine effects when available. Use Ponder’s own overlays, scene elements, and timing instructions for reveals and captions.
- Keep camera motion local to the scene and drive it from playback time or the displayed object. The reinforced belt scene follows the transported stack’s belt position. Its pan also offsets block picking and caption projection, and Ponder creates a fresh transform on replay.
- Use the Create JAR as a reference for recipes, actors, and framing. Build Speleonautics’ own schematics with the installed blocks and register original text.

## Playback review

| Check | Expected result |
| --- | --- |
| Open the scene from its item and from its Ponder index tag. | Both entries lead to the intended tutorial and chapters. |
| Play at a common GUI scale and at GUI scale 4. | The active control and the caption stay visible. Text has enough reading time. |
| Replay, pause during motion, and seek backward and forward across each keyframe. | The starting build, items, camera, overlays, and effects return to the appropriate state. |
| Hover over a block before and after a camera move. | The outline and tooltip identify the block under the cursor. Anchored captions point to the intended prop. |
| Watch the important item or machine through its complete action. | The setup shows the right direction, speed, input, and output. The visual result matches the caption. |
| Review the schematic and every scripted reveal, placement, and item display. | The drivetrain starts at a shaft or cogwheel, or shows a Survival power source. No Creative Motor appears. |
| Leave the scene during movement and open another tutorial. | The next tutorial starts at its own default framing and timing. |

Create 6.0.10 reference schematics are under `assets/create/ponder/belt/` and `assets/create/ponder/mechanical_press/` in the installed Create JAR.
