package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import dev.shootermode.survival.pack.BoardTransfer;
import dev.shootermode.survival.pack.StartupPack;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

final class SupplyAccount {
    static final String CREDIT = "shootermode_survival_credit_v2";
    private static final String CLAIMED = "shootermode_survival_class_claimed";
    private static final Map<ServerPlayer, PersonalStock.Snapshot> slots = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerPlayer, SupplyAccount.Quote> quotes = Collections.synchronizedMap(new WeakHashMap<>());

    private SupplyAccount() {
    }

    static int balance(CompoundTag compoundTag) {
        if (compoundTag.m_128425_("shootermode_survival_credit_v2", 3)) {
            return Math.max(0, Math.min(99999, compoundTag.m_128451_("shootermode_survival_credit_v2")));
        } else {
            return compoundTag.m_128471_("shootermode_survival_class_claimed") ? 0 : 1200;
        }
    }

    static void quote(ServerPlayer serverPlayer, CompoundTag compoundTag, JsonObject jsonObject) {
        String problem = SurvivalLaunch.economyProblem(serverPlayer);
        if(SurvivalLaunch.devicePrepProblem(serverPlayer)==null && SurvivalEvents.activeIn(serverPlayer.m_284548_()))
            dev.shootermode.survival.pack.FieldLoadout.normalizeOrdinaryThird(serverPlayer);
        SupplyAccount.Quote quote = new SupplyAccount.Quote(UUID.randomUUID().toString(), balance(compoundTag), Map.copyOf(StartupWarehouse.read(compoundTag)), WarehouseIntegrity.snapshot(compoundTag),
            problem == null, SurvivalLaunch.devicePrepProblem(serverPlayer) == null,
            SurvivalLaunch.economySession(serverPlayer), SurvivalEvents.activeIn(serverPlayer.m_284548_()));
        slots.put(serverPlayer, PersonalStock.snapshot(serverPlayer, compoundTag));
        quotes.put(serverPlayer, quote);
        jsonObject.addProperty("quote", quote.id);
        jsonObject.addProperty("budget", quote.balance);
        jsonObject.addProperty("kitClaimed", quote.balance == 0);
        jsonObject.addProperty("economyEnabled", quote.economy);
        jsonObject.addProperty("devicePrepEnabled", quote.device);
        jsonObject.addProperty("prepTransferV1", true);
        jsonObject.addProperty("economyProblem", problem == null ? "" : problem);
        CashAccount.describe(serverPlayer, compoundTag, jsonObject);
        PrepSale.describe(serverPlayer, compoundTag, jsonObject);
        JsonObject jsonObject1 = new JsonObject();
        jsonObject1.addProperty("rev", 1);
        BoardTransfer.describe(serverPlayer, jsonObject1);
        jsonObject.add("board", jsonObject1);
        Readiness.describe(serverPlayer, jsonObject, null);
    }

    private static boolean quoted(ServerPlayer serverPlayer, CompoundTag compoundTag, JsonObject jsonObject) {
        SupplyAccount.Quote quote = quotes.get(serverPlayer);
        JsonElement jsonElement = jsonObject.get("quote");
        return quote != null
            && jsonElement != null
            && jsonElement.isJsonPrimitive()
            && jsonElement.getAsJsonPrimitive().isString()
            && quote.id.equals(jsonElement.getAsString())
            && quote.balance == balance(compoundTag)
            && quote.stock.equals(StartupWarehouse.read(compoundTag))
            && quote.raw.equals(WarehouseIntegrity.snapshot(compoundTag));
    }

    /** Sale/cash use a single server-side quote and a snapshot of all actual sources. */
    static String economy(ServerPlayer player, JsonObject request, CompoundTag persisted) {
        Quote quote = quotes.remove(player);
        PersonalStock.Snapshot snapshot = slots.remove(player);
        String problem = SurvivalLaunch.economyProblem(player);
        if (problem != null) return problem;
        if (quote == null || snapshot == null || !quote.economy
            || quote.session != SurvivalLaunch.economySession(player)
            || quote.active != SurvivalEvents.activeIn(player.m_284548_())
            || quote.balance != balance(persisted) || !quote.stock.equals(StartupWarehouse.read(persisted))
            || !quote.raw.equals(WarehouseIntegrity.snapshot(persisted))
            || !snapshot.equals(PersonalStock.snapshot(player, persisted))) return "Данные изменились. Обновите подготовку.";
        JsonElement id = request.get("quote");
        if (id == null || !id.isJsonPrimitive() || !id.getAsJsonPrimitive().isString() || !quote.id.equals(id.getAsString()))
            return "Данные изменились. Обновите подготовку.";
        boolean sale = request.has("sale"), cash = request.has("cash");
        if (sale == cash || !Set.of("a", "stage", "quote", "waves", "breach", "sale", "cash").containsAll(request.keySet()))
            return "Выберите одну операцию.";
        JsonElement operation = request.get(sale ? "sale" : "cash");
        if (operation == null || !operation.isJsonObject()) return "Недопустимая операция.";
        if (player.f_36096_ != player.f_36095_ || !player.f_36095_.m_142621_().m_41619_() || player.m_6117_())
            return "Закройте другой контейнер и освободите курсор.";
        return sale ? PrepSale.sell(player, operation.getAsJsonObject(), persisted, snapshot)
            : CashAccount.exchange(player, operation.getAsJsonObject(), persisted, snapshot);
    }

    static String deviceMove(ServerPlayer player, JsonObject request, CompoundTag persisted) {
        Quote quote = quotes.remove(player);
        PersonalStock.Snapshot snapshot = slots.remove(player);
        String problem = SurvivalLaunch.devicePrepProblem(player);
        if (problem != null) return problem;
        JsonElement id = request.get("quote");
        if (quote == null || snapshot == null || !quote.device
            || quote.session != SurvivalLaunch.economySession(player)
            || quote.active != SurvivalEvents.activeIn(player.m_284548_())
            || quote.balance != balance(persisted) || !quote.stock.equals(StartupWarehouse.read(persisted))
            || !quote.raw.equals(WarehouseIntegrity.snapshot(persisted))
            || !snapshot.equals(PersonalStock.snapshot(player, persisted))
            || id == null || !id.isJsonPrimitive() || !id.getAsJsonPrimitive().isString() || !quote.id.equals(id.getAsString()))
            return "Данные изменились. Обновите подготовку.";
        boolean pack = request.has("packMove");
        String operationKey = request.has("personalMove") ? "personalMove" : pack ? "packMove" : "deviceMove";
        if (!Set.of("a", "stage", "quote", "waves", "breach", operationKey).containsAll(request.keySet())) return "Выберите одну операцию.";
        JsonElement operation = request.get(operationKey);
        if (operation == null || !operation.isJsonObject()) return "Недопустимый перенос снаряжения.";
        return operationKey.equals("personalMove") ? PersonalStock.personalMove(player, operation.getAsJsonObject(), persisted, snapshot)
            : pack ? PersonalStock.packMove(player, operation.getAsJsonObject(), persisted, snapshot)
            : PersonalStock.deviceMove(player, operation.getAsJsonObject(), persisted, snapshot);
    }

    static String exchange(ServerPlayer serverPlayer, JsonObject jsonObject, CompoundTag compoundTag) {
        SupplyAccount.Quote quote = quotes.remove(serverPlayer);
        PersonalStock.Snapshot snapshot = slots.remove(serverPlayer);
        JsonElement jsonElement = jsonObject.get("quote");
        return quote != null
                && snapshot != null
                && jsonElement != null
                && jsonElement.isJsonPrimitive()
                && jsonElement.getAsJsonPrimitive().isString()
                && quote.id.equals(jsonElement.getAsString())
                && quote.balance == balance(compoundTag)
                && quote.stock.equals(StartupWarehouse.read(compoundTag))
                && quote.raw.equals(WarehouseIntegrity.snapshot(compoundTag))
            ? PersonalStock.exchange(serverPlayer, jsonObject, compoundTag, snapshot)
            : "Склад обновлён. Повторите перенос.";
    }

    static String purchase(ServerPlayer serverPlayer, JsonObject jsonObject, CompoundTag compoundTag) {
        if (!quoted(serverPlayer, compoundTag, jsonObject)) {
            return "Данные изменились. Проверьте корзину и остаток.";
        } else {
            StarterShop.Result result = StarterShop.validate(jsonObject, false);
            if (result.problem() != null) {
                return result.problem();
            } else if (result.orders().isEmpty()) {
                return "";
            } else {
                CompoundTag before = compoundTag.m_6426_();
                if (!quoted(serverPlayer, before, jsonObject) || !WarehouseIntegrity.mutable(before)) return WarehouseIntegrity.LOCK;
                var linkedHashMap = new LinkedHashMap<>(StartupWarehouse.read(before));
                long l = 0L;

                for (StarterShop.Order order : result.orders()) {
                    StarterShop.Offer offer = order.offer();
                    int i = order.quantity();
                    int j = linkedHashMap.getOrDefault(offer.id(), 0) + i;
                    if (j > offer.max()) {
                        return "На складе уже достигнут лимит этой позиции.";
                    }

                    linkedHashMap.put(offer.id(), j);
                    l += (long)offer.price() * i;
                }

                // Keep the existing persisted/client catalog-row bound even when
                // the available catalog contains more distinct ordinary goods.
                if (linkedHashMap.size() > StartupWarehouse.MAX_ROWS) {
                    return "На складе уже 18 видов купленных товаров. Освободите позицию.";
                }
                int k = balance(before);
                if (l > 0L && l <= k) {
                    var map = StartupWarehouse.placements(before, linkedHashMap);
                    if (PersonalStock.available(before)
                        && map.size() == linkedHashMap.size() + PersonalStock.ids(before).size()
                        && WarehouseGrid.valid(map)) {
                        CompoundTag compoundTag1 = before.m_6426_();
                        if (!WarehouseIntegrity.seal(compoundTag1, linkedHashMap, map)) return WarehouseIntegrity.LOCK;
                        compoundTag1.m_128405_("shootermode_survival_credit_v2", k - (int)l);
                        compoundTag1.m_128379_("shootermode_survival_class_claimed", true);
                        if (!linkedHashMap.equals(StartupWarehouse.read(compoundTag1))) {
                            return "Склад изменился. Обновите данные.";
                        } else {
                            if (!StartupWarehouse.commitRoot(serverPlayer, before, compoundTag1)) return WarehouseIntegrity.LOCK;
                            quotes.remove(serverPlayer);
                            slots.remove(serverPlayer);
                            return "";
                        }
                    } else {
                        return "Склад заполнен.";
                    }
                } else {
                    return "Не хватает денег. Осталось " + k + ".";
                }
            }
        }
    }

    static void preview(ServerPlayer serverPlayer, JsonObject jsonObject, StartupWarehouse.Plan plan) {
        JsonArray jsonArray = new JsonArray();

        for (StartupWarehouse.Slot slot : plan.slots()) {
            JsonObject jsonObject1 = new JsonObject();
            jsonObject1.addProperty("i", slot.index());
            jsonObject1.addProperty("stack", KitUtil.entry(-1, slot.stack()).nbt);
            jsonArray.add(jsonObject1);
        }

        JsonObject jsonObject2 = new JsonObject();
        jsonObject2.addProperty("rev", 1);
        StartupPack.preview(serverPlayer, plan.pack(), jsonObject2);
        jsonObject.add("board", jsonObject2);
        jsonObject.add("placed", jsonArray);
        Readiness.describe(serverPlayer, jsonObject, plan);
    }

    private record Quote(String id, int balance, Map<String, Integer> stock, WarehouseIntegrity.Snapshot raw, boolean economy, boolean device, long session, boolean active) {
    }
}
