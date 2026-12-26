package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

public final class RecoveryMarks extends SavedData {
    static final String KEY = "shootermode_lost_packs_v1";
    private final Map<UUID, RecoveryMarks.Mark> marks = new LinkedHashMap<>();

    static RecoveryMarks of(ServerLevel serverLevel) {
        return serverLevel.m_8895_().m_164861_(RecoveryMarks::load, RecoveryMarks::new, "shootermode_lost_packs_v1");
    }

    static RecoveryMarks load(CompoundTag compoundTag) {
        RecoveryMarks recoveryMarks = new RecoveryMarks();
        Tag tag = compoundTag.m_128423_("Bags");
        if (tag instanceof ListTag) {
            for (Tag tag1 : (ListTag)tag) {
                if (tag1 instanceof CompoundTag compoundTag1
                    && compoundTag1.m_128403_("Id")
                    && compoundTag1.m_128403_("Owner")
                    && compoundTag1.m_128425_("X", 3)
                    && compoundTag1.m_128425_("Z", 3)) {
                    recoveryMarks.marks
                        .put(
                            compoundTag1.m_128342_("Id"),
                            new RecoveryMarks.Mark(compoundTag1.m_128342_("Owner"), compoundTag1.m_128451_("X"), compoundTag1.m_128451_("Z"))
                        );
                }
            }
        }

        return recoveryMarks;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        ListTag listTag = new ListTag();
        this.marks.forEach((uUID, mark) -> {
            CompoundTag compoundTag1 = new CompoundTag();
            compoundTag1.m_128362_("Id", uUID);
            compoundTag1.m_128362_("Owner", mark.owner);
            compoundTag1.m_128405_("X", mark.x);
            compoundTag1.m_128405_("Z", mark.z);
            listTag.add(compoundTag1);
        });
        compoundTag.m_128365_("Bags", listTag);
        return compoundTag;
    }

    void note(UUID uUID, UUID uUID1, BlockPos blockPos) {
        RecoveryMarks.Mark mark = new RecoveryMarks.Mark(uUID1, blockPos.m_123341_(), blockPos.m_123343_());
        if (!mark.equals(this.marks.put(uUID, mark))) {
            this.m_77762_();
        }
    }

    void forget(UUID uUID) {
        if (this.marks.remove(uUID) != null) {
            this.m_77762_();
        }
    }

    public static void append(ServerPlayer serverPlayer, JsonArray jsonArray) {
        if (Reentry.inScope(serverPlayer)) {
            UUID uUID = serverPlayer.m_20148_();
            of(serverPlayer.m_284548_()).marks.forEach((uUID2, mark) -> {
                if (uUID.equals(mark.owner)) {
                    JsonObject jsonObject = new JsonObject();
                    jsonObject.addProperty("id", uUID2.toString());
                    jsonObject.addProperty("kind", "marker");
                    jsonObject.addProperty("label", "Потерянные вещи");
                    jsonObject.addProperty("x", mark.x);
                    jsonObject.addProperty("z", mark.z);
                    jsonObject.addProperty("dim", "minecraft:overworld");
                    jsonObject.addProperty("exact", true);
                    jsonObject.addProperty("radius", 0);
                    jsonObject.addProperty("body", "ПКМ — открыть. Рюкзак на земле: Shift+ПКМ. Вещи тела — из меню. Лут доступен всем.");
                    jsonArray.add(jsonObject);
                }
            });
        }
    }

    private record Mark(UUID owner, int x, int z) {
    }
}
