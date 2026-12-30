import dev.shootermode.cosmetic.AppearancePreset;
import dev.shootermode.cosmetic.NpcAppearanceId;

public final class NpcAppearanceIdChecks {
    private static int checks;
    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        check(NpcAppearanceId.SAVE_KEY.equals("ShooterNpcAppearanceV1"), "versioned key");
        check(NpcAppearanceId.UNASSIGNED.isEmpty(), "unassigned is distinct from A");
        for (AppearancePreset preset : AppearancePreset.values()) {
            String id = preset.id();
            check(NpcAppearanceId.assignedPreset(id).orElseThrow() == preset, "exact selection");
            check(NpcAppearanceId.readStored(true, id).equals(id), "exact stored ID");
            check(NpcAppearanceId.readStored(false, id).isEmpty(), "wrong type ignored");
            check(NpcAppearanceId.assignedPreset(NpcAppearanceId.readStored(true, id)).orElseThrow() == preset, "round trip");
        }
        String[] invalid = {null, "", "a", "0", "  ", "surveyor ", "SURVEYOR", "surveyor\\n",
                "../surveyor", "textures/cosmetic/surveyor.png", "shootermode:surveyor", "other",
                "trail_courier\0", "workshop-traveler"};
        for (String id : invalid) {
            check(NpcAppearanceId.assignedPreset(id).isEmpty(), "invalid assignment refused");
            check(NpcAppearanceId.readStored(true, id).isEmpty(), "invalid stored ID unassigned");
            check(NpcAppearanceId.readStored(false, id).isEmpty(), "bad type unassigned");
        }
        check(NpcAppearanceId.assignedPreset(NpcAppearanceId.UNASSIGNED).isEmpty(), "legacy NPC keeps faction visual");
        check(AppearancePreset.forLegacyOrInvalid(null) == AppearancePreset.SURVEYOR, "stage-one generic fallback unchanged");
        java.util.function.IntUnaryOperator never = bound -> { throw new AssertionError("Unexpected redraw"); };
        String[] approved = {"surveyor", "trail_courier", "workshop_traveler"};
        for (int i = 0; i < approved.length; i++) {
            int index = i;
            var birth = new NpcAppearanceId.Birth();
            check(birth.onAdded(false, "", never).isEmpty(), "client never draws");
            String chosen = birth.onAdded(true, "", bound -> {
                check(bound == 3, "exactly three choices");
                return index;
            }).orElseThrow().id();
            check(chosen.equals(approved[i]), "stable ID for index");
            check(birth.onAdded(true, "", never).isEmpty(), "re-add cannot redraw");
            check(new NpcAppearanceId.Birth().onAdded(true, chosen, never).isEmpty(), "explicit choice wins");
            var loaded = new NpcAppearanceId.Birth();
            loaded.restored();
            check(loaded.onAdded(true, NpcAppearanceId.readStored(true, chosen), never).isEmpty(), "restore");
        }
        for (String legacy : new String[]{null, "unknown", "", "SURVEYOR"}) {
            var loaded = new NpcAppearanceId.Birth();
            loaded.restored();
            check(loaded.onAdded(true, NpcAppearanceId.readStored(legacy != null, legacy), never).isEmpty(), "legacy fallback");
            check(loaded.onAdded(true, "", never).isEmpty(), "legacy retrack");
        }
        var wrongType = new NpcAppearanceId.Birth();
        wrongType.restored();
        check(wrongType.onAdded(true, NpcAppearanceId.readStored(false, "surveyor"), never).isEmpty(), "wrong NBT type");
        System.out.println("NpcAppearanceId checks=" + checks + " failures=0");
    }
}
