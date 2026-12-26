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
    private static final Map<String, StarterShop.Offer> CATALOG = catalog();

    private WarehouseIntegrity() {}

    private static Map<String, StarterShop.Offer> catalog() {
        Map<String, StarterShop.Offer> result = new LinkedHashMap<>();
        for (StarterShop.Offer offer : StarterShop.catalogOffers()) result.put(offer.id(), offer);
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
        StarterShop.Offer offer = CATALOG.get(id);
        return offer != null && n > 0 && n <= offer.max();
    }

    /** Safe display projection only; malformed rows are not clamped or rewritten. */
    static Map<String, Integer> read(CompoundTag root) {
        Map<String, Integer> result = new LinkedHashMap<>();
        CompoundTag stock = root.m_128469_(STOCK);
        for (String id : CATALOG.keySet()) {
            if (stock.m_128425_(id, 3) && countValid(id, stock.m_128451_(id)))
                result.put(id, stock.m_128451_(id));
        }
        return result;
    }

    /** Only a frozen, server-authored catalog descriptor may define an owned row. */
    private static CompoundTag descriptor(StarterShop.Offer offer) {
        WarehouseGrid.Size size = WarehouseGrid.catalogSize(offer.id());
        CompoundTag tag = new CompoundTag();
        tag.m_128405_("version", StarterShop.descriptorVersion(offer.id()));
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
        for (String id : ids) result.m_128365_(id, descriptor(CATALOG.get(id)));
        return result;
    }

    private static boolean knownPosition(String id) {
        return CATALOG.containsKey(id) || id.matches("@[1-9][1-9]_(?:[0-4][0-9]|5[0-3])");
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

    static String structuralReason(CompoundTag root) {
        if (!compoundOrAbsent(root, STOCK)) return "STOCK";
        if (!compoundOrAbsent(root, DESCRIPTORS)) return "DESCRIPTOR";
        if (!compoundOrAbsent(root, StartupWarehouse.GRID)) return "GRID";
        if (!PersonalStock.available(root)) return "STORED";
        Map<String, Integer> counts = read(root);
        CompoundTag stock = root.m_128469_(STOCK);
        if (counts.size() > StartupWarehouse.MAX_ROWS) return "LIMIT";
        if (!countsValid(counts) || !stock.m_128431_().equals(counts.keySet())) return "STOCK";
        // Only original legacy rows ever existed without a sidecar. New rows must have the exact committed descriptor.
        if (root.m_128441_(DESCRIPTORS)) {
            if (!root.m_128469_(DESCRIPTORS).equals(descriptors(counts.keySet()))) return "DESCRIPTOR";
        } else if (counts.keySet().stream().anyMatch(id -> !StarterShop.knownLegacy(id))) return "DESCRIPTOR";
        Set<String> ids = new LinkedHashSet<>(counts.keySet());
        ids.addAll(PersonalStock.ids(root));
        CompoundTag grid = root.m_128469_(StartupWarehouse.GRID);
        Map<String, WarehouseGrid.Pos> anchors = new LinkedHashMap<>();
        Map<String, WarehouseGrid.Pos> stale = new LinkedHashMap<>();
        for (String id : grid.m_128431_()) {
            if (!knownPosition(id) || !grid.m_128425_(id, 3)) return "GRID";
            WarehouseGrid.Pos pos = WarehouseGrid.Pos.decode(grid.m_128451_(id));
            if (pos == null || !WarehouseGrid.valid(Map.of(id, pos))) return "GRID";
            if (ids.contains(id)) anchors.put(id, pos);
            else if (StarterShop.knownLegacy(id)) stale.put(id, pos); // only catalog withdrawal is proven to leave stale positions
            else return "GRID";
        }
        if (counts.keySet().stream().anyMatch(id -> !StarterShop.knownLegacy(id) && !anchors.containsKey(id))) return "GRID";
        if (!WarehouseGrid.valid(anchors)) return "GRID";
        // Alpha122 left a position after final withdrawal of a known catalog row. Such an
        // unowned valid legacy position is harmless only if it does not conflict with owned anchors.
        for (var entry : stale.entrySet()) {
            Map<String, WarehouseGrid.Pos> check = new LinkedHashMap<>(anchors);
            check.put(entry.getKey(), entry.getValue());
            if (!WarehouseGrid.valid(check)) return "GRID";
        }
        Map<String, WarehouseGrid.Pos> projected = placements(root, counts);
        return projected.keySet().equals(ids) && WarehouseGrid.valid(projected)
            && projected.entrySet().containsAll(anchors.entrySet()) ? "OK" : "GRID";
    }

    static boolean mutable(CompoundTag root) {
        return structuralReason(root).equals("OK") && available(read(root));
    }

    /** Narrow purchase-only eligibility. Unlike legacy display/migration, every row
     * must already have an exact descriptor and an actual, complete reserved anchor.
     * Empty means no selective authorization (including any uncertainty). */
    static Set<String> selectiveLockedRows(CompoundTag root, Set<String> live) {
        if (!structuralReason(root).equals("OK")) return Set.of();
        Map<String, Integer> counts = read(root);
        Set<String> missing = new LinkedHashSet<>(counts.keySet());
        missing.removeAll(live);
        if (missing.isEmpty() || !root.m_128425_(DESCRIPTORS, 10)
            || !root.m_128469_(DESCRIPTORS).equals(descriptors(counts.keySet()))) return Set.of();
        Set<String> ids = new LinkedHashSet<>(counts.keySet());
        ids.addAll(PersonalStock.ids(root));
        CompoundTag grid = root.m_128469_(StartupWarehouse.GRID);
        if (!root.m_128425_(StartupWarehouse.GRID, 10) || !grid.m_128431_().equals(ids)) return Set.of();
        // structuralReason already checked types, bounds, collisions and exact stored shape.
        return Set.copyOf(missing);
    }

    // Explicit, already-existing ordinary catalog/stored identities. Repositioning
    // under a warehouse lock never grants permission to any other item class.
    private static final Set<String> MOVE_CATALOG = Set.of("bread","ration","apple","carrot","baked-potato",
        "cooked-chicken","cooked-pork","cooked-cod","cooked-salmon","cooked-mutton","beetroot","dried-kelp","cookie","pumpkin-pie");
    private static final Set<String> MOVE_STORED = Set.of("minecraft:bread","minecraft:cooked_beef","minecraft:apple",
        "minecraft:carrot","minecraft:baked_potato","minecraft:cooked_chicken","minecraft:cooked_porkchop",
        "minecraft:cooked_cod","minecraft:cooked_salmon","minecraft:cooked_mutton","minecraft:beetroot",
        "minecraft:dried_kelp","minecraft:cookie","minecraft:pumpkin_pie","minecraft:paper","minecraft:wooden_hoe");

    static boolean ordinaryMoveCatalog(String id) { return MOVE_CATALOG.contains(id) && StarterShop.knownPurchasable(id); }
    static boolean ordinaryMoveStored(String item) { return MOVE_STORED.contains(item); }

    static Set<String> selectiveMoveRows(CompoundTag root, Set<String> live) {
        try {
            if (selectiveLockedRows(root, live).isEmpty()) return Set.of();
            Set<String> result = new LinkedHashSet<>();
            for (String id : read(root).keySet())
                if (live.contains(id) && ordinaryMoveCatalog(id)) result.add(id);
            result.addAll(PersonalStock.selectiveMoveStored(root));
            return result.size() <= 54 ? Set.copyOf(result) : Set.of();
        } catch (RuntimeException unavailable) {
            return Set.of();
        }
    }

    /** Reposition only a single existing ordinary row in the complete committed
     * locked partition. No repack, replacement, stack reconstruction or general seal. */
    static boolean sealSelectiveMove(CompoundTag before, CompoundTag next, String id, int n,
                                     WarehouseGrid.Pos from, WarehouseGrid.Pos to, Set<String> live) {
        if (!before.equals(next) || from == null || to == null || from.equals(to)) return false;
        Set<String> movable = selectiveMoveRows(before, live);
        Set<String> missing = selectiveLockedRows(before, live);
        if (!movable.contains(id) || missing.isEmpty() || missing.contains(id)) return false;
        Map<String,Integer> counts = read(before);
        Map<String,WarehouseGrid.Pos> positions = placements(before, counts);
        CompoundTag grid = before.m_128469_(StartupWarehouse.GRID).m_6426_();
        if (!grid.m_128425_(id,3) || grid.m_128451_(id) != from.encode() || !from.equals(positions.get(id))
            || n < 1 || PersonalStock.count(before,id,counts.getOrDefault(id,0)) != n
            || !WarehouseGrid.canMove(positions,id,to)) return false;
        Map<String,WarehouseGrid.Pos> target = new LinkedHashMap<>(positions);
        target.put(id,to);
        for (String key : grid.m_128431_())
            if (!key.equals(id) && target.get(key).encode() != grid.m_128451_(key)) return false;
        grid.m_128405_(id,to.encode());
        CompoundTag checked = before.m_6426_();
        checked.m_128365_(StartupWarehouse.GRID,grid);
        if (!selectiveLockedRows(checked,live).equals(missing) || !selectiveMoveRows(checked,live).equals(movable)
            || !placements(checked,counts).equals(target)) return false;
        CompoundTag unchanged=checked.m_6426_();
        unchanged.m_128365_(StartupWarehouse.GRID,before.m_128469_(StartupWarehouse.GRID).m_6426_());
        if (!unchanged.equals(before)) return false;
        next.m_128365_(StartupWarehouse.GRID,grid);
        return true;
    }

    /** Dedicated purchase-only seal; never grants permission to an ordinary warehouse route.
     * Preserve every existing raw descriptor and anchor, including unavailable rows and
     * stored personal items. Append only new trusted purchases in genuinely free cells. */
    static boolean sealSelectivePurchase(CompoundTag before, CompoundTag next, Map<String, Integer> counts,
                                         Map<String, WarehouseGrid.Pos> positions, Set<String> live) {
        Set<String> missing = selectiveLockedRows(before, live);
        if (missing.isEmpty() || !before.equals(next) || !countsValid(counts)) return false;
        Map<String, Integer> old = read(before);
        if (!counts.keySet().containsAll(old.keySet())) return false;
        Set<String> ids = new LinkedHashSet<>(counts.keySet());
        ids.addAll(PersonalStock.ids(before));
        if (!positions.keySet().equals(ids) || !WarehouseGrid.valid(positions)) return false;
        CompoundTag stock = before.m_128469_(STOCK).m_6426_();
        CompoundTag descriptions = before.m_128469_(DESCRIPTORS).m_6426_();
        CompoundTag grid = before.m_128469_(StartupWarehouse.GRID).m_6426_();
        for (String id : grid.m_128431_()) {
            if (positions.get(id) == null || positions.get(id).encode() != grid.m_128451_(id)) return false;
        }
        boolean changed = false;
        for (var entry : counts.entrySet()) {
            String id = entry.getKey();
            int previous = old.getOrDefault(id, 0), n = entry.getValue();
            if (previous == n) continue;
            if (n <= previous || !live.contains(id) || !StarterShop.knownPurchasable(id)) return false;
            changed = true;
            stock.m_128405_(id, n);
            if (previous == 0) {
                descriptions.m_128365_(id, descriptor(CATALOG.get(id)));
                grid.m_128405_(id, positions.get(id).encode());
            }
        }
        if (!changed) return false;
        CompoundTag checked = before.m_6426_();
        checked.m_128365_(STOCK, stock);
        checked.m_128365_(DESCRIPTORS, descriptions);
        checked.m_128365_(StartupWarehouse.GRID, grid);
        if (!selectiveLockedRows(checked, live).equals(missing) || !read(checked).equals(counts)
            || !placements(checked, counts).equals(positions)) return false;
        for (String id : missing) {
            if (!stock.m_128423_(id).equals(before.m_128469_(STOCK).m_128423_(id))
                || !descriptions.m_128423_(id).equals(before.m_128469_(DESCRIPTORS).m_128423_(id))
                || !grid.m_128423_(id).equals(before.m_128469_(StartupWarehouse.GRID).m_128423_(id))) return false;
        }
        if (!java.util.Objects.equals(raw(checked, PersonalStock.KEY), raw(before, PersonalStock.KEY))) return false;
        next.m_128365_(STOCK, stock);
        next.m_128365_(DESCRIPTORS, descriptions);
        next.m_128365_(StartupWarehouse.GRID, grid);
        return true;
    }

    /** Read-only, bounded presentation. Raw untrusted data never crosses this view. */
    static void describe(CompoundTag root, com.google.gson.JsonObject response) {
        var view = new com.google.gson.JsonObject();
        var rows = new com.google.gson.JsonArray();
        var gridView = new com.google.gson.JsonObject();
        var stockView = new com.google.gson.JsonObject();
        String reason = structuralReason(root);
        boolean purchaseWhileLocked = false;
        var moveRows = new com.google.gson.JsonArray();
        if (reason.equals("OK")) {
            Map<String, Integer> counts = read(root);
            Set<String> live;
            try {
                live = counts.isEmpty() ? Set.of() : StarterShop.available().keySet();
            } catch (RuntimeException unavailable) {
                live = null;
                reason = "AVAILABILITY";
            }
            if (live != null) {
                CompoundTag actual = root.m_128469_(StartupWarehouse.GRID);
                Map<String, WarehouseGrid.Pos> positions = placements(root, counts);
                positions.forEach((id, pos) -> gridView.addProperty(id, pos.encode()));
                for (var entry : counts.entrySet()) {
                    String id = entry.getKey();
                    StarterShop.Offer offer = CATALOG.get(id);
                    WarehouseGrid.Size size = WarehouseGrid.catalogSize(id);
                    boolean usable = live.contains(id);
                    if (!usable) reason = "UNAVAILABLE";
                    var row = new com.google.gson.JsonObject();
                    row.addProperty("id", id);
                    row.addProperty("version", StarterShop.descriptorVersion(id));
                    row.addProperty("max", offer.max());
                    row.addProperty("price", offer.price());
                    row.addProperty("n", entry.getValue());
                    row.addProperty("units", offer.units());
                    row.addProperty("w", size.w());
                    row.addProperty("h", size.h());
                    row.addProperty("item", offer.item());
                    row.addProperty("category", offer.group());
                    row.addProperty("anchor", actual.m_128425_(id, 3) ? actual.m_128451_(id) : 0);
                    row.addProperty("display", positions.get(id).encode());
                    row.addProperty("available", usable);
                    rows.add(row);
                    stockView.addProperty(id, entry.getValue());
                }
                purchaseWhileLocked = reason.equals("UNAVAILABLE") && !selectiveLockedRows(root, live).isEmpty();
                if (purchaseWhileLocked) selectiveMoveRows(root,live).stream().sorted().forEach(moveRows::add);
            }
        }
        boolean hidden = !reason.equals("OK") && !reason.equals("UNAVAILABLE");
        if (hidden) response.add("stored", new com.google.gson.JsonObject());
        else PersonalStock.describe(root, response);
        view.addProperty("reason", reason);
        view.addProperty("hidden", hidden);
        view.addProperty("purchaseWhileLocked", purchaseWhileLocked);
        view.add("moveRows",moveRows);
        view.add("rows", rows);
        response.add("warehouseView", view);
        response.add("stock", stockView);
        response.add("stockGrid", gridView);
        response.addProperty("stockLocked", !reason.equals("OK"));
    }

    static boolean availabilityHidden(com.google.gson.JsonObject response) {
        return response.has("warehouseView") && response.getAsJsonObject("warehouseView").get("reason").getAsString().equals("AVAILABILITY");
    }

    /** Projection-only failure: preserve a more specific structural quarantine reason
     * and omit all catalog/warehouse data, without touching saved tags or mutation gates. */
    static void hideAvailability(com.google.gson.JsonObject response) {
        if (!response.has("warehouseView")) return;
        var view = response.getAsJsonObject("warehouseView");
        if (!view.get("hidden").getAsBoolean()) view.addProperty("reason", "AVAILABILITY");
        view.addProperty("hidden", true);
        view.addProperty("purchaseWhileLocked", false);
        view.add("moveRows",new com.google.gson.JsonArray());
        view.add("rows", new com.google.gson.JsonArray());
        response.add("stock", new com.google.gson.JsonObject());
        response.add("stockGrid", new com.google.gson.JsonObject());
        response.add("stored", new com.google.gson.JsonObject());
        response.add("ownedOffers", new com.google.gson.JsonArray());
        response.add("catalogHeader", CatalogBrowse.unavailableHeader());
        response.addProperty("stockLocked", true);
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
