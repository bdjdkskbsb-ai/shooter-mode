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

    /** Per-entity gate. Reading any saved record closes it, even for legacy NPCs without a key. */
    public static final class Birth {
        private boolean pending = true;

        public void restored() {
            pending = false;
        }

        public Optional<AppearancePreset> onAdded(boolean server, String current, java.util.function.IntUnaryOperator draw) {
            if (!server || !pending) return Optional.empty();
            pending = false;
            if (!UNASSIGNED.equals(current)) return Optional.empty();
            return Optional.of(switch (draw.applyAsInt(3)) {
                case 0 -> AppearancePreset.SURVEYOR;
                case 1 -> AppearancePreset.TRAIL_COURIER;
                case 2 -> AppearancePreset.WORKSHOP_TRAVELER;
                default -> throw new IllegalArgumentException("Expected cosmetic index 0..2");
            });
        }
    }
}
