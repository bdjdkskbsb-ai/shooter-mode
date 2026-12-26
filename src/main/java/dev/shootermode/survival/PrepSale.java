package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.game.GameManager;
import dev.shootermode.game.MapRestore;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.PrepPackSale;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.registries.ForgeRegistries;

/** Only pre-departure trading of existing registered game goods. No client-supplied prices or item data. */
final class PrepSale {
    private static final String CREDIT = "shootermode_survival_credit_v2";
    private static final String ROOT = PersonalStock.ROOT;
    private static final String STALE = "Данные продажи изменились. Обновите склад.";
    private static final String DENIED = "Продажа доступна только при подготовке к вылазке.";
    private static final String LOCKED = "Предмет нельзя продать. Склад сохранён.";

    private PrepSale() {}

    private static boolean eligible(ServerPlayer player) {
        if (player == null || !player.m_6084_() || player.m_213877_() || player.m_6117_()
                || player.f_36096_ != player.f_36095_ || !player.f_36095_.m_142621_().m_41619_()
                || !SurvivalScope.overworld(player.m_284548_().m_46472_())
                || GameManager.active() || MapRestore.restoring()) return false;
        GameType mode = player.f_8941_.m_9290_();
        return SurvivalEvents.activeIn(player.m_284548_())
            ? mode == GameType.SURVIVAL && SurvivalLaunch.pending(player) && Reentry.guarded(player)
            : player.m_20310_(2) && SurvivalEvents.menuStartProblem(player) == null
                && mode == GameType.SURVIVAL;
    }

    private static String id(ItemStack stack) {
        if (stack.m_41619_()) return "";
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        return id == null ? "" : id.toString();
    }

    private static int unit(StarterShop.Offer offer) {
        return offer != null && StarterShop.purchasable(offer.id()) && offer.units() > 0
            ? offer.price() / offer.units() / 4 : 0;
    }

    private static int bid(ItemStack stack, Map<String, StarterShop.Offer> offers) {
        if (stack.m_41619_() || stack.m_41613_() > Math.min(stack.m_41741_(), 127)) return 0;
        // Exact canonical serialized content; discard only our own saved UI orientation marker.
        // Hidden contents, damage, charge, names, arbitrary tags or capabilities are not discarded.
        ItemStack single = FieldGrid.copyTurn(stack.m_255036_(1), false);
        for (StarterShop.Offer offer : offers.values()) {
            int amount = unit(offer);
            if (amount > 0 && offer.item().equals(id(single))) {
                ItemStack canonical = StarterShop.make(offer, 1);
                return !canonical.m_41619_() && ItemStack.m_150942_(single, canonical)
                    && PersonalStock.write(single).equals(PersonalStock.write(canonical)) ? amount : 0;
            }
        }
        return 0;
    }

    // Narrow helpers for the dedicated locked ordinary-food sale. Generic sale paths are unchanged.
    static boolean selectiveEligible(ServerPlayer player) { return eligible(player); }
    static int selectiveCatalogBid(StarterShop.Offer offer) {
        if(!WarehouseIntegrity.ordinaryMoveCatalog(offer.id()))return 0;
        int single=unit(offer);
        return single>0 && StarterShop.make(offer,offer.units()).m_41613_()==offer.units() ? single*offer.units() : 0;
    }
    static int selectiveStoredBid(ItemStack stack, StarterShop.Offer offer) {
        return WarehouseIntegrity.ordinaryMoveCatalog(offer.id()) ? bid(stack,Map.of(offer.id(),offer)) : 0;
    }

    private static void describeOne(JsonArray result, String source, String key, ItemStack stack, int n, int unit) {
        String item = id(stack);
        if (n < 1 || unit < 1 || item.isEmpty()) return;
        JsonObject entry = new JsonObject();
        entry.addProperty("source", source);
        entry.addProperty("key", key);
        entry.addProperty("n", n);
        entry.addProperty("unit", unit);
        entry.addProperty("label", stack.m_41786_().getString());
        entry.addProperty("item", item);
        result.add(entry);
    }

    static void describe(ServerPlayer player, CompoundTag root, JsonObject result) {
        try {
            if (WarehouseIntegrity.availabilityHidden(result)) {
                result.add("saleSources", new JsonArray());
                return;
            }
            describeAvailable(player, root, result);
        } catch (RuntimeException unavailable) {
            WarehouseIntegrity.hideAvailability(result);
            result.add("saleSources", new JsonArray());
        }
    }

    private static void describeAvailable(ServerPlayer player, CompoundTag root, JsonObject result) {
        JsonArray sources = new JsonArray();
        if (eligible(player)) {
            Map<String, StarterShop.Offer> offers = StarterShop.available();
            for (int i = 0; i < 36; i++) {
                Slot slot = PersonalStock.owned(player, i);
                if (slot != null && slot.m_8010_(player)) {
                    ItemStack stack = slot.m_7993_();
                    describeOne(sources, "slot", Integer.toString(i), stack, stack.m_41613_(), bid(stack, offers));
                }
            }
            if (WarehouseIntegrity.mutable(root)) {
                PersonalStock.saleItems(root).forEach((key, stack) ->
                    describeOne(sources, "stored", key, stack, stack.m_41613_(), bid(stack, offers)));
                StartupWarehouse.read(root).forEach((key, count) -> {
                    StarterShop.Offer offer = offers.get(key);
                    int price = unit(offer);
                    if (price > 0) {
                        ItemStack stack = StarterShop.make(offer, offer.units());
                        if (stack.m_41613_() == offer.units()) describeOne(sources, "catalog", key, stack, count, price * offer.units());
                    }
                });
            }
            PrepPackSale.items(player).forEach((index, stack) ->
                describeOne(sources, "pack", Integer.toString(index), stack, stack.m_41613_(), bid(stack, offers)));
        }
        result.add("saleSources", sources);
    }

    private static String string(JsonObject operation, String key, int limit) {
        JsonElement element = operation.get(key);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) return null;
        String value = element.getAsString();
        return !value.isEmpty() && value.length() <= limit ? value : null;
    }

    private static int index(String key, int max) {
        if (!key.matches("0|[1-9][0-9]?")) return -1;
        int value = Integer.parseInt(key);
        return value <= max ? value : -1;
    }

    private static boolean fresh(ServerPlayer player, CompoundTag root, PersonalStock.Snapshot snapshot) {
        return eligible(player) && snapshot != null
            && root.equals(player.getPersistentData().m_128469_(ROOT))
            && snapshot.equals(PersonalStock.snapshot(player, root));
    }

    private static boolean stockLayout(CompoundTag old, CompoundTag next, Map<String, Integer> remaining, String exhausted) {
        Map<String, Integer> catalog = StartupWarehouse.read(old);
        Map<String, WarehouseGrid.Pos> positions = new LinkedHashMap<>(StartupWarehouse.placements(old, catalog));
        if (!WarehouseIntegrity.mutable(old)) return false;
        if (!exhausted.isEmpty()) positions.remove(exhausted);
        return WarehouseIntegrity.seal(next, remaining, positions);
    }

    private static boolean commitStored(ServerPlayer player, CompoundTag root, CompoundTag next) {
        if (!root.equals(player.getPersistentData().m_128469_(ROOT))) return false;
        boolean committed = false;
        try {
            player.getPersistentData().m_128365_(ROOT, next);
            committed = next.equals(player.getPersistentData().m_128469_(ROOT));
            return committed;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed) player.getPersistentData().m_128365_(ROOT, root.m_6426_());
        }
    }

    private static boolean commitSlot(ServerPlayer player, Slot slot, int raw, ItemStack old, ItemStack nextStack,
            CompoundTag root, CompoundTag nextRoot) {
        Inventory inventory = player.m_150109_();
        if (PersonalStock.owned(player, raw) != slot || !slot.m_8010_(player)
                || !PersonalStock.write(slot.m_7993_()).equals(PersonalStock.write(old))
                || !root.equals(player.getPersistentData().m_128469_(ROOT))) return false;
        boolean committed = false;
        try {
            inventory.m_6836_(raw, nextStack.m_41777_());
            if (!PersonalStock.write(slot.m_7993_()).equals(PersonalStock.write(nextStack))
                    || !root.equals(player.getPersistentData().m_128469_(ROOT))) return false;
            committed = commitStored(player, root, nextRoot);
            return committed;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed) inventory.m_6836_(raw, old.m_41777_());
            player.f_36095_.m_38946_();
        }
    }

    static String sell(ServerPlayer player, JsonObject operation, CompoundTag snapshotRoot, PersonalStock.Snapshot snapshot) {
        if (!eligible(player)) return DENIED;
        if (operation == null || operation.size() != 3 || !fresh(player, snapshotRoot, snapshot)) return STALE;
        String source = string(operation, "source", 8), key = string(operation, "key", 16);
        int n = PersonalStock.number(operation, "n", 127);
        if (source == null || key == null || n < 1) return LOCKED;
        if ((source.equals("stored") || source.equals("catalog")) && !WarehouseIntegrity.mutable(snapshotRoot)) return LOCKED;
        CompoundTag root = snapshotRoot.m_6426_(), next = root.m_6426_();
        Map<String, StarterShop.Offer> offers = StarterShop.available();
        int raw = -1, price = 0, count = 0;
        Slot slot = null;
        ItemStack stack = ItemStack.f_41583_;
        switch (source) {
            case "slot" -> {
                raw = index(key, 35);
                slot = PersonalStock.owned(player, raw);
                if (slot != null && slot.m_8010_(player)) {
                    stack = slot.m_7993_().m_41777_();
                    price = bid(stack, offers);
                    count = stack.m_41613_();
                }
            }
            case "stored" -> {
                stack = PersonalStock.saleItems(root).getOrDefault(key, ItemStack.f_41583_);
                price = bid(stack, offers);
                count = stack.m_41613_();
            }
            case "catalog" -> {
                StarterShop.Offer offer = offers.get(key);
                int single = unit(offer);
                if (single > 0) {
                    stack = StarterShop.make(offer, offer.units());
                    count = StartupWarehouse.read(root).getOrDefault(key, 0);
                    if (stack.m_41613_() == offer.units()) price = single * offer.units();
                }
            }
            case "pack" -> {
                raw = index(key, 35);
                stack = PrepPackSale.items(player).getOrDefault(raw, ItemStack.f_41583_);
                price = bid(stack, offers);
                count = stack.m_41613_();
            }
            default -> { return LOCKED; }
        }
        int balance = SupplyAccount.balance(root);
        long credit = (long) price * n;
        if (stack.m_41619_() || price < 1 || count < n || credit < 1 || credit > 99999L - balance) return LOCKED;
        next.m_128405_(CREDIT, balance + (int)credit);

        boolean committed;
        switch (source) {
            case "slot" -> {
                if (!fresh(player, root, snapshot)) return STALE;
                committed = commitSlot(player, slot, raw, stack, PersonalStock.left(stack, n), root, next);
            }
            case "stored" -> {
                if (!PersonalStock.removeSale(next, key, stack, n)
                        || !stockLayout(root, next, StartupWarehouse.read(root), n == count ? key : "")
                        || !fresh(player, root, snapshot)) return STALE;
                committed = commitStored(player, root, next);
            }
            case "catalog" -> {
                Map<String, Integer> expected = new LinkedHashMap<>(StartupWarehouse.read(root));
                if (expected.getOrDefault(key, 0) != count) return STALE;
                if (n == count) expected.remove(key);
                else expected.put(key, count - n);
                if (!stockLayout(root, next, expected, n == count ? key : "") || !fresh(player, root, snapshot)) return STALE;
                committed = commitStored(player, root, next);
            }
            case "pack" -> {
                PrepPackSale.Plan plan = PrepPackSale.plan(player, raw, stack, n);
                if (plan == null || !fresh(player, root, snapshot)) return STALE;
                committed = PrepPackSale.commit(player, plan, root, next);
            }
            default -> { return LOCKED; }
        }
        return committed ? "" : STALE;
    }
}
