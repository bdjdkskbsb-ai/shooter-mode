package dev.shootermode.survival;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.survival.pack.StartupPack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class StartupWarehouse {
    static final String GRID = "shootermode_survival_warehouse_grid_v1";
    static final int MAX_ROWS = 18;

    private StartupWarehouse() {
    }

    static Map<String, Integer> read(CompoundTag compoundTag) {
        return WarehouseIntegrity.read(compoundTag);
    }

    static Map<String, WarehouseGrid.Pos> placements(CompoundTag compoundTag, Map<String, Integer> map) {
        return WarehouseIntegrity.placements(compoundTag, map);
    }

    static void addStock(JsonObject jsonObject, CompoundTag compoundTag) {
        JsonObject jsonObject1 = new JsonObject();
        Map<String, Integer> map = read(compoundTag);
        // A corrupt (>18 rows) save remains exact on disk, but never expands the bounded wire projection.
        if (map.size() > MAX_ROWS) map = Map.of();

        for (Entry entry : map.entrySet()) {
            jsonObject1.addProperty((String)entry.getKey(), (Number)entry.getValue());
        }

        jsonObject.add("stock", jsonObject1);
        JsonObject jsonObject2 = new JsonObject();
        placements(compoundTag, map).forEach((string, pos) -> jsonObject2.addProperty(string, pos.encode()));
        jsonObject.add("stockGrid", jsonObject2);
        PersonalStock.describe(compoundTag, jsonObject);
        if (!WarehouseIntegrity.mutable(compoundTag)) jsonObject.addProperty("stockLocked", true);
    }

    static String move(ServerPlayer serverPlayer, JsonObject jsonObject, CompoundTag compoundTag) {
        if (!jsonObject.has("move")) {
            return "";
        } else {
            CompoundTag before = compoundTag.m_6426_();
            if (!WarehouseIntegrity.mutable(before)) return WarehouseIntegrity.LOCK;
            JsonElement jsonElement = jsonObject.get("move");
            if (jsonElement != null && jsonElement.isJsonObject()) {
                JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                JsonElement jsonElement1 = jsonObject1.get("id");
                if (jsonObject1.size() == 4 && jsonElement1 != null && jsonElement1.isJsonPrimitive() && jsonElement1.getAsJsonPrimitive().isString()) {
                    String string = jsonElement1.getAsString();
                    if (string.length() > 16) {
                        return "Некорректное перемещение на складе.";
                    } else {
                        WarehouseGrid.Pos pos = WarehouseGrid.Pos.decode(gridCode(jsonObject1, "from"));
                        WarehouseGrid.Pos pos1 = WarehouseGrid.Pos.decode(gridCode(jsonObject1, "to"));
                        var map = read(before);
                        var map1 = placements(before, map);
                        int i = PersonalStock.count(before, string, map.getOrDefault(string, 0));
                        if (i < 1 || pos == null || pos1 == null || !pos.equals(map1.get(string)) || StarterShop.quantity(jsonObject1.get("n")) != i) {
                            return "Склад уже изменился. Положение обновлено.";
                        } else if (!WarehouseGrid.canMove(map1, string, pos1)) {
                            return "Предмет не помещается сюда.";
                        } else {
                            Map<String, WarehouseGrid.Pos> nextPositions = new LinkedHashMap<>(map1);
                            nextPositions.put(string, pos1);
                            CompoundTag next = before.m_6426_();
                            if (!WarehouseIntegrity.seal(next, map, nextPositions)
                                || !before.equals(serverPlayer.getPersistentData().m_128469_(PersonalStock.ROOT))) return WarehouseIntegrity.LOCK;
                            return commitRoot(serverPlayer, before, next) ? "" : WarehouseIntegrity.LOCK;
                        }
                    }
                } else {
                    return "Некорректное перемещение на складе.";
                }
            } else {
                return "Некорректное перемещение на складе.";
            }
        }
    }

    private static int gridCode(JsonObject jsonObject, String string) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
            String string1 = jsonElement.getAsString();
            return string1.length() <= 3 && string1.matches("[1-9][0-9]{0,2}") ? jsonElement.getAsInt() : 0;
        } else {
            return 0;
        }
    }

    static StartupWarehouse.Planned plan(ServerPlayer serverPlayer, JsonObject jsonObject, CompoundTag compoundTag) {
        JsonElement jsonElement = jsonObject.get("take");
        if (jsonElement != null && jsonElement.isJsonObject()) {
            JsonObject jsonObject1 = jsonElement.getAsJsonObject();
            if (jsonObject1.size() > 0 && !WarehouseIntegrity.mutable(compoundTag)) return StartupWarehouse.Planned.no(WarehouseIntegrity.LOCK);
            if (jsonObject1.size() > MAX_ROWS) {
                return StartupWarehouse.Planned.no("Слишком много позиций к выдаче.");
            } else {
                Inventory inventory = serverPlayer.m_150109_();
                var map = read(compoundTag);
                var linkedHashMap = new LinkedHashMap<>(map);
                var map1 = StarterShop.available();

                for (Entry entry : jsonObject1.entrySet()) {
                    if (!map1.containsKey(entry.getKey()) || !map.containsKey(entry.getKey()) || !((JsonElement)entry.getValue()).isJsonObject()) {
                        return StartupWarehouse.Planned.no("Позиции больше нет на складе или она недоступна.");
                    }
                }

                boolean[] bl2 = new boolean[Math.min(40, inventory.m_6643_())];

                for (int n = 0; n < bl2.length; n++) {
                    bl2[n] = !inventory.m_8020_(n).m_41619_();
                }

                ArrayList arrayList1 = new ArrayList();
                LinkedHashMap linkedHashMap1 = new LinkedHashMap();
                ArrayList arrayList = new ArrayList();
                ItemStack itemStack = ItemStack.f_41583_;

                for (StarterShop.Offer offer : map1.values()) {
                    if (jsonObject1.has(offer.id())) {
                        JsonObject jsonObject2 = jsonObject1.getAsJsonObject(offer.id());
                        int i = StarterShop.quantity(jsonObject2.get("n"));
                        if (i > 0 && i <= (Integer)map.get(offer.id())) {
                            JsonElement jsonElement1 = jsonObject2.get("target");
                            if (jsonElement1 != null && jsonElement1.isJsonPrimitive() && jsonElement1.getAsJsonPrimitive().isString()) {
                                String string = jsonElement1.getAsString();
                                boolean bl = jsonObject2.has("slot");
                                int j = -1;
                                boolean bl1 = false;
                                if (bl) {
                                    JsonElement jsonElement2 = jsonObject2.get("slot");
                                    JsonElement jsonElement3 = jsonObject2.get("turn");
                                    if (!jsonElement2.isJsonPrimitive()
                                        || !jsonElement2.getAsJsonPrimitive().isNumber()
                                        || !jsonElement2.getAsString().matches("0|[1-9][0-9]{0,3}")
                                        || jsonElement3 == null
                                        || !jsonElement3.isJsonPrimitive()
                                        || !jsonElement3.getAsJsonPrimitive().isBoolean()) {
                                        return StartupWarehouse.Planned.no("Неверная ячейка.");
                                    }

                                    j = jsonElement2.getAsInt();
                                    bl1 = jsonElement3.getAsBoolean();
                                }

                                if (offer.id().equals("pack") && string.equals("equipment")) {
                                    if (bl && j != 1100) {
                                        return StartupWarehouse.Planned.no("Здесь нельзя надеть рюкзак.");
                                    }

                                    if (i != 1) {
                                        return StartupWarehouse.Planned.no("Можно надеть только один рюкзак.");
                                    }

                                    itemStack = StarterShop.make(offer, 1);
                                    if (itemStack.m_41619_()) {
                                        return StartupWarehouse.Planned.no("Рюкзак больше недоступен.");
                                    }
                                } else {
                                    if (offer.id().equals("pack") && string.equals("backpack")) {
                                        return StartupWarehouse.Planned.no("Рюкзак нельзя вложить в рюкзак.");
                                    }

                                    int o = -1;
                                    int q = -1;
                                    switch (string) {
                                        case "equipment":
                                            if (offer.armorSlot() >= 0) {
                                                o = offer.armorSlot();
                                                q = o + 1;
                                            } else {
                                                ItemStack offered = StarterShop.make(offer, 1);
                                                boolean explicitPocket = bl && FieldLoadout.pocket(j) && FieldLoadout.accepts(j, offered);
                                                if (!offer.group().equals("equipment") && !offer.group().equals("devices")
                                                        && !FieldLoadout.supply(offered) && !explicitPocket) {
                                                    return StartupWarehouse.Planned.no("Эту позицию положите в карманы, разгрузку, груз или рюкзак.");
                                                }

                                                o = 0;
                                                q = 9;
                                            }
                                            break;
                                        case "pockets":
                                            o = 9;
                                            q = 13;
                                            break;
                                        case "rig":
                                            o = 13;
                                            q = 21;
                                            break;
                                        case "cargo":
                                            o = 21;
                                            q = 36;
                                        case "backpack":
                                            break;
                                        default:
                                            return StartupWarehouse.Planned.no("Неизвестный раздел снаряжения.");
                                    }

                                    ItemStack itemStack1 = StarterShop.make(offer, 1);
                                    if (itemStack1.m_41619_()) {
                                        return StartupWarehouse.Planned.no("Позиция больше недоступна.");
                                    }

                                    int r = Math.max(1, itemStack1.m_41741_());
                                    int k = i * offer.units();
                                    if (bl && k > r) {
                                        return StartupWarehouse.Planned.no("Разделите количество на несколько выходов или уменьшите выбор.");
                                    }

                                    if (bl && !string.equals("backpack") && (j < o || j >= q)) {
                                        return StartupWarehouse.Planned.no("Выбран другой раздел.");
                                    }

                                    if (bl && string.equals("backpack") && (j < 1000 || j > 1035)) {
                                        return StartupWarehouse.Planned.no("Неверная ячейка рюкзака.");
                                    }

                                    while (k > 0) {
                                        int l = Math.min(k, r);
                                        ItemStack itemStack2 = StarterShop.make(offer, l);
                                        if (itemStack2.m_41619_()) {
                                            return StartupWarehouse.Planned.no("Позиция больше недоступна.");
                                        }

                                        if (string.equals("backpack")) {
                                            arrayList.add(new StartupPack.Placement(itemStack2, bl ? j - 1000 : -1, bl1));
                                        } else if (o >= 9 && q <= 36) {
                                            Entry entry1;
                                            if (bl) {
                                                ItemStack itemStack3 = FieldGrid.copyTurn(itemStack2, bl1);
                                                entry1 = FieldGrid.stageExact(inventory, linkedHashMap1, itemStack3, j) ? Map.entry(j, itemStack3) : null;
                                            } else {
                                                entry1 = FieldGrid.stage(inventory, linkedHashMap1, itemStack2, o, q);
                                            }

                                            if (entry1 == null) {
                                                return StartupWarehouse.Planned.no("Предмет не помещается в выбранном разделе. Склад не изменён.");
                                            }

                                            linkedHashMap1.put((Integer)entry1.getKey(), (ItemStack)entry1.getValue());
                                            arrayList1.add(new StartupWarehouse.Slot((Integer)entry1.getKey(), (ItemStack)entry1.getValue()));
                                        } else {
                                            int m = bl ? j : o;
                                            if (!bl) {
                                                while (m < q && m < bl2.length && (bl2[m] || !FieldLoadout.accepts(m, itemStack2))) {
                                                    m++;
                                                }
                                            }

                                            if (m >= 0 && m < bl2.length && bl2[m]) {
                                                return StartupWarehouse.Planned.no("Ячейка занята.");
                                            }

                                            if (m >= q || m >= bl2.length) {
                                                return StartupWarehouse.Planned.no("Не хватает свободных мест в выбранном разделе. Склад не изменён.");
                                            }

                                            net.minecraft.world.inventory.Slot slot = serverPlayer.f_36095_.m_38853_(m < 9 ? 36 + m : 44 - m);
                                            if (!FieldLoadout.accepts(m, itemStack2) || slot.f_40218_ != inventory
                                                || slot.m_150661_() != m
                                                || !slot.m_6659_()
                                                || !slot.m_5857_(itemStack2)
                                                || slot.m_5866_(itemStack2) < l) {
                                                return StartupWarehouse.Planned.no("Слот не принимает этот предмет.");
                                            }

                                            bl2[m] = true;
                                            arrayList1.add(new StartupWarehouse.Slot(m, itemStack2));
                                        }

                                        k -= l;
                                    }
                                }

                                int p = (Integer)map.get(offer.id()) - i;
                                if (p > 0) {
                                    linkedHashMap.put(offer.id(), p);
                                } else {
                                    linkedHashMap.remove(offer.id());
                                }
                                continue;
                            }

                            return StartupWarehouse.Planned.no("Не выбран раздел снаряжения.");
                        }

                        return StartupWarehouse.Planned.no("На складе нет такого количества.");
                    }
                }

                StartupPack.Plan plan = StartupPack.prepareExact(serverPlayer, itemStack, List.copyOf(arrayList));
                return plan == null
                    ? StartupWarehouse.Planned.no("Рюкзак не надет, уже занят или не хватает места. Склад не изменён.")
                    : new StartupWarehouse.Planned(new StartupWarehouse.Plan(List.copyOf(arrayList1), plan, Map.copyOf(map), Map.copyOf(linkedHashMap), WarehouseIntegrity.snapshot(compoundTag)), null);
            }
        } else {
            return StartupWarehouse.Planned.no("Не удалось прочитать список со склада.");
        }
    }

    static boolean valid(ServerPlayer serverPlayer, StartupWarehouse.Plan plan, CompoundTag compoundTag) {
        if (serverPlayer.f_36096_ == serverPlayer.f_36095_ && serverPlayer.f_36095_.m_142621_().m_41619_()) {
            if (WarehouseIntegrity.snapshot(compoundTag).equals(plan.raw()) && read(compoundTag).equals(plan.before())
                && (plan.before().equals(plan.after()) || WarehouseIntegrity.mutable(compoundTag))
                && StartupPack.valid(serverPlayer, plan.pack())) {
                Inventory inventory = serverPlayer.m_150109_();
                LinkedHashMap linkedHashMap = new LinkedHashMap();

                for (StartupWarehouse.Slot slot : plan.slots()) {
                    if (slot.index() >= 0 && slot.index() < inventory.m_6643_() && inventory.m_8020_(slot.index()).m_41619_()) {
                        int i = slot.index();
                        if (i >= 40 || !FieldLoadout.accepts(i, slot.stack())) {
                            return false;
                        }

                        net.minecraft.world.inventory.Slot slot1 = serverPlayer.f_36095_.m_38853_(i < 9 ? 36 + i : (i >= 36 ? 44 - i : i));
                        if (slot1.f_40218_ == inventory
                            && slot1.m_150661_() == i
                            && slot1.m_6659_()
                            && slot1.m_5857_(slot.stack())
                            && slot1.m_5866_(slot.stack()) >= slot.stack().m_41613_()) {
                            if (slot.index() >= 9 && slot.index() < 36) {
                                if (!FieldGrid.stageExact(inventory, linkedHashMap, slot.stack(), slot.index())) {
                                    return false;
                                }

                                linkedHashMap.put(slot.index(), slot.stack());
                            }
                            continue;
                        }

                        return false;
                    }

                    return false;
                }

                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    /** Commit a detached root or restore the original on failure, before returning success. */
    static boolean commitRoot(ServerPlayer player, CompoundTag before, CompoundTag next) {
        CompoundTag data = player.getPersistentData();
        if (!before.equals(data.m_128469_(PersonalStock.ROOT))) return false;
        if (before.equals(next)) return true;
        boolean committed = false;
        try {
            data.m_128365_(PersonalStock.ROOT, next);
            committed = next.equals(data.m_128469_(PersonalStock.ROOT));
            return committed;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed) data.m_128365_(PersonalStock.ROOT, before.m_6426_());
        }
    }

    static CompoundTag apply(ServerPlayer player, StartupWarehouse.Plan plan) {
        CompoundTag before = player.getPersistentData().m_128469_(PersonalStock.ROOT).m_6426_();
        if (!valid(player, plan, before)) return null;
        CompoundTag next = before.m_6426_();
        // Empty departure is intentionally allowed even with a quarantined warehouse. It must not rewrite it.
        if (!plan.before().equals(plan.after())) {
            Map<String, WarehouseGrid.Pos> positions = new LinkedHashMap<>(placements(before, plan.before()));
            for (String id : plan.before().keySet()) if (!plan.after().containsKey(id)) positions.remove(id);
            if (!WarehouseIntegrity.seal(next, plan.after(), positions)) return null;
        }
        Inventory inventory = player.m_150109_();
        Map<Integer, ItemStack> old = new LinkedHashMap<>();
        for (Slot slot : plan.slots()) old.put(slot.index(), inventory.m_8020_(slot.index()).m_41777_());
        boolean committed = false;
        try {
            for (Slot slot : plan.slots()) {
                inventory.m_6836_(slot.index(), slot.stack().m_41777_());
                if (!PersonalStock.write(slot.stack()).equals(PersonalStock.write(inventory.m_8020_(slot.index())))) return null;
            }
            // Commit the stock root and any prepared pack together, with the original root as the guard.
            if (!StartupPack.commitPrepared(player, plan.pack(), before, next)) return null;
            committed = true;
            return player.getPersistentData().m_128469_(PersonalStock.ROOT);
        } catch (RuntimeException failure) {
            return null;
        } finally {
            if (!committed) old.forEach(inventory::m_6836_);
        }
    }

    record Plan(List<StartupWarehouse.Slot> slots, StartupPack.Plan pack, Map<String, Integer> before,
            Map<String, Integer> after, WarehouseIntegrity.Snapshot raw) {
    }

    record Planned(StartupWarehouse.Plan plan, String error) {
        static StartupWarehouse.Planned no(String string) {
            return new StartupWarehouse.Planned(null, string);
        }
    }

    record Slot(int index, ItemStack stack) {
    }
}
