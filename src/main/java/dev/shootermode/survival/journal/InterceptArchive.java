package dev.shootermode.survival.journal;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

final class InterceptArchive {
    static final int LIMIT = 48;
    private final LinkedHashMap<UUID, InterceptArchive.Entry> entries = new LinkedHashMap<>();

    boolean record(InterceptArchive.Entry entry) {
        if (entry != null
            && entry.id != null
            && !entry.label.isBlank()
            && entry.label.length() <= 80
            && !entry.body.isBlank()
            && entry.body.length() <= 1024
            && entry.received >= 0L
            && entry.frequency >= 400
            && entry.frequency <= 499
            && ("cache".equals(entry.clip) && entry.channel >= 1 && entry.channel <= 4 || "post".equals(entry.clip) && entry.channel == 5)) {
            if (this.entries.putIfAbsent(entry.id, entry) != null) {
                return false;
            } else {
                if (this.entries.size() > 48) {
                    this.entries.remove(this.entries.keySet().iterator().next());
                }

                return true;
            }
        } else {
            return false;
        }
    }

    JsonArray response() {
        JsonArray jsonArray = new JsonArray();
        ArrayList arrayList = new ArrayList<>(this.entries.values());

        for (int i = arrayList.size() - 1; i >= 0; i--) {
            InterceptArchive.Entry entry = (InterceptArchive.Entry)arrayList.get(i);
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("id", entry.id.toString());
            jsonObject.addProperty("label", entry.label);
            jsonObject.addProperty("body", entry.body);
            jsonObject.addProperty("clip", entry.clip);
            jsonObject.addProperty("channel", entry.channel);
            jsonObject.addProperty("frequency", entry.frequency);
            jsonObject.addProperty("received", entry.received);
            jsonArray.add(jsonObject);
        }

        return jsonArray;
    }

    ListTag save() {
        ListTag listTag = new ListTag();

        for (InterceptArchive.Entry entry : this.entries.values()) {
            CompoundTag compoundTag = new CompoundTag();
            compoundTag.m_128362_("id", entry.id);
            compoundTag.m_128359_("label", entry.label);
            compoundTag.m_128359_("body", entry.body);
            compoundTag.m_128359_("clip", entry.clip);
            compoundTag.m_128405_("channel", entry.channel);
            compoundTag.m_128405_("frequency", entry.frequency);
            compoundTag.m_128356_("received", entry.received);
            listTag.add(compoundTag);
        }

        return listTag;
    }

    void restore(ListTag listTag) {
        for (int i = Math.max(0, listTag.size() - 48); i < listTag.size(); i++) {
            CompoundTag compoundTag = listTag.m_128728_(i);

            try {
                if (compoundTag.m_128403_("id")) {
                    this.record(
                        new InterceptArchive.Entry(
                            compoundTag.m_128342_("id"),
                            compoundTag.m_128461_("label"),
                            compoundTag.m_128461_("body"),
                            compoundTag.m_128461_("clip"),
                            compoundTag.m_128451_("channel"),
                            compoundTag.m_128451_("frequency"),
                            compoundTag.m_128454_("received")
                        )
                    );
                }
            } catch (IllegalArgumentException illegalArgumentException) {
            }
        }
    }

    record Entry(UUID id, String label, String body, String clip, int channel, int frequency, long received) {
    }
}
