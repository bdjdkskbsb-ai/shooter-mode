package dev.shootermode.survival;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Purchased rows are owned, even when their registered item is temporarily unavailable.
 * Stage A deliberately locks warehouse edits when any owned row cannot be represented safely. */
final class WarehouseIntegrity {
    static final String STOCK = "shootermode_survival_warehouse_v1";
    static final String DESCRIPTORS = "shootermode_survival_warehouse_descriptors_v1";
    static final String LOCK = "Предмет на складе недоступен. Склад сохранён.";
    private static final Map<String, StarterShop.Offer> LEGACY = legacy();

    private WarehouseIntegrity() {}

    private static Map<String, StarterShop.Offer> legacy() {
        Map<String, StarterShop.Offer> result = new LinkedHashMap<>();
        for (StarterShop.Offer offer : StarterShop.legacyOffers()) result.put(offer.id(), offer);
        return java.util.Collections.unmodifiableMap(result);
    }

    /** Exact raw types, absence, and values, not the visible projection. */
    record Snapshot(Tag stock, Tag descriptors, Tag grid, Tag stored) {}

    private static Tag raw(CompoundTag root, String key) {
        Tag tag = root.m_128423_(key);
        return tag == null ? null : tag.m_6426_();
    }

    static Snapshot snapshot(CompoundTag root) {
        return new Snapshot(raw(root, STOCK), raw(root, DESCRIPTORS), raw(root, StartupWarehouse.GRID), raw(root, PersonalStock.KEY));
    }

    private static boolean compoundOrAbsent(CompoundTag root, String key) {
        return !root.m_128441_(key) || root.m_128425_(key, 10);
    }

    private static boolean countValid(String id, int n) {
        StarterShop.Offer offer = LEGACY.get(id);
        return offer != null && n > 0 && n <= offer.max();
    }

    /** Safe display projection only; malformed rows are not clamped or rewritten. */
    static Map<String, Integer> read(CompoundTag root) {
        Map<String, Integer> result = new LinkedHashMap<>();
        CompoundTag stock = root.m_128469_(STOCK);
        for (String id : LEGACY.keySet()) {
            if (stock.m_128425_(id, 3) && countValid(id, stock.m_128451_(id)))
                result.put(id, stock.m_128451_(id));
        }
        return result;
    }

    /** Only the frozen, server-authored legacy catalog may define a row. */
    private static CompoundTag descriptor(StarterShop.Offer offer) {
        WarehouseGrid.Size size = WarehouseGrid.legacySize(offer.id());
        CompoundTag tag = new CompoundTag();
        tag.m_128405_("version", 1);
        tag.m_128359_("id", offer.id());
        tag.m_128359_("item", offer.item());
        tag.m_128359_("category", offer.group());
        tag.m_128405_("price", offer.price());
        tag.m_128405_("units", offer.units());
        tag.m_128405_("max", offer.max());
        tag.m_128405_("width", size.w());
        tag.m_128405_("height", size.h());
        return tag;
    }

    private static CompoundTag descriptors(Set<String> ids) {
        CompoundTag result = new CompoundTag();
        for (String id : ids) result.m_128365_(id, descriptor(LEGACY.get(id)));
        return result;
    }

    private static boolean knownPosition(String id) {
        return LEGACY.containsKey(id) || id.matches("@[1-9][1-9]_(?:[0-4][0-9]|5[0-3])");
    }

    /** Keep all actual legacy anchors. Missing anchors may be placed in free cells, never by repacking. */
    static Map<String, WarehouseGrid.Pos> placements(CompoundTag root, Map<String, Integer> counts) {
        Set<String> owned = new LinkedHashSet<>(read(root).keySet());
        Set<String> stored = PersonalStock.ids(root);
        owned.addAll(stored);
        Set<String> ids = new LinkedHashSet<>(counts.keySet());
        ids.addAll(stored);
        Map<String, WarehouseGrid.Pos> anchors = new LinkedHashMap<>();
        CompoundTag grid = root.m_128469_(StartupWarehouse.GRID);
        for (String id : ids) {
            // An unowned stale position is not a reservation for a newly purchased row.
            if (!owned.contains(id) || !grid.m_128425_(id, 3)) continue;
            WarehouseGrid.Pos pos = WarehouseGrid.Pos.decode(grid.m_128451_(id));
            if (pos != null) anchors.put(id, pos);
        }
        return WarehouseGrid.preserve(ids, anchors);
    }

    private static boolean countsValid(Map<String, Integer> counts) {
        return counts.size() <= StartupWarehouse.MAX_ROWS
            && counts.entrySet().stream().allMatch(e -> e.getValue() != null && countValid(e.getKey(), e.getValue()));
    }

    private static boolean available(Map<String, Integer> counts) {
        try {
            return counts.isEmpty() || StarterShop.available().keySet().containsAll(counts.keySet());
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    static boolean mutable(CompoundTag root) {
        if (!compoundOrAbsent(root, STOCK) || !compoundOrAbsent(root, DESCRIPTORS)
            || !compoundOrAbsent(root, StartupWarehouse.GRID) || !PersonalStock.available(root)) return false;
        Map<String, Integer> counts = read(root);
        CompoundTag stock = root.m_128469_(STOCK);
        if (!countsValid(counts) || !stock.m_128431_().equals(counts.keySet()) || !available(counts)) return false;
        // Missing sidecar means an old save; a present partial, changed or unknown sidecar is quarantined.
        if (root.m_128441_(DESCRIPTORS) && !root.m_128469_(DESCRIPTORS).equals(descriptors(counts.keySet()))) return false;
        Set<String> ids = new LinkedHashSet<>(counts.keySet());
        ids.addAll(PersonalStock.ids(root));
        CompoundTag grid = root.m_128469_(StartupWarehouse.GRID);
        Map<String, WarehouseGrid.Pos> anchors = new LinkedHashMap<>();
        Map<String, WarehouseGrid.Pos> stale = new LinkedHashMap<>();
        for (String id : grid.m_128431_()) {
            if (!knownPosition(id) || !grid.m_128425_(id, 3)) return false;
            WarehouseGrid.Pos pos = WarehouseGrid.Pos.decode(grid.m_128451_(id));
            if (pos == null || !WarehouseGrid.valid(Map.of(id, pos))) return false;
            if (ids.contains(id)) anchors.put(id, pos);
            else if (LEGACY.containsKey(id)) stale.put(id, pos); // only catalog withdrawal is proven to leave stale positions
            else return false;
        }
        if (!WarehouseGrid.valid(anchors)) return false;
        // Alpha122 left a position after final withdrawal of a known catalog row. Such an
        // unowned valid legacy position is harmless only if it does not conflict with owned anchors.
        for (var entry : stale.entrySet()) {
            Map<String, WarehouseGrid.Pos> check = new LinkedHashMap<>(anchors);
            check.put(entry.getKey(), entry.getValue());
            if (!WarehouseGrid.valid(check)) return false;
        }
        Map<String, WarehouseGrid.Pos> projected = placements(root, counts);
        return projected.keySet().equals(ids) && WarehouseGrid.valid(projected)
            && projected.entrySet().containsAll(anchors.entrySet());
    }

    /** Call on a detached, prevalidated transaction copy only; write all three warehouse keys together.
     * The caller alone may commit this copy, after checking the original raw snapshot and other sources. */
    static boolean seal(CompoundTag next, Map<String, Integer> counts, Map<String, WarehouseGrid.Pos> positions) {
        if (!countsValid(counts) || !available(counts) || !PersonalStock.available(next)) return false;
        Set<String> ids = new LinkedHashSet<>(counts.keySet());
        ids.addAll(PersonalStock.ids(next));
        if (!positions.keySet().equals(ids) || !WarehouseGrid.valid(positions)) return false;
        CompoundTag stock = new CompoundTag();
        counts.forEach(stock::m_128405_);
        CompoundTag grid = new CompoundTag();
        positions.forEach((id, pos) -> grid.m_128405_(id, pos.encode()));
        CompoundTag checked = next.m_6426_();
        checked.m_128365_(STOCK, stock);
        checked.m_128365_(DESCRIPTORS, descriptors(counts.keySet()));
        checked.m_128365_(StartupWarehouse.GRID, grid);
        if (!mutable(checked) || !read(checked).equals(counts) || !placements(checked, counts).equals(positions)) return false;
        next.m_128365_(STOCK, checked.m_128469_(STOCK));
        next.m_128365_(DESCRIPTORS, checked.m_128469_(DESCRIPTORS));
        next.m_128365_(StartupWarehouse.GRID, checked.m_128469_(StartupWarehouse.GRID));
        return true;
    }
}
