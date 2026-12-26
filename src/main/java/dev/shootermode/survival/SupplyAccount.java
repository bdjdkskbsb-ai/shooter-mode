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

    static boolean catalogCurrent(ServerPlayer player, CompoundTag root, JsonObject request) {
        Quote quote=quotes.get(player);
        return quote!=null && quote.device && SurvivalLaunch.devicePrepProblem(player)==null
            && quote.session==SurvivalLaunch.economySession(player) && quote.active==SurvivalEvents.activeIn(player.m_284548_())
            && quoted(player,root,request);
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

    /** Exact detached feasibility shared by review and settlement. Neither validation nor
     * seal on the detached copy modifies live owner data, quotes or snapshots. */
    record PurchasePlan(CompoundTag before, CompoundTag next, String problem, boolean selective) {
        static PurchasePlan no(String problem) { return new PurchasePlan(null,null,problem,false); }
    }

    static PurchasePlan preflight(CompoundTag root, StarterShop.Result result, Map<String, StarterShop.Offer> live) {
        if (result.problem()!=null) return PurchasePlan.no(result.problem());
        CompoundTag before=root.m_6426_();
        if (result.orders().isEmpty()) return new PurchasePlan(before,before,null,false);
        var counts=new LinkedHashMap<>(StartupWarehouse.read(before));
        boolean selective=!live.keySet().containsAll(counts.keySet());
        if (selective) {
            try {
                if (!live.equals(StarterShop.available()) || WarehouseIntegrity.selectiveLockedRows(before,live.keySet()).isEmpty())
                    return PurchasePlan.no(WarehouseIntegrity.LOCK);
            } catch (RuntimeException unavailable) {
                return PurchasePlan.no(WarehouseIntegrity.LOCK);
            }
        } else if (!WarehouseIntegrity.mutable(before)) return PurchasePlan.no(WarehouseIntegrity.LOCK);
        long cost=0L;
        for (StarterShop.Order order:result.orders()) {
            StarterShop.Offer offer=order.offer();
            if (selective && (!offer.equals(live.get(offer.id())) || !StarterShop.knownPurchasable(offer.id()) || order.quantity()<1))
                return PurchasePlan.no(WarehouseIntegrity.LOCK);
            int n=counts.getOrDefault(offer.id(),0)+order.quantity();
            if(n>offer.max())return PurchasePlan.no("На складе уже достигнут лимит этой позиции.");
            counts.put(offer.id(),n);cost+=(long)offer.price()*order.quantity();
        }
        if(counts.size()>StartupWarehouse.MAX_ROWS)return PurchasePlan.no("На складе уже 18 видов купленных товаров. Освободите позицию.");
        int credit=balance(before);
        if(cost<=0L||cost>credit)return PurchasePlan.no("Не хватает денег. Осталось "+credit+".");
        var positions=StartupWarehouse.placements(before,counts);
        if(!PersonalStock.available(before)||positions.size()!=counts.size()+PersonalStock.ids(before).size()||!WarehouseGrid.valid(positions))return PurchasePlan.no("Склад заполнен.");
        CompoundTag next=before.m_6426_();
        if(!(selective ? WarehouseIntegrity.sealSelectivePurchase(before,next,counts,positions,live.keySet())
            : WarehouseIntegrity.seal(next,counts,positions)))return PurchasePlan.no(WarehouseIntegrity.LOCK);
        next.m_128405_("shootermode_survival_credit_v2",credit-(int)cost);
        next.m_128379_("shootermode_survival_class_claimed",true);
        if(!counts.equals(StartupWarehouse.read(next)))return PurchasePlan.no("Склад изменился. Обновите данные.");
        return new PurchasePlan(before,next,null,selective);
    }

    static String purchase(ServerPlayer serverPlayer, JsonObject request, CompoundTag root) {
        if(!quoted(serverPlayer,root,request))return "Данные изменились. Проверьте корзину и остаток.";
        CatalogBrowse.Snapshot current;
        try{current=CatalogBrowse.snapshot();}catch(RuntimeException unavailable){return WarehouseIntegrity.LOCK;}
        JsonElement revision=request.get("revision");
        if(revision==null||!revision.isJsonPrimitive()||!revision.getAsJsonPrimitive().isString()||!current.revision().equals(revision.getAsString()))return "Каталог изменился. Обновите корзину.";
        StarterShop.Result result=StarterShop.validate(request,false,current.available());
        if(result.problem()!=null)return result.problem();
        if(result.orders().isEmpty())return "";
        PurchasePlan plan=preflight(root,result,current.available());
        if(plan.problem()!=null)return plan.problem();
        if(plan.selective()) {
            // Revalidate the exact authoritative catalog and the current owner/session
            // immediately before committing the detached purchase. No other gate changes.
            try {
                CatalogBrowse.Snapshot again=CatalogBrowse.snapshot();
                if(!current.revision().equals(again.revision()) || !current.available().equals(again.available())
                    || !catalogCurrent(serverPlayer,root,request)
                    || WarehouseIntegrity.selectiveLockedRows(root,again.available().keySet()).isEmpty())
                    return WarehouseIntegrity.LOCK;
            } catch(RuntimeException unavailable) { return WarehouseIntegrity.LOCK; }
        }
        if(!quoted(serverPlayer,plan.before(),request)||!StartupWarehouse.commitRoot(serverPlayer,plan.before(),plan.next()))return WarehouseIntegrity.LOCK;
        quotes.remove(serverPlayer);slots.remove(serverPlayer);return "";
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
