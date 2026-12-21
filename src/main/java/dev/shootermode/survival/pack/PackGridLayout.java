package dev.shootermode.survival.pack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

final class PackGridLayout {
    static final String KEY = "GridLayoutV1";

    private PackGridLayout() {
    }

    static UUID id(int i) {
        return new UUID(0L, i + 1L);
    }

    static Optional<List<PackGridRules.Entry>> migrate(int i, Map<Integer, PackGridRules.Size> map) {
        if (!validSlots(i, map)) {
            return Optional.empty();
        } else {
            ArrayList arrayList = new ArrayList();
            var arrayList1 = new ArrayList<>(new TreeMap<>(map).entrySet());
            arrayList1.sort((entry1, entry2) -> Integer.compare(area((PackGridRules.Size)entry2.getValue()), area((PackGridRules.Size)entry1.getValue())));

            for (Entry entry : arrayList1) {
                Optional optional = PackGridRules.find(i, arrayList, id((Integer)entry.getKey()), (PackGridRules.Size)entry.getValue(), false);
                if (optional.isEmpty()) {
                    optional = PackGridRules.find(i, arrayList, id((Integer)entry.getKey()), (PackGridRules.Size)entry.getValue(), true);
                }

                if (optional.isEmpty()) {
                    return Optional.empty();
                }

                arrayList.add((PackGridRules.Entry)optional.get());
            }

            return Optional.of(List.copyOf(arrayList));
        }
    }

    static Optional<List<PackGridRules.Entry>> read(int i, CompoundTag compoundTag, Map<Integer, PackGridRules.Size> map) {
        if (validSlots(i, map) && compoundTag.m_128423_("GridLayoutV1") instanceof ListTag listTag && listTag.size() == map.size()) {
            ArrayList arrayList = new ArrayList();

            for (Tag tag : listTag) {
                if (tag instanceof CompoundTag compoundTag1
                    && compoundTag1.m_128425_("slot", 3)
                    && compoundTag1.m_128425_("x", 3)
                    && compoundTag1.m_128425_("y", 3)
                    && compoundTag1.m_128425_("r", 1)) {
                    int j = compoundTag1.m_128451_("slot");
                    byte b = compoundTag1.m_128445_("r");
                    PackGridRules.Size size = (PackGridRules.Size)map.get(j);
                    if (size != null && b >= 0 && b <= 1) {
                        arrayList.add(new PackGridRules.Entry(id(j), compoundTag1.m_128451_("x"), compoundTag1.m_128451_("y"), size, b == 1));
                        continue;
                    }

                    return Optional.empty();
                }

                return Optional.empty();
            }

            return PackGridRules.valid(i, arrayList) ? Optional.of(List.copyOf(arrayList)) : Optional.empty();
        } else {
            return Optional.empty();
        }
    }

    static Optional<CompoundTag> write(int i, CompoundTag compoundTag, Map<Integer, PackGridRules.Size> map, List<PackGridRules.Entry> list) {
        if (validSlots(i, map) && PackGridRules.valid(i, list) && map.size() == list.size()) {
            ListTag listTag = new ListTag();

            for (PackGridRules.Entry entry : list) {
                long l = entry.id().getLeastSignificantBits();
                if (entry.id().getMostSignificantBits() != 0L || l < 1L || l > i * 9) {
                    return Optional.empty();
                }

                int j = (int)l - 1;
                if (!entry.size().equals(map.get(j))) {
                    return Optional.empty();
                }

                CompoundTag compoundTag1 = new CompoundTag();
                compoundTag1.m_128405_("slot", j);
                compoundTag1.m_128405_("x", entry.column());
                compoundTag1.m_128405_("y", entry.row());
                compoundTag1.m_128379_("r", entry.rotated());
                listTag.add(compoundTag1);
            }

            CompoundTag compoundTag2 = compoundTag.m_6426_();
            compoundTag2.m_128365_("GridLayoutV1", listTag);
            return Optional.of(compoundTag2);
        } else {
            return Optional.empty();
        }
    }

    private static boolean validSlots(int i, Map<Integer, PackGridRules.Size> map) {
        if ((i == 3 || i == 4) && map != null && map.size() <= i * 9) {
            for (Entry entry : map.entrySet()) {
                if (entry.getKey() == null || (Integer)entry.getKey() < 0 || (Integer)entry.getKey() >= i * 9 || entry.getValue() == null) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static int area(PackGridRules.Size size) {
        return size.width() * size.height();
    }
}
