# Pewen Industry

## Recipes

The recipes live under `data/speleonautics/recipe`. Create and addon recipes keep their original IDs and ingredients.

| Station | Ingredients | Result |
| --- | --- | --- |
| Mechanical Mixer and Basin | 2 Pewen Sap, 1 Lime Dye, 100 mB Water | 4 Slimeballs. Heat is optional. |
| Mechanical Press and heated Basin | 2 Pewen Sap, 1 Charcoal | 4 Pewen Rubber |
| Millstone or Crushing Wheels | 1 Curly Fern | 2 Lime Dye |
| Millstone or Crushing Wheels | 1 Fiddlehead | 1 Lime Dye |
| Millstone or Crushing Wheels | 1 Flytrap | 2 Red Dye |
| Millstone or Crushing Wheels | 1 Pewen Pines | 1 Green Dye |
| Millstone or Crushing Wheels | 1 Cycad | 1 Brown Dye |
| Crafting table | 9 Pewen Rubber | 1 Pewen Rubber Block |
| Crafting grid | 1 Pewen Rubber Block | 9 Pewen Rubber |
| Crafting table | 3 Pewen Rubber | 1 Create Belt Connector |
| Crafting table | 6 Pewen Rubber, 3 Iron Nuggets | 1 Reinforced Belt Connector |

The addon alternatives use NeoForge conditions for the addon and referenced addon items. Offroad and Aeronautics ship in the Create Aeronautics bundle. Diesel Generators' Chemical Sprayer uses Kelp Handles from their original recipe.
Offroad’s Large Tire, Bits ’N Tracks’ Industrial Belt, and Gadgets & Gizmos’ Physics Gantry Belt Wheel benefit from the cheaper standard connector through their original recipes.

| Mod | Alternate input | Output |
| --- | --- | --- |
| Create | 2 Copper Casings, 1 Pewen Rubber | 2 Spouts |
| Create | 2 Andesite Alloy, 1 Pewen Rubber | 4 Andesite Funnels |
| Create | 2 Brass Ingots, 2 Electron Tubes, 1 Pewen Rubber | 4 Brass Funnels |
| Create | 2 Andesite Alloy, 1 Pewen Rubber | 2 Andesite Tunnels |
| Create | 2 Brass Ingots, 1 Electron Tube, 1 Pewen Rubber | 2 Brass Tunnels |
| Create | 2 Copper Casings, 2 Copper Sheets, 1 Pewen Rubber Block | 2 Hose Pulleys |
| Create | 2 Brass Casings, 2 Iron Sheets, 1 Pewen Rubber Block | 2 Elevator Pulleys |
| Offroad | 2 Shafts, 1 Pewen Rubber | 2 Small Tires |
| Offroad | 1 Shaft, 2 Pewen Rubber | 1 Tire |
| Offroad | 1 Shaft, 2 Pewen Rubber Blocks | 1 Monstrous Tire |
| Aeronautics, Mechanical Crafter | 2 Cogwheels, 4 Fluid Pipes, 4 Redstone Dust, 4 Copper Sheets, 1 Pewen Rubber Block | 2 Mounted Potato Cannons |
| Diesel Generators, Mechanical Crafter | 4 Kelp Handles, 2 Precision Mechanisms, 2 Copper Blocks, 2 Fluid Pipes, 1 Pewen Rubber | 2 Chemical Sprayers |
| Diesel Generators, Mechanical Crafter | 8 Andesite Alloy, 4 Zinc Ingots, 1 Pewen Rubber | 2 Pumpjack Heads |

## Configuration and compatibility

- The world server config is `serverconfig/speleonautics-pewen-industry.toml`. `reinforcedBeltMaxLength` defaults to 160 and accepts 2–256. Both endpoints count, including diagonals. Lowering the limit leaves existing belts in place. Those belts can still be split or dismantled.
- Construction and edits require a loaded span. Conveyor inventory movement pauses while a span is partly unloaded. Dismantling can synchronously read neighboring chunks to remove the remaining segments and release inventory, like Create’s normal belt cleanup. The belt places no persistent chunk tickets.
- Reinforced belts use Create’s belt block and block entity. The belt state records the tier and Create handles item transport, pulley shafts, kinetic networks, dye, and casings. Sable, Bits ’N Bobs, Flywheel, and Stellar Create Optimization touch some of these same paths. The installed versions still need runtime testing together, especially on moving sublevels and with shaders.
- Gadgets & Gizmos’ Physics Gantry Belt Wheels and Bits ’N Tracks’ Industrial Belt use their own drive systems. Use the standard connector where those systems already accept it.
- Sable reads `data/speleonautics/physics_block_properties/pewen_rubber_block.json`. It sets collision friction to 1.65 and restitution to 0. The damage multiplier applies through Minecraft’s landing hook. Verify separately how Sable reports landings on moving sublevels.
- A Schematicannon skips a reinforced span above the configured limit. A launched belt waits for its destination span to load and for a conflicting belt to be cleared. Schematic placement uses Create’s existing casing transfer.

## Placeholder assets

Paths are relative to `src/main/resources`.

- `assets/speleonautics/textures/item/pewen_rubber.png` and `assets/speleonautics/textures/item/reinforced_belt_connector.png` are 16 × 16 item sprites. Their models are under `assets/speleonautics/models/item/`.
- `assets/speleonautics/textures/block/pewen_rubber_block.png` is the 16 × 16 storage block texture. Its block model, item model, and blockstate are under `assets/speleonautics/models/block/`, `assets/speleonautics/models/item/`, and `assets/speleonautics/blockstates/`.
- The two `speleonautics:block/reinforced_belt/` sprite aliases are in `assets/minecraft/atlases/blocks.json`. They point to Create’s installed brown straight and diagonal sprites. To use your own belt art, add two PNGs and change each alias’s `resource` while keeping its `sprite` ID. Keep the pixel dimensions and scrolling sheet layout of the corresponding Create original. Create supplies the pulley, casing, and belt geometry at runtime.
- `assets/speleonautics/ponder/reinforced_belt.nbt` contains a 54 × 5 checkerboard for the 50-segment demonstration. The drive shafts and two meshing cogwheels sit at the far end. The Depot sits at the near end. See the [Ponder guide](ponder.md) for scene layout and playback.

## Manual in-game checklist

| Test | Expected result |
| --- | --- |
| Find Pewen Rubber, its storage block, and both connectors in JEI and the creative inventory. | The rubber and reinforced connector are in **Speleonautics**. The block is in **Speleonautics Building Blocks**. Search finds all three additions. The reinforced connector uses Create-style tooltips. |
| Run the slime recipe in a Mixer with exactly 100 mB water, then repeat with 99 mB. Try it with an unlit burner. | A successful batch consumes 2 sap, 1 Lime Dye, and 100 mB water and outputs 4 Slimeballs. With 99 mB the recipe waits. Heat is optional. Create’s dough and Lime Dye recipe still works. |
| Run the charcoal recipe with the Press and Basin cold, then with a heated Blaze Burner. Heat the Mixer with sap and Fern Thatch as a separate batch. | The heated Press makes 4 Rubber. The cold Press waits. The heated Mixer still makes Insulating Resin from sap and thatch. |
| Process each listed plant in a Millstone and then in Crushing Wheels. Craft Flytrap by hand and craft Fern Thatch. | Both machines give the dye yields above. The hand recipe still produces one Red Dye. Fern Thatch keeps its existing recipe. |
| Craft and unpack multiple storage blocks. Drop onto rubber and onto stone from the same height without armor, Resistance, or Feather Falling. Try a mob or item as well. | The 9-to-1 conversion reverses exactly. A fall onto rubber deals about one quarter of the unarmored stone damage, subject to integer rounding. An entity landing on the block settles without a rebound. |
| Compare rubber, stone, and ice as contact surfaces on comparable Sable sublevels. Test a fall onto rubber on a stationary structure and again while moving. | Rubber has more grip and no rebound from its Sable contact material. Check that the moving sublevel landing also uses the rubber block’s damage multiplier. |
| In the full pack, make each batch in the tables and look it up alongside the original. Repeat recipe loading in a profile without Diesel Generators or Offroad, keeping the project’s required mods. | Every batch matches its listed cost and quantity. Original recipes remain available. Missing optional addons remove their alternatives without a recipe-loading error. |
| In Survival, link shafts using both hands in separate trials. Try horizontal, vertical, diagonal, and sideways orientations, opposite shaft speeds, and an obstructed path. Cancel a selection by sneak-right-clicking. | Native orientation and speed rules still apply. The preview follows the selected connector. A successful new run consumes one reinforced connector. Invalid routes consume none. |
| On a loaded route, try 2, 160, and 161 segments. Try the standard belt at 20 and 21 segments with the pack default. Change the reinforced limit to 8 and rejoin the world. | Reinforced runs accept 2 and 160 and reject 161. The pack’s standard belt accepts 20 and rejects 21. An existing long belt stays intact at the lower limit. New or length-increasing edits respect 8. Engineer’s Goggles show the current length and limit. |
| Select a shaft with a reinforced connector, then aim at a nearby solid block or at a second shaft. Try straight and 45-degree runs of 46, 47, and 160 segments. | The preview follows Create’s green and red dust trail and snaps to a belt direction while targeting a solid block. The nearby dust turns green for a valid, loaded route and red for an invalid route within range. Connecting successfully consumes one connector in Survival. |
| Follow an item past 64 blocks from the controller while staying beside a loaded 160-segment belt. Repeat from the other end and on an inclined belt. | The item stays visible while the camera is near the belt and facing it. |
| Extend a reinforced belt, split it with a Wrench, and rejoin the two pieces. Repeat with a missing shaft or connector. Try attaching a standard section or using a standard connector. | Extension spends one reinforced connector. Splitting uses a reinforced connector and any required shafts. Merging joins the reinforced pieces and returns the shafts for the removed junction. Rejected mixed-tier or unaffordable edits leave the belt and inventory intact. |
| Try the reinforced connector on two Gadgets & Gizmos Physics Gantry Belt Wheels, and try it in Bits ’N Tracks’ original Industrial Belt recipe. | Both still require their conventional connector. The reinforced connector is left in the inventory. |
| Pick-block and break a reinforced pulley endpoint and a middle segment. Repeat with belt inventory in transit and with an explosion. | Pick-block and belt drops are reinforced connectors. Shaft and cargo behavior follow native belt cleanup. Neighboring standard belts and independent reinforced belts stay intact. |
| Cross several chunk boundaries and try edits with the far end unloaded. Feed items into the run, unload a middle chunk, save and reload, then load the complete route. | Unloaded spans refuse placement and edits before spending materials. Items pause and resume without conversion, duplication, or loss. A destructive break clears the rest of its span across chunk boundaries. |
| Transfer items from a funnel to Create machinery along a horizontal and inclined belt. Reverse rotation. Add and remove Andesite and Brass Casings, then dye and wash the run. | Transport and rotation follow Create’s behavior. Washing restores the brown placeholder. Casings and dyed colors retain their native behavior. |
| Use a Schematicannon to place a reinforced belt. Start with an unloaded end, then load the complete destination. Repeat over the configured limit or with a conflicting standard belt on the route. | The requirement uses the reinforced connector and the finished belt keeps its tier and casings. The projectile waits for a clear, loaded span. Over-limit reinforced belts are skipped. A conflicting standard belt keeps its tier. |
| Assemble a short reinforced conveyor on a Sable sublevel. Try it while stationary, translating, and turning. Compare Flywheel rendering with the fallback renderer, then enable the pack’s shader and optimization settings. | Check speed, carried items, casings, and scrolling surfaces against a standard belt. Look for missing sprites, misaligned items, or incorrect culling at chunk seams. |
| Hold Ponder on the reinforced connector and find it under Kinetic Relays and Logistics. Play, replay, and seek through the scene at GUI scale 4. Hover over a shaft or the Depot after a camera move. | The placement cues hit both shafts. The camera pans out to the second shaft, then follows Pewen Rubber back along the 50-segment belt to the Depot. Captions and hover targets stay aligned after panning and seeking. |
| Open a Mechanical Incubator and the Insulating Resin Ponder. | Their existing recipes, automation, and Ponder entries continue to work. |
