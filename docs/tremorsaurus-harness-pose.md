# Tremorsaurus harness pose

The harness uses the Tremorsaurus’s torso to drive the physical Sable deck. Sitting lowers both the deck and the dinosaur’s collision box so players can build in the space it clears.

## Findings

- The previous deck followed the dinosaur’s feet with a height offset derived from the hitbox. It could only rotate around the vertical axis. The visible harness already inherited the animated body transform, which made the two surfaces move independently. [Harness renderer](../src/main/java/com/speleonautics/compat/harness/TremorsaurusHarnessLayer.java#L61)
- The mounted model uses 16 model pixels per block. The deck consists of eight starter panels in a 3×3 footprint with a front-center seat opening. The Blockbench marker at `[0, 62.5, 0]` marks the torso-relative anchor. The physical deck sits 14 model pixels above that anchor throughout the motion. [Blockbench model](../src/main/model_sources/tremorsaurus_harness.bbmodel)
- Alex’s Caves Neo 2.0.4 exposes interpolated sit progress on the entity. The sitting animation lowers the torso by 18 model pixels and shifts it longitudinally by one pixel at full progress. The normal walk adds body bob, yaw, and roll. Terrain leg articulation also affects body height. The model applies these during rendering, so the visible body transform includes client interpolation. The existing rider position calculation already reads leg heights from entity-side state.
- Sable 2.0.4 and 2.0.6 expose quaternion rigid-body poses, interpolated render poses, and an oriented-box overlap test. These cover physical tilt and the terrain and dismount checks.
- Minecraft checks entity bounding boxes during block placement. Sable projects those boxes into the tilted deck’s local space. That projection can be conservative around the edges. A shorter feet-anchored box clears vertical room above the seated torso and keeps the full width.

## Implementation

1. The server derives the mount from the dinosaur’s heading, gait, leg height, and accepted sit progress. The client aligns the torso and the visible harness to the interpolated Sable deck. The motion covers walking, turning, sitting, and standing, with bounded gait pitch and roll. [Torso pose](../src/main/java/com/speleonautics/compat/harness/HarnessTorsoPose.java) · [Renderer](../src/main/java/com/speleonautics/compat/harness/HarnessTorsoRenderer.java)
2. Collision checks sweep the transformed deck and cargo through translations and turns. The server checks the full sit or stand transition before beginning, then checks each step. It holds the last safe pose on obstruction and shows the owner an action-bar message. [Terrain sweep](../src/main/java/com/speleonautics/compat/harness/HarnessTerrainCollision.java) · [Carrier updates](../src/main/java/com/speleonautics/compat/harness/HarnessSubLevelManager.java)
3. The seated box shrinks by up to 18 model pixels at normal scale. Standing and mounting from a seated pose check room for the expansion. NeoForge synchronizes the accepted sit progress so the client uses the same collision height and seated animation. [Seated collision](../src/main/java/com/speleonautics/compat/harness/HarnessSeatedCollision.java)
4. Dismounting onto a tilted panel checks clearance for an upright player. The deck saves its full transform and carries its local tilt through portal rebasing. Release starts the remaining build at its carried transform after removing the starter panels. [Dismount](../src/main/java/com/speleonautics/compat/harness/HarnessDismount.java) · [Portal transfer](../src/main/java/com/speleonautics/compat/harness/HarnessPortalTransfer.java)
5. In Follow mode, Citadel finds the route and Speleonautics checks the next three nodes for deck and cargo clearance, including the turn toward each node. The query excludes the carried deck and includes nearby sublevels. If clearance fails, Citadel tries waypoints to either side of the obstruction. The Tremorsaurus waits and retries when those routes fail. It holds position while its owner is aboard. [Follow navigation](../src/main/java/com/speleonautics/compat/harness/HarnessFollowNavigation.java)

## Verification

- The Gradle build and JAR archive integrity check passed.
- Headless checks against Sable 2.0.4 and 2.0.6 passed for 100 pose round trips, seat direction, portal pose rebasing, tilted cargo and intermediate obstructions, seated dimensions, tilted dismount clearance, and pose serialization.
- Follow route checks passed on both Sable versions for open paths, tall cargo under a low ceiling, a collision mid-turn, and a clear detour.
- An isolated Minecraft client reached the title screen on NeoForge 21.1.266 with Sable 2.0.6, Create 6.0.10, Aeronautics 1.3.3, Alex’s Caves Neo 2.0.4, and Citadel 2.7.1. The harness mixins applied successfully.
- Blockbench 5.2.4 opened the project and loaded both textures. The mount marker was present at the expected coordinates and is locked, hidden, and excluded from exports.

## In-game checklist

1. Equip a tamed adult and check that the floor follows the straps while walking and turning in each heading. Ride across uneven terrain, then dismount onto the nearest clear panel.
2. Walk, place, and break blocks on the deck as it moves. Add tall cargo and turn toward a low roof or wall. Confirm the deck stops before contact.
3. Toggle `F3+B`, command the dinosaur to sit, and build in the space above the lowered hitbox. Try a placement inside the hitbox. Place an obstruction in the standing path, then command it to stand. Look for the action-bar warning, clear the obstruction, and confirm the dinosaur stands.
4. Check save and reload, portal travel, and release on death with cargo aboard. With two clients, compare the visible torso, deck, and seated hitbox from both views.
5. Set the dinosaur to Follow and walk away across open ground. Board the deck and confirm it waits, then step off and walk away again. Add tall cargo and lead it past a low opening with a wider route to one side. Block both sides, check that it waits, then reopen a route.

Filter the log for `[Harness]` to find obstruction, save recovery, portal transfer, and release messages. A blocked follow segment identifies the block and its position, or the sublevel ID and plot position when the obstruction is on another build.
