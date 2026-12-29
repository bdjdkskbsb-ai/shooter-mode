# NPC standing appearance integration (stage 2, draft)

Base: `741666c4ac47b5d1a491f6884afc687d2e2e6398` (#76). This stage wires the approved standing presets into existing NPC appearance data and the existing client texture getter. The model layer remains the same as the previous neutral PLAYER UV preview. The existing model geometry, other render layers, animation method and original faction texture fallback are unchanged. No player skin, default/random assignment, equipment, entity behavior, or new command/UI is added.

- The mod-owned NPC defines exactly one additional synchronized String accessor, empty by default. The server-thread setter accepts only the three stable IDs; a client invocation or invalid choice must not change current data.
- The sole versioned save key is `ShooterNpcAppearanceV1` (NBT string). Known IDs persist exactly. Missing, incorrectly typed or unrecognized values render the original faction resource, not an invented cosmetic assignment. Generic A fallback from stage 1 remains available only through the separate legacy-resource helper for other explicitly reviewed contexts.
- Client texture lookup consumes only the synchronized recognized preset and cached approved ResourceLocations. There is no game UUID, player identity, name, or faction-based selection of new skins.
- This stage does not expose an assignment UI or command and does not choose a skin for new/legacy NPCs automatically. A server-side fixture can invoke the validated setter solely to exercise explicit A/B/C in QA.

**Release blocker:** this adds a vanilla entity metadata accessor. No custom packet or project network-protocol file is changed in this stacked draft; simultaneous new/old connections must be prohibited before integration. A deliberate protocol-version separation and mixed-version denial tests are required in the unified release candidate. No merge or release based on this draft alone.

## QA plan and current limits

1. Standalone Java 17: `sh qa/cosmetics/run-npc-checks.sh`, then `sh qa/cosmetics/run-checks.sh`. Checks strict assignment and saved-ID handling; it does not exercise NBT or the renderer. These commands are not yet run in this draft's read-only environment.
2. Build the exact stacked candidate in supported Forge 1.20.1/JDK17; confirm the SRG serializer and save/read symbols and no changed production paths outside appearance-only source additions.
3. On a disposable offline server/profile with the same exact build on clients, assign A/B/C explicitly to separate fictional NPCs from a controlled server-only fixture. Capture actual visuals from front/back/sides, verify that each is distinct on two observers, and verify that an unassigned NPC of each existing visual type retains its original texture and existing rendering unaffected.
4. Verify no state change on invalid/null/case/whitespace/path-like IDs and client setter calls. Verify typed, missing and malformed NBT handling, persistence across entity unload/reload and clean server restart, and correct appearance on late join and after retracking. Record exact commit/JAR SHA and logs.
5. Verify live setter update to A→B→C with multiple clients, then a full disconnection/reconnection. Ensure no appearance or state crosses between entity instances.
6. Verify both directions of mixed-version network rejection after integrating the deliberate protocol change. No actual game or full-modpack testing has been done for this stage.
