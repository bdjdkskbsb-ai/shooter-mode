package dev.shootermode.cosmetic;

import java.util.Optional;

/** Fixed, fictional cosmetic resources. Independent of entities, identity and game state. */
public enum AppearancePreset {
    SURVEYOR("surveyor"),
    TRAIL_COURIER("trail_courier"),
    WORKSHOP_TRAVELER("workshop_traveler");

    private final String id;

    AppearancePreset(String id) {
        this.id = id;
    }

    /** Stable ASCII identifier; persist the string, never the ordinal. */
    public String id() {
        return id;
    }

    /** Resource path within the shootermode namespace (standard PLAYER UV). */
    public String texturePath() {
        return "textures/cosmetic/" + id + ".png";
    }

    /** Strict validation for a deliberate cosmetic choice; invalid input is rejected. */
    public static Optional<AppearancePreset> forExplicitChoice(String id) {
        for (AppearancePreset preset : values()) {
            if (preset.id.equals(id)) {
                return Optional.of(preset);
            }
        }
        return Optional.empty();
    }

    /** Only for legacy/missing/invalid cosmetic data when an honest fallback is needed. */
    public static AppearancePreset forLegacyOrInvalid(String id) {
        return forExplicitChoice(id).orElse(SURVEYOR);
    }
}
