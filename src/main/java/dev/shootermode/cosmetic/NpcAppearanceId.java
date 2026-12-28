package dev.shootermode.cosmetic;

import java.util.Optional;

/** Versioned cosmetic ID only; no player identity, faction or game-state inference. */
public final class NpcAppearanceId {
    private NpcAppearanceId() {}

    public static final String SAVE_KEY = "ShooterNpcAppearanceV1";
    public static final String UNASSIGNED = "";

    /** Same whitelist for explicit assignment and a synchronized value. An absent choice stays absent. */
    public static Optional<AppearancePreset> assignedPreset(String id) {
        return AppearancePreset.forExplicitChoice(id);
    }

    /** A missing, wrongly typed or unrecognized record retains the original NPC visual. */
    public static String readStored(boolean stringTag, String rawId) {
        if (!stringTag) return UNASSIGNED;
        return assignedPreset(rawId).map(AppearancePreset::id).orElse(UNASSIGNED);
    }
}
