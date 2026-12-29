# Cosmetic resource and stable ID contract (stage 1)

This additive stage contains only three approved original standing PLAYER UV textures and a small dependency-free Java 17 ID contract. No production NPC renderer or player skin is modified; no entity assignment, persistence, networking, UI or gameplay is implemented. This is a dormant resource layer, **not** a completed appearance integration. Existing textures remain in place.

| Fixed cosmetic ID | Original approved mapped PNG SHA-256 |
| --- | --- |
| `surveyor` | `fec2a40498a4ba42b8f6998aa30d199aa09156eb97b0c1ad20927179190d2d56` |
| `trail_courier` | `d7f212287e49b6d2166bb26619faddaf2a04ad85bf752a524f3519b32c5751ec` |
| `workshop_traveler` | `c6de929aba336169d5011504427294d00522b91c4482c127cc30c2553d1b053f` |

Texture files are byte-for-byte the approved mapped resources (256×256, 8-bit RGBA, exactly 26,112 opaque and 39,424 transparent texels each). They use the standard upright PLAYER UV layout and must not be applied to resting-body geometry without its own verified mapping. All paths live under `assets/shootermode/textures/cosmetic/`.

The contract uses strict exact string IDs, not ordinals or arbitrary resource paths. `forExplicitChoice` rejects invalid/missing choices. `forLegacyOrInvalid` resolves an existing known ID, or returns the honest generic `surveyor` fallback. It is reserved for legacy/invalid data recovery, not user choice submission. No faction, UUID, player identity or other game data is inferred or consumed. Actual selection and persistence must be implemented and tested separately before declaring the integration ready.

Run from any directory: `sh qa/cosmetics/run-checks.sh` (JDK 17+). Compiles the exact standalone contract and tests with `--release 17`, then checks ID handling, canonical resource mapping, approved SHA-256, PNG format and alpha counts. This does not build the full Forge project, test live rendering, test in Minecraft, or certify a release.
