# Mechanical Incubator

Open **Mechanical Incubation** under Speleonautics in the Ponder Index, or hover over a Rotating Nest, Humidity Fan, Insulated Casing or Insulated Glass Panel and hold the Ponder key (`W` by default). **Hatching Eggs in the Mechanical Incubator** demonstrates construction, connections, incubation, imprinting, and overheating with a Subterranodon egg. The nest and fan show Create’s **Kinetic Stress Impact** in their item tooltips. Engineer’s Goggles reveal the numeric impact per RPM.

Build the 3 × 3 floor and roof around the Rotating Nest using 17 full-block Insulated Casings. The floor and roof leave two clear blocks of interior height. The two middle layers each have twelve wall slots, three per side. Fill the 24 slots with 23 Insulated Glass Panels and one Humidity Fan. The thin panes sit flush against the 3 × 3 interior. Leave the interior clear at both heights, with one egg block directly above the nest. Wrench at least one fitted panel to make an access door.

Each chamber layer viewed from above. `P` is a wall slot, `.` is the clear 3 × 3 interior, and spaces are unused. Replace exactly one `P` in the two layers with the fan. The nest is under the center.

```text
 PPP
P...P
P...P
P...P
 PPP
```

All four walls need their glass on the inside edge of the wall block. Place the first panel from outside looking toward the chamber as you would with Create’s Copycat Panel. Check that the glass lies against the floor/roof edge. While holding another panel, aim near an existing panel’s edge for Create’s directional arrow and textured ghost. Each extension follows the same plane and orientation. Sneak-place to start a differently oriented row. Ordinary panels also support floor, ceiling and waterlogged placement.

Install the full-block Humidity Fan in any wall slot with its blades pointing inward. Placing it above, below or beside a fitted panel in the same wall points the blades toward the chamber. Connect the shaft at the rear. Feed water through an available top, bottom or side face. Power the nest from below. Right-click an access panel or power any connected access panel with redstone to open the group. A 3×2 access group opens the full wall. An open access panel unseals a formed machine. A missing or misaligned panel reports an invalid wall. If your fan is outside a completed wall, move it into the wall slot and recover that panel.

An optimal starter arrangement uses two heated Blaze Burners plus two passive sources, 64 RPM at the nest and 32 RPM at the fan. Heat sources go only directly below the nine positions of the base. The central position normally holds the nest drive, leaving eight positions for heaters. Wear Engineer’s Goggles and look at any casing, wall panel, fan, or nest in a formed chamber. The overlay shows boiler-style Temperature and Humidity gauges, plus Progress for a viable batch and Cooking when the eggs overheat. Short warnings appear as needed. If the structure breaks, look at the nest for the specific problem. Attach a Display Link or comparator to an exterior panel for readout with the chamber closed. Display Links can read progress, temperature, humidity, species, egg count, estimated time, status and cooking progress. To cook eggs, sustain excessive chamber temperature. Cooking operates even with the nest unpowered.

For exterior Atlatitan release, configure both center panels of the same wall as a vertical door, preferably opposite the fan. Provide a flat landing area starting four blocks outward from the center of the nest and extending through seven blocks. Allow at least five blocks of clear width and two blocks of clear height around the landing position. Once the batch is ready, open both panels. For other species, hatch in the sealed chamber and open the double-height door to remove the juveniles.

## Crafting

Mix two Pewen Sap and one Fern Thatch in a Basin under a Mechanical Mixer with a heated Blaze Burner to make one Insulating Resin. Apply one Insulating Resin to one Copper Casing to make one Insulated Casing. Create’s item application works in-world and also runs through a Deployer.

A dash is an empty crafting-grid cell.

| Output | Top row | Middle row | Bottom row |
| --- | --- | --- | --- |
| 4 Insulated Glass Panels | – / Insulating Resin / – | Copper Sheet / Glass Pane / Copper Sheet | – / – / – |
| Rotating Nest | – / Fern Thatch / – | – / Insulated Casing / – | – / Shaft / – |
| Humidity Fan | – / Shaft / – | Fluid Pipe / Insulated Casing / Fluid Tank | – / Propeller / – |

Pewen Sap and Fern Thatch come from Alex’s Caves. Glass Pane is `minecraft:glass_pane`. Insulating Resin is `speleonautics:insulating_resin` and Insulated Casing is `speleonautics:incubator_casing`. The remaining ingredients are Create items. Cooked eggs use the incubator’s heat exposure mechanic.

## Species and food

A cooked egg is a single edible block item. Target a surface to place it or use it while aiming into the air to eat. Small variants can be placed as clutches of up to four, with one drop per egg on ordinary survival breakage. The original viable egg items are stackable to 64 in the inspected port. The smaller cooked stack caps and nutrition values follow the proposed balance. Alex’s Caves’ cooked dinosaur chop provides 7 food and a 0.35 saturation modifier as a point of reference.

| Species | Mechanical imprinting food | Feedings | Cooked nutrition | Saturation modifier | Cooked stack |
| --- | --- | ---: | ---: | ---: | ---: |
| Subterranodon | `alexscaves:trilocaris_tail` or `alexscaves:cooked_trilocaris_tail` | 1 | 4 | 0.6 | 16 |
| Vallumraptor | `alexscaves:dinosaur_nugget` | 2 | 5 | 0.6 | 16 |
| Grottoceratops | `alexscaves:tree_star` | 3 | 7 | 0.7 | 8 |
| Tremorsaurus | `alexscaves:serene_salad` | 2 | 8 | 0.8 | 4 |
| Relicheirus | `alexscaves:primordial_soup` | 3 | 9 | 0.8 | 4 |
| Atlatitan | `alexscaves:serene_salad` | 5 | 12 | 0.9 | 1 |

The first correct feeding locks the candidate for that juvenile’s imprinting window. Disconnecting does not release the claim. Progress expires upon maturation, effect expiration or prior taming. Naturally tameable species retain their native command controls. For Grottoceratops, Relicheirus and Atlatitan, crouch-use an empty hand as the owner to toggle follow and stay. These three use ordinary navigation with no owner teleport. The incubator adds no mount interaction. Owner UUID and tame status use the existing entity data, while the attachment handles eligibility and the feeding claim.

## Balance and server configuration

NeoForge writes `speleonautics-incubator.toml` to the world’s server config folder. Defaults use game ticks at 20 TPS. Environment checks continue with the nest stopped, while incubation progress uses effective Create RPM after overstress. Configuration changes to stress values apply when Create refreshes its kinetic network.

| Setting | Defaults and behavior |
| --- | --- |
| `baselineTicks` | 108,000 ticks, or 90 minutes before multipliers |
| `minimumNestRpm`, `minimumFanRpm` | 8 RPM each, both directions |
| `kineticMultipliers` | 0, 1.5, 2, 3, 4, 4.5, 5 at 0, 8, 16, 32, 64, 128, 256 RPM. Linear interpolation with a cap at the final point |
| `nestStress`, `fanStress` | 4 and 2 SU per RPM. At recommended RPM, the machine uses 256 + 64 = 320 SU |
| `visualReduction` | Defaults to `1.0`, so the top and egg turn together at input RPM. They follow signed nest RPM during warmup and climate pauses, and stop when power is cut or a viable batch is ready to hatch. Set this to `1.0` in existing configs to use the new default |
| `passiveHeat`, `heatedHeat`, `superheatedHeat` | 1, 2, 3. Create’s boiler heater API distinguishes passive, active and stronger active heat. Unrecognized sources contribute zero |
| `heatOverrides` | `["alexscaves:primal_magma=1"]`. Override by block ID, including all states of that block |
| `temperatureThresholds` | 1, 4, 7, 10 normalized chamber heat units for warm, optimal, high and excessive |
| `temperatureMultipliers` | 0, 0.65, 1.25, 0.5, 0 for cold, warm, optimal, high and excessive. Excessive always stops normal incubation |
| `heatingUnitsPerTick`, `coolingUnitsPerTick`, `openCoolingFactor` | 0.009, 0.006 and ×4. From zero, the chamber reaches a target of six in about 33 seconds |
| `humidityTarget`, `ambientHumidity` | 70% at rated fan speed or below, and 15% ambient |
| `fanRatedRpm`, `fanSaturationRpm` | 32 and 96 RPM. Above the rated speed the target rises linearly to 100% at saturation. Either direction gives the same target |
| `humidityRecoveryPerTick`, `humidityLossPerTick` | 0.23 percentage points per tick at 32 RPM before loss. Baseline loss is 0.025 per tick, ×4 when unsealed or unformed and ×3 when excessively hot. Fan RPM has diminishing returns |
| `humidityMultipliers` | 0, 0.5, 0.8, 1, 0.8, 0.5 at 0%, 20%, 40%, 60%, 81% and 91% |
| `waterTankCapacity`, `waterPerSecond` | 1,000 mB, at most 10 mB/s. The fan meters fractional consumption and supplies only the water demand of humidification |
| `overheatGraceTicks`, `cookingTicks`, `thermalRecoveryPerTick` | 200-tick grace, 1,200-tick cooking, 0.5 exposure ticks recovered per tick below excessive. Residual heat can continue cooking after a door opens |
| `imprintableTicks` | 24,000 active effect ticks, also limited by juvenile status |
| `imprinting.<species>.foods`, `imprinting.<species>.count` | Registry ID list and feeding count, with defaults in the species table |

| Nest RPM | Approximate time at optimal heat and humidity |
| ---: | ---: |
| 8 | 48 min |
| 16 | 36 min |
| 32 | 24 min |
| 64 | 18 min |
| 128 | 16 min |
| 256 | 14 min 24 s |

| Fan RPM | Target humidity | Incubation rate relative to optimal humidity |
| ---: | ---: | ---: |
| 8–32 | 70% | 100% |
| 48 | 77.5% | 100% |
| 64 | 85% | 80% |
| 80 | 92.5% | 50% |
| 96+ | 100% | 50% |

At 64 nest RPM with optimal heat, the same batch takes about 18 minutes at 70% humidity, 22 minutes 30 seconds at 85%, and 36 minutes at 100%. Reducing the fan speed lowers the target immediately and lets excess humidity dissipate gradually. The goggles humidity bar turns gold at 81%.

The controller multiplies the kinetic, temperature and humidity factors. Ages, incubation, cooling and cooking are tick-based. Unloaded chamber chunks suspend simulation. Opening or breaking the chamber preserves the viable batch’s progress. Replacing an egg or changing the clutch size resets the batch and restores stage zero once conditions allow. The comparator outputs 0 with no batch, 1–14 for a viable batch, and 15 after successful hatching or for a cooked batch. A completed egg still awaiting a hatch location reports 14. Overheating keeps the comparator at the viable batch’s incubation value until cooking finishes.

## Integration and architecture

The project targets Minecraft 1.21.1, NeoForge 21.1.235, Java 21, and Parchment 2024.11.17. The project’s Gradle dependencies resolve Create 6.0.10-280, Sable 2.0.4, Sable Companion 1.6.0, Simulated 1.3.0, Veil 4.3.2, Ponder 1.0.82+mc1.21.1, Flywheel 1.0.6 and Registrate MC1.21-1.3.0+67 for compilation. The inspected Create No Bounds CurseForge pack uses NeoForge 21.1.266, Create 6.0.10, Sable 2.0.6, and the Create Aeronautics 1.3.3 bundle with Aeronautics, Simulated and Offroad all at 1.3.3. Its dinosaur implementation is **Alex’s Caves Neo 2.0.4**, CurseForge project 1613404, file 9585102, with Citadel 2.7.1. Compilation uses the project’s pinned dependencies.

- Registration uses the mod’s existing deferred block, item, block entity and attachment registries. Creative tab population picks up the new block items. NeoForge provides the config, beneficial effect, fluid capabilities and imprinting events. Vanilla block entity update tags serve client visuals and readings. The dedicated server does not load the client renderer.
- `IncubatorStructure` validates the geometry on changes and once per second as a fallback. The nest checks the exact placed panel orientation and normalizes only the casing states after validating the layout. Overlap checks give the earlier center priority by Y, then Z, then X. An access panel can unseal a valid chamber. Only access panels have a block entity for client animation. The fan shares one water tank across the four faces around its shaft axis. The two end faces are used for the blade outlet and the kinetic shaft.
- The Create integration follows `KineticBlock`, `HorizontalKineticBlock`, `IBE` and `KineticBlockEntity` from its bearings and fan. Stress uses `BlockStressValues.IMPACTS`. Heat uses `BoilerHeater.findHeat`, as does the boiler’s own floor scan. The water tank uses the same block fluid capability consumed by Create pipe networks. The tooltip uses Create’s goggles formatting and block proxy API, so formed structural blocks show the nest’s readout without additional block entities. Eight registered `SingleLineDisplaySource` options attach to the nest or its wall panels. Wall panels relay comparator output, and the bound fan relays the nest’s goggles readout.
- The Alex’s Caves egg block uses `HATCH` and `NEEDS_PLAYER`, and both small eggs use `EGGS`. Natural growth succeeds on roughly one in ten random ticks over Fern Thatch and one in twenty over other viable supports, with three stages and a possible 15-block player proximity requirement. Amber, Amber Monoliths and ice preserve eggs through the port’s support-block tag. The nest intercepts natural random ticks only for the six supported eggs directly above it. At default random tick speed, the theoretical mean is approximately 34 minutes on Fern Thatch and 68 minutes on ordinary support, while eligible and continuously ticking.
- The port creates a newborn of the registered type, sets age to −24,000, and skips `finalizeSpawn` on a natural hatch. Mechanical hatching mirrors that initialization, stages, particles and sound, with collision checks and a rollback if a join is canceled. It omits the automatic nearby-player tame used by Tremorsaurus, Subterranodon and Vallumraptor. Those three keep native ownership and commands. All six inherit `TamableAnimal`, including Atlatitan via `SauropodBaseEntity`. The remaining species gain basic follow and stay through an attachment and one navigation goal.
- The foods follow verified interaction patterns. Both tails tame Subterranodon naturally and cod breeds it. A stunned Tremorsaurus can be tamed with salad and a tame Tremorsaurus breeds with dinosaur chops. Vallumraptors breed on nuggets once tamed and naturally tame with salad while relaxed. Tree Stars breed Grottoceratops, Relicheirus and Atlatitan. Soup stimulates Relicheirus tree-pushing and salad triggers an adult Atlatitan interaction. The latter two are intentional imprinting foods.
- `IncubatorEggRandomTickMixin` targets Alex’s Caves Neo’s inherited dinosaur egg random tick. `IncubatorBlockChangeMixin` observes successful `LevelChunk#setBlockState` changes, including same-species removal/replacement, count changes and mixed update flags. It treats moving placements into empty space as potential transfers, leaving batch identity verification to the nest’s next tick.
- Placeholder models follow Create’s hinged frames, metallic seams and rotating components. The egg wrapper uses NeoForge model data to suppress the static egg mesh above a nest, and a regular block entity renderer draws the original model with its state-specific quads, light and stable position seed. The platform and propeller are separately baked models. Create’s fan uses specialized Flywheel visuals with a fallback renderer. This feature registers a conventional renderer so changing egg states travel through one rendering path.

## Limits and adaptations

Atlatitan’s juvenile body is approximately 0.75 × 1.20 blocks, scaled from a 5 × 8 block adult. The port also gives it seven separately positioned neck, head and tail parts. The body fits inside, while the extended multipart form calls for additional clearance. Mechanical Atlatitans therefore hatch into a collision-checked exterior bay after incubation reaches 100% and a full center doorway opens. Hatchlings retain their dependency-defined size. Tremorsaurus and Relicheirus juveniles use 0.25 scale and fit on the nest. Smaller clutches use separate positions for each baby. For a large hatchling still inside at maturity, the machine looks for an exterior position with adult clearance. If the adult body would intersect the structure and no safe exit is available, the final age transition waits for clearance. The effect expires on its own clock.

Sable 2.0.x stores assembled blocks in plot coordinates, ticks those plot block entities, copies their NBT on movement, and provides a logical pose for point transforms. Its Create bridge has specific boiler, fluid and collision hooks. A transformed center is insufficient to verify the complete world-space clearance of a tilted chamber, a multipart hatchling and a batch of upright entity hitboxes. Formation and gameplay are therefore paused in Sable plots. The static implementation resumes from surviving saved data after disassembly and revalidation. Transfer ordering, the Sable pause, and disassembly recovery need the manual tests. Spawning on stationary or moving Sable structures, including the Tremorsaurus harness, is unsupported.

Fixed panes use Create’s omnidirectional connected textures. Only coplanar fixed panes of the same orientation join. The translucent amber glass remains visible between the copper borders. Access panels use their own copper stiles, latch and two folding leaves. The leaves fold toward the header, or toward the sill for the lower pane of a stacked pair. Client animation follows the existing open state over ten ticks. Saved doors from older versions use static poses until their next state update creates an animation block entity. The Ponder storyboard scripts its own block states, animation, particles and hatchling in a client preview. Sodium and Flywheel render interactions need the pack’s manual tests.

## Replacing the placeholder art

The asset root is `src/main/resources/assets/speleonautics`. Block models live under `models/block/`. Minecraft loads `blockstates/incubator_casing.json`, `blockstates/incubator_panel.json` and their matching `models/item/` entries by registry ID. Those entries point to the Insulated Casing and Insulated Glass Panel models.

- All casing faces use `incubator_casing.png` and connect through `incubator_casing_connected.png`. When reskinning the 16 × 16 casing sprite, update the connected sheet with an 8 × 8 grid of 16 × 16 tiles in Create’s omnidirectional layout. Tile (0, 0) is the isolated face.
- Panel parts are in `models/block/insulated_glass_panel/`. Open `frame.json` and `glass.json` in Blockbench for the fixed pane. The blockstate rotates the 3/16-deep pane onto all six faces. The item shares these parts and centers them at two pixels of depth. The fixed frame and glass have separate 8 × 8 Create-style atlases in `textures/block/insulated_glass_panel_*_connected.png`. Keep the pane UVs aligned to the full block face. The access leaves use `door_hinged_*.json` and `door_free_*.json`, with the fold joints at Y16/Z2 and Y8/Z1 in model pixels.
- The nest housing and inventory model inherit Create’s Mechanical Bearing templates. Open `models/block/rotating_nest/top.json` directly in Blockbench to edit the rotating top’s geometry and UVs. The top uses `rotating_nest_top.png` for the plate, `rotating_nest_fern_bedding.png` for the raised bedding, and `rotating_nest_thatch_side.png` for the sloped sides. The renderer uses a cutout layer for the thatch. The inventory model uses the plate and gearbox textures. The top pivots around X/Z 8 and the egg model starts at Y 16. The shaft uses Create’s half-shaft model facing down.
- Open `models/block/humidity_fan/block.json` in Blockbench for the fan housing and `windows.json` in the same folder for the translucent panes. The placed and inventory models reference both files. The inventory tank is empty. Both views use Create’s Encased Fan propeller and half-shaft, with a pivot at X/Y 8 for the placed fan. The animated water surface follows the tank’s synced fill fraction from Y 5 to Y 11 in the north-facing pose. Keep the side windows aligned with that range when editing the housing.
- The cooked eggs use editable copies of the intact egg assets from Alex’s Caves Neo 2.0.4, originally by Alexthe668 and Noonyeyz. Open `models/block/egg/cooked_*_egg*.json` in Blockbench to edit the block geometry. The corresponding PNGs are in `textures/block/egg/`, and the separate inventory sprites are in `textures/item/`. Keep the Subterranodon and Vallumraptor models labeled `_1` through `_4` and their `eggs` state entries. [Alex’s Caves source](https://github.com/AlexModGuy/AlexsCaves)

## Verification

Java 21 compilation passed against the project’s cached, pinned classpath with the configured Mixin 0.8.7 annotation processor. A standalone smoke check validated the default config, all six target incubation durations, reverse and intermediate RPM, the 256 RPM cap, excessive temperature behavior, gradual heating and ventilation, cooking exposure and the 320 SU operating point. Static resource validation covered the full resource JSON set, incubator block models, all panel states, recipes, loot quantities, external registry references, textures, and expanded mod metadata. A standalone wall check exercised all six Copycat Panel collision shapes, all 24 wall positions, the 120 alternative facings, all 24 fan mounts and the four fluid ports for each orientation, and open-door sealing. Create’s recipe codecs decoded the resin and casing recipes, and a standalone check exercised all 47 reachable connected-texture patterns. Recheck the straight panel ghost and casing connections with the rendering mods enabled. Both Mixin targets were confirmed against the pinned NeoForge jar and the installed Alex’s Caves Neo jar.

The Gradle wrapper could not start in this environment because its file-lock service requires a socket the sandbox denies. The Java-compiled classes, generated Mixin refmap and expanded resources were packaged directly as `build/libs/speleonautics-1.0.0.jar`. Minecraft, a dedicated server and game-backed tests were never started. Rendering in the actual pack, physical door and hatchling collision, pipe behavior at the exterior fan’s four water faces, Create network and UI interactions, multiplayer synchronization, and Sable transfer recovery require in-game verification.

## File inventory

Created source files under `src/main/java/com/speleonautics/incubator/` are `CookedEggBlock.java`, `DinosaurHatching.java`, `DinosaurImprinting.java`, `HumidityFanBlock.java`, `HumidityFanBlockEntity.java`, `IncubatorCasingBlock.java`, `IncubatorClimate.java`, `IncubatorConfig.java`, `IncubatorContent.java`, `IncubatorDisplaySource.java`, `IncubatorDoors.java`, `IncubatorPanelBlock.java`, `IncubatorPanelPlacement.java`, `IncubatorStructure.java`, `RotatingNestBlock.java`, `RotatingNestBlockEntity.java`, `Species.java`, `client/IncubatorCasingTextures.java` and `client/IncubatorRenderers.java`. The two files in the existing Mixin package are `IncubatorBlockChangeMixin.java` and `IncubatorEggRandomTickMixin.java`.

Created resources follow the following inventory.

- `assets/speleonautics/blockstates/`, `assets/speleonautics/models/item/` and `data/speleonautics/loot_table/blocks/` each gain JSON for `incubator_casing`, `incubator_panel`, `rotating_nest`, `humidity_fan` and all six `cooked_<species>_egg` IDs.
- `data/speleonautics/recipe/` gains JSON for the four construction IDs and `mixing/insulating_resin.json`. The resin item model and texture are under `models/item/` and `textures/item/`.
- The casing model is `models/block/insulated_casing.json`. The panel parts are in `models/block/insulated_glass_panel/`, and the cooked egg models are in `models/block/egg/`. The nest housing and top are at `models/block/rotating_nest.json` and `models/block/rotating_nest/top.json`. The fan’s housing, panes and composite definitions are in `models/block/humidity_fan/`.
- `assets/speleonautics/textures/block/` contains the `insulated_casing*.png` and `insulated_glass_panel_*.png` texture sets, the shared `insulated_gearbox.png` texture, and the `rotating_nest_*.png` textures. The cooked egg block and item PNGs are in `textures/block/egg/` and `textures/item/`. `assets/speleonautics/textures/mob_effect/imprintable.png` is the effect icon.
- `assets/speleonautics/ponder/mechanical_incubator.nbt` holds the incubator schematic. The three harness and package tutorials share the checkerboard in `ponder/field_work.nbt` and build their props in the storyboard.

Modified existing files are `src/main/java/com/speleonautics/Speleonautics.java`, `src/main/java/com/speleonautics/entities/ModAttachments.java`, `src/main/resources/META-INF/neoforge.mods.toml`, `src/main/resources/speleonautics.mixins.json` and `src/main/resources/assets/speleonautics/lang/en_us.json`. The implementation guide and [manual test checklist](mechanical-incubator-manual-tests.md) are new.
