package dev.shootermode.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import dev.shootermode.survival.pack.BoardTransfer;
import dev.shootermode.survival.pack.StartupPack;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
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
        // Preserve the full owner and the already-generated move presentation
        // before any final response projections can change either in place.
        CompoundTag moveRootAtIssue=null;
        JsonObject moveProjectionAtIssue=null;
        try {
            var list=jsonObject.getAsJsonObject("warehouseView").getAsJsonArray("moveRows");
            if(list.size()>0 && list.size()<=54) {
                moveRootAtIssue=compoundTag.m_6426_();
                moveProjectionAtIssue=moveProjection(jsonObject);
            }
        } catch(RuntimeException invalid) { moveRootAtIssue=null;moveProjectionAtIssue=null; }
        SupplyAccount.Quote quote = new SupplyAccount.Quote(UUID.randomUUID().toString(), balance(compoundTag), Map.copyOf(StartupWarehouse.read(compoundTag)), WarehouseIntegrity.snapshot(compoundTag),
            problem == null, SurvivalLaunch.devicePrepProblem(serverPlayer) == null,
            SurvivalLaunch.economySession(serverPlayer), SurvivalEvents.activeIn(serverPlayer.m_284548_()),
            null,"",Set.of(),Map.of());
        slots.put(serverPlayer, PersonalStock.snapshot(serverPlayer, compoundTag));
        quotes.put(serverPlayer, quote);
        jsonObject.addProperty("quote", quote.id);
        jsonObject.addProperty("budget", quote.balance);
        jsonObject.addProperty("kitClaimed", quote.balance == 0);
        jsonObject.addProperty("economyEnabled", quote.economy);
        jsonObject.addProperty("devicePrepEnabled", quote.device);
        jsonObject.addProperty("prepTransferV1", true);
        jsonObject.addProperty("economyProblem", problem == null ? "" : problem);
        CashAccount.describe(serverPlayer, quote.economy, jsonObject);
        PrepSale.describe(serverPlayer, compoundTag, jsonObject);
        JsonObject jsonObject1 = new JsonObject();
        jsonObject1.addProperty("rev", 1);
        BoardTransfer.describe(serverPlayer, jsonObject1);
        jsonObject.add("board", jsonObject1);
        Readiness.describe(serverPlayer, jsonObject, null);
        bindFinalMoveQuote(serverPlayer,moveRootAtIssue,moveProjectionAtIssue,jsonObject,quote);
        bindFinalSaleQuote(serverPlayer,moveRootAtIssue,moveProjectionAtIssue,jsonObject);
        Quote bound=quotes.get(serverPlayer);
        jsonObject.addProperty("selectiveIssueV1",!SelectiveWarehouseIssue.blocked(serverPlayer) && bound!=null && bound.economy() && bound.moveRoot()!=null
            && bound.moveRows().stream().anyMatch(WarehouseIntegrity::ordinaryMoveCatalog));
    }

    private static JsonObject moveProjection(JsonObject response) {
        JsonObject copy=new JsonObject();
        for(String key:List.of("warehouseView","stockLocked","stockGrid","stock","stored","ownedOffers","catalogHeader")) {
            JsonElement value=response.get(key);
            if(value==null)throw new IllegalArgumentException();
            copy.add(key,value.deepCopy());
        }
        return copy;
    }

    private static boolean moveBoolean(JsonObject object,String key) {
        JsonElement value=object.get(key);
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException();
        return value.getAsBoolean();
    }

    private static int moveTotal(JsonObject object) {
        JsonElement value=object.get("total");
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException();
        String text=value.getAsString();
        if(!text.matches("0|[1-9][0-9]{0,3}"))throw new IllegalArgumentException();
        int n=Integer.parseInt(text);
        if(n>CatalogBrowse.DATASET_MAX)throw new IllegalArgumentException();
        return n;
    }

    /** Bind only the final server presentation. In particular PrepSale.describe
     * may hide the warehouse and header after the ordinary quote was issued.
     * A recovered provider must not revive authority that never reached the client. */
    private static void bindFinalMoveQuote(ServerPlayer player,CompoundTag rootAtIssue,JsonObject projectionAtIssue,
                                           JsonObject response,Quote quote) {
        JsonObject view=null;
        try {
            view=response.getAsJsonObject("warehouseView");
            JsonObject header=response.getAsJsonObject("catalogHeader");
            var list=view.getAsJsonArray("moveRows");
            if(list.size()==0)return;
            String revision=moveText(header,"revision",64);
            int total=moveTotal(header);
            if(rootAtIssue==null || projectionAtIssue==null || !projectionAtIssue.equals(moveProjection(response))
                || view.size()!=5 || header.size()!=3 || list.size()>54
                || !moveBoolean(view,"purchaseWhileLocked") || moveBoolean(view,"hidden")
                || !"UNAVAILABLE".equals(moveText(view,"reason",16)) || !moveBoolean(response,"stockLocked")
                || !"OK".equals(moveText(header,"status",16)) || !CatalogBrowse.revision(revision))throw new IllegalArgumentException();
            CompoundTag actual=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            PersonalStock.Snapshot snapshot=slots.get(player);
            if(quotes.get(player)!=quote || !rootAtIssue.equals(actual) || !quote.raw().equals(WarehouseIntegrity.snapshot(actual))
                || quote.balance()!=balance(actual) || snapshot==null || !snapshot.equals(PersonalStock.snapshot(player,actual)))
                throw new IllegalArgumentException();

            // Revalidate the bounded generated view using the same typed parser as
            // the client, decoding only the already-projected stored stack records.
            var storedWire=response.getAsJsonObject("stored");
            if(storedWire.size()>54 || !storedWire.keySet().equals(PersonalStock.ids(actual)))throw new IllegalArgumentException();
            // The same bounded authoritative display projection as cards(), including
            // its deliberate optional metadata truncation. Identity/count cannot
            // be substituted even if the forged stack has the same footprint.
            JsonObject expectedStored=new JsonObject();
            PersonalStock.describe(actual,expectedStored);
            if(moveBoolean(expectedStored,"stockLocked") || !storedWire.equals(expectedStored.get("stored")))
                throw new IllegalArgumentException();
            Map<String,net.minecraft.world.item.ItemStack> stored=new LinkedHashMap<>();
            for(var entry:storedWire.entrySet()) {
                String encoded=moveText(storedWire,entry.getKey(),2048);
                var stack=KitUtil.decode(encoded);
                if(stack==null || stack.m_41619_())throw new IllegalArgumentException();
                stored.put(entry.getKey(),stack);
            }
            OwnedWarehouseView parsed=OwnedWarehouseView.read(response,stored);
            CatalogBrowse.Snapshot current=CatalogBrowse.snapshot();
            Map<String,Integer> counts=WarehouseIntegrity.read(actual);
            if(!"UNAVAILABLE".equals(parsed.reason()) || !parsed.purchaseWhileLocked() || parsed.hidden()
                || parsed.moveRows().isEmpty() || !revision.equals(current.revision()) || total!=current.total()
                || !parsed.positions().equals(WarehouseIntegrity.placements(actual,counts))
                || !parsed.rows().keySet().equals(counts.keySet())
                || !parsed.moveRows().equals(WarehouseIntegrity.selectiveMoveRows(actual,current.available().keySet())))
                throw new IllegalArgumentException();
            for(var entry:parsed.rows().entrySet())
                if(entry.getValue().count()!=counts.get(entry.getKey()) || entry.getValue().available()!=current.available().containsKey(entry.getKey()))
                    throw new IllegalArgumentException();
            // The owned offers are bounded to actual available owned rows only;
            // do not reconstruct an unavailable item or reserialize the full catalog.
            JsonArray expectedOffers=new JsonArray();
            for(var row:current.rows())if(!row.previewOnly() && counts.containsKey(row.id()))expectedOffers.add(CatalogBrowse.row(row));
            if(!expectedOffers.equals(response.get("ownedOffers")))throw new IllegalArgumentException();
            CompoundTag now=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(quotes.get(player)!=quote || slots.get(player)!=snapshot || !rootAtIssue.equals(now)
                || !snapshot.equals(PersonalStock.snapshot(player,now)))throw new IllegalArgumentException();
            quotes.put(player,new Quote(quote.id(),quote.balance(),quote.stock(),quote.raw(),quote.economy(),quote.device(),
                quote.session(),quote.active(),rootAtIssue,revision,parsed.moveRows(),Map.of()));
        } catch(RuntimeException invalid) {
            // Ordinary quote/snapshot was already issued; only the narrow move grant is absent.
            if(view!=null)view.add("moveRows",new JsonArray());
        }
    }

    /** Sale authority is issued only from the already validated final D2 response,
     * then independently checked against fresh actual ordinary raw rows and price. */
    private static void bindFinalSaleQuote(ServerPlayer player,CompoundTag rootAtIssue,JsonObject projectionAtIssue,JsonObject response) {
        response.add("selectiveSaleSources",new JsonArray());
        try {
            Quote quote=quotes.get(player);
            PersonalStock.Snapshot snapshot=slots.get(player);
            CompoundTag actual=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(quote==null || quote.moveRoot()==null || quote.moveRows().isEmpty() || !quote.economy() || !quote.device()
                || rootAtIssue==null || projectionAtIssue==null || !rootAtIssue.equals(actual) || !quote.moveRoot().equals(actual)
                || !projectionAtIssue.equals(moveProjection(response)) || !moveBoolean(response,"economyEnabled")
                || !moveBoolean(response,"devicePrepEnabled") || !quote.id().equals(moveText(response,"quote",36))
                || !selectiveMoveCurrent(player,actual,response,quote) || !PrepSale.selectiveEligible(player)
                || SurvivalLaunch.economyProblem(player)!=null || !SelectiveWarehouseSale.canonicalBalance(actual))return;
            CatalogBrowse.Snapshot current=CatalogBrowse.snapshot();
            JsonObject header=response.getAsJsonObject("catalogHeader");
            if(header.size()!=3 || !"OK".equals(moveText(header,"status",16)) || moveTotal(header)!=current.total()
                || !quote.moveRevision().equals(moveText(header,"revision",64)) || !quote.moveRevision().equals(current.revision())
                || !quote.moveRows().equals(WarehouseIntegrity.selectiveMoveRows(actual,current.available().keySet())))return;
            Map<String,SelectiveWarehouseSale.Row> rows=SelectiveWarehouseSale.rows(actual,current.available());
            if(rows.isEmpty() || !quote.moveRows().containsAll(rows.keySet()))return;
            // Validate the final stored display again against the actual authoritative
            // projection. Never reconstruct a missing purchased stack from a descriptor.
            JsonObject storedWire=response.getAsJsonObject("stored"), expectedStored=new JsonObject();
            PersonalStock.describe(actual,expectedStored);
            if(moveBoolean(expectedStored,"stockLocked") || !storedWire.equals(expectedStored.get("stored")) || storedWire.size()>54)return;
            Map<String,net.minecraft.world.item.ItemStack> stored=new LinkedHashMap<>();
            for(var entry:storedWire.entrySet()) {
                var stack=KitUtil.decode(moveText(storedWire,entry.getKey(),2048));
                if(stack==null || stack.m_41619_())return;stored.put(entry.getKey(),stack);
            }
            OwnedWarehouseView parsed=OwnedWarehouseView.read(response,stored);
            if(!"UNAVAILABLE".equals(parsed.reason()) || parsed.hidden() || !parsed.purchaseWhileLocked()
                || !parsed.moveRows().equals(quote.moveRows()))return;
            JsonArray wire=SelectiveWarehouseSale.wire(rows);
            JsonObject projected=response.deepCopy();projected.add("selectiveSaleSources",wire);
            if(!SelectiveWarehouseSale.read(projected,parsed,stored).equals(rows))return;
            CatalogBrowse.Snapshot again=CatalogBrowse.snapshot();
            CompoundTag now=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(!current.revision().equals(again.revision()) || !current.available().equals(again.available())
                || !selectiveMoveCurrent(player,now,response,quote) || slots.get(player)!=snapshot
                || !PrepSale.selectiveEligible(player) || !rootAtIssue.equals(now)
                || !projectionAtIssue.equals(moveProjection(response))
                || !rows.equals(SelectiveWarehouseSale.rows(now,again.available())))return;
            // Recheck after the last row/provider-dependent computation, not only before it.
            CompoundTag finalRoot=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(!selectiveMoveCurrent(player,finalRoot,response,quote) || !PrepSale.selectiveEligible(player)
                || !projectionAtIssue.equals(moveProjection(response)) || quotes.get(player)!=quote || slots.get(player)!=snapshot
                || !rootAtIssue.equals(player.getPersistentData().m_128469_(PersonalStock.ROOT)))return;
            response.add("selectiveSaleSources",wire);quotes.put(player,quote.withSaleRows(rows));
        } catch(RuntimeException invalid) {response.add("selectiveSaleSources",new JsonArray());}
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

    private static String moveText(JsonObject request,String key,int max) {
        JsonElement value=request.get(key);
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
        String text=value.getAsString();
        if(text.length()>max)throw new IllegalArgumentException();
        return text;
    }

    private static int moveNumber(JsonObject request,String key,int max) {
        JsonElement value=request.get(key);
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException();
        String text=value.getAsString();
        if(!text.matches("[1-9][0-9]{0,2}"))throw new IllegalArgumentException();
        int n=Integer.parseInt(text);
        if(n>max)throw new IllegalArgumentException();
        return n;
    }

    private static boolean selectiveMoveCurrent(ServerPlayer player,CompoundTag root,JsonObject request,Quote quote) {
        PersonalStock.Snapshot snapshot=slots.get(player);
        return quote!=null && quotes.get(player)==quote && quote.moveRoot()!=null && quote.moveRoot().equals(root)
            && catalogCurrent(player,root,request) && snapshot!=null && snapshot.equals(PersonalStock.snapshot(player,root))
            && player.f_36096_==player.f_36095_ && player.f_36095_.m_142621_().m_41619_() && !player.m_6117_();
    }

    /** Dedicated one-anchor reposition. Exact route shape and quote; never calls the
     * generic movement route or changes other warehouse mutation permissions. */
    static String selectiveMove(ServerPlayer player,JsonObject request,CompoundTag root) {
        try {
            Set<String> keys = request.has("a") ? Set.of("a","stage","waves","breach","quote","revision","selectiveMove")
                : Set.of("stage","quote","revision","selectiveMove");
            if (!request.keySet().equals(keys) || !"warehouse".equals(moveText(request,"stage",16)))
                return "Выберите одну операцию.";
            if(request.has("a") && (!"survivalStart".equals(moveText(request,"a",20))
                || !request.get("waves").isJsonPrimitive() || !request.get("waves").getAsJsonPrimitive().isBoolean()
                || !request.get("breach").isJsonPrimitive() || !request.get("breach").getAsJsonPrimitive().isBoolean()))
                return "Некорректное перемещение на складе.";
            String idQuote=moveText(request,"quote",36),revision=moveText(request,"revision",64);
            JsonObject move=request.getAsJsonObject("selectiveMove");
            if(!move.keySet().equals(Set.of("id","n","from","to")) || !CatalogBrowse.quote(idQuote) || !CatalogBrowse.revision(revision))
                return "Некорректное перемещение на складе.";
            String id=moveText(move,"id",16);
            int n=moveNumber(move,"n",127);
            WarehouseGrid.Pos from=WarehouseGrid.Pos.decode(moveNumber(move,"from",108)),to=WarehouseGrid.Pos.decode(moveNumber(move,"to",108));
            Quote quote=quotes.get(player);
            if(!selectiveMoveCurrent(player,root,request,quote) || !revision.equals(quote.moveRevision()) || !quote.moveRows().contains(id))
                return WarehouseIntegrity.LOCK;
            CatalogBrowse.Snapshot current=CatalogBrowse.snapshot();
            if(!revision.equals(current.revision()) || !quote.moveRows().equals(WarehouseIntegrity.selectiveMoveRows(root,current.available().keySet())))
                return WarehouseIntegrity.LOCK;
            CompoundTag before=root.m_6426_(),next=before.m_6426_();
            if(!WarehouseIntegrity.sealSelectiveMove(before,next,id,n,from,to,current.available().keySet()))
                return "Предмет не помещается сюда или склад изменился.";
            CatalogBrowse.Snapshot again=CatalogBrowse.snapshot();
            CompoundTag actual=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(!current.revision().equals(again.revision()) || !current.available().equals(again.available())
                || !selectiveMoveCurrent(player,actual,request,quote) || !quote.moveRows().equals(WarehouseIntegrity.selectiveMoveRows(actual,again.available().keySet()))
                || !before.equals(actual) || !StartupWarehouse.commitRoot(player,before,next))return WarehouseIntegrity.LOCK;
            quotes.remove(player);slots.remove(player);return "";
        } catch(RuntimeException invalid) { return WarehouseIntegrity.LOCK; }
    }

    /** D4 is a separate one-use transaction, never generic unlock or departure. */
    static String selectiveIssue(ServerPlayer player,JsonObject request,CompoundTag root) {
        if(SelectiveWarehouseIssue.blocked(player)) return "Выдача заблокирована: требуется проверка сохранения.";
        try {
            Set<String> keys=request.has("a") ? Set.of("a","stage","waves","breach","quote","revision","selectiveIssue")
                : Set.of("stage","quote","revision","selectiveIssue");
            if(!request.keySet().equals(keys) || !"warehouse".equals(moveText(request,"stage",16)))return WarehouseIntegrity.LOCK;
            if(request.has("a") && (!"survivalStart".equals(moveText(request,"a",20))
                || !request.get("waves").isJsonPrimitive() || !request.get("waves").getAsJsonPrimitive().isBoolean()
                || !request.get("breach").isJsonPrimitive() || !request.get("breach").getAsJsonPrimitive().isBoolean()))return WarehouseIntegrity.LOCK;
            String idQuote=moveText(request,"quote",36),revision=moveText(request,"revision",64);
            JsonObject op=request.getAsJsonObject("selectiveIssue");
            if(!op.keySet().equals(Set.of("id","n","from","slot")) || !CatalogBrowse.quote(idQuote) || !CatalogBrowse.revision(revision))return WarehouseIntegrity.LOCK;
            String id=moveText(op,"id",16);
            int n=moveNumber(op,"n",127),anchor=moveNumber(op,"from",108),dest=moveNumber(op,"slot",35);
            Quote quote=quotes.get(player);PersonalStock.Snapshot snapshot=slots.get(player);
            if(!selectiveMoveCurrent(player,root,request,quote) || !quote.economy() || !revision.equals(quote.moveRevision())
                || !quote.moveRows().contains(id) || !WarehouseIntegrity.ordinaryMoveCatalog(id)
                || SurvivalLaunch.economyProblem(player)!=null || dest<9)return WarehouseIntegrity.LOCK;
            CatalogBrowse.Snapshot current=CatalogBrowse.snapshot();
            if(!revision.equals(current.revision()) || !quote.moveRows().equals(WarehouseIntegrity.selectiveMoveRows(root,current.available().keySet())))return WarehouseIntegrity.LOCK;
            CompoundTag actual=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(!root.equals(actual) || !selectiveMoveCurrent(player,actual,request,quote))return WarehouseIntegrity.LOCK;
            // Consume authorization before any inventory staging, including a failed attempt.
            quotes.remove(player);slots.remove(player);
            return SelectiveWarehouseIssue.issue(player,actual,snapshot,current,id,n,anchor,dest);
        } catch(RuntimeException invalid) {return WarehouseIntegrity.LOCK;}
    }

    /** A single quote-bound ordinary warehouse sale. No generic economy or transfer route. */
    static String selectiveSale(ServerPlayer player,JsonObject request,CompoundTag root) {
        try {
            Set<String> keys=request.has("a") ? Set.of("a","stage","waves","breach","quote","revision","selectiveSale")
                : Set.of("stage","quote","revision","selectiveSale");
            if(!request.keySet().equals(keys) || !"warehouse".equals(moveText(request,"stage",16)))return "Выберите одну операцию.";
            if(request.has("a") && (!"survivalStart".equals(moveText(request,"a",20))
                || !request.get("waves").isJsonPrimitive() || !request.get("waves").getAsJsonPrimitive().isBoolean()
                || !request.get("breach").isJsonPrimitive() || !request.get("breach").getAsJsonPrimitive().isBoolean()))return WarehouseIntegrity.LOCK;
            String idQuote=moveText(request,"quote",36),revision=moveText(request,"revision",64);
            JsonObject operation=request.getAsJsonObject("selectiveSale");
            if(!operation.keySet().equals(Set.of("source","key","n","from","unit")) || !CatalogBrowse.quote(idQuote) || !CatalogBrowse.revision(revision))return WarehouseIntegrity.LOCK;
            String source=moveText(operation,"source",8),key=moveText(operation,"key",16);
            int n=moveNumber(operation,"n",127),from=moveNumber(operation,"from",108),unit=moveNumber(operation,"unit",999);
            Quote quote=quotes.get(player);
            if(!selectiveMoveCurrent(player,root,request,quote) || !quote.economy() || !PrepSale.selectiveEligible(player)
                || SurvivalLaunch.economyProblem(player)!=null || !revision.equals(quote.moveRevision()))return WarehouseIntegrity.LOCK;
            SelectiveWarehouseSale.Row row=quote.saleRows().get(key);
            if(row==null || !row.source().equals(source) || row.anchor()!=from || row.unit()!=unit || n>row.count())return WarehouseIntegrity.LOCK;
            CatalogBrowse.Snapshot current=CatalogBrowse.snapshot();
            if(!revision.equals(current.revision()) || !quote.moveRows().equals(WarehouseIntegrity.selectiveMoveRows(root,current.available().keySet()))
                || !quote.saleRows().equals(SelectiveWarehouseSale.rows(root,current.available())))return WarehouseIntegrity.LOCK;
            CompoundTag before=root.m_6426_(),next=SelectiveWarehouseSale.plan(before,row,n,current.available());
            if(next==null)return "Предмет нельзя продать или баланс полон. Склад сохранён.";
            CatalogBrowse.Snapshot again=CatalogBrowse.snapshot();
            CompoundTag actual=player.getPersistentData().m_128469_(PersonalStock.ROOT);
            if(!current.revision().equals(again.revision()) || !current.available().equals(again.available())
                || !selectiveMoveCurrent(player,actual,request,quote) || !PrepSale.selectiveEligible(player)
                || SurvivalLaunch.economyProblem(player)!=null || !quote.moveRows().equals(WarehouseIntegrity.selectiveMoveRows(actual,again.available().keySet()))
                || !quote.saleRows().equals(SelectiveWarehouseSale.rows(actual,again.available())) || !before.equals(actual)
                || !StartupWarehouse.commitRoot(player,before,next))return WarehouseIntegrity.LOCK;
            quotes.remove(player);slots.remove(player);return "";
        } catch(RuntimeException invalid) {return WarehouseIntegrity.LOCK;}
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
        // A later preparation-plan presentation cannot retain a dedicated sale grant.
        jsonObject.add("selectiveSaleSources",new JsonArray());
        Quote quote=quotes.get(serverPlayer);
        if(quote!=null && !quote.saleRows().isEmpty())quotes.put(serverPlayer,quote.withSaleRows(Map.of()));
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

    private record Quote(String id, int balance, Map<String, Integer> stock, WarehouseIntegrity.Snapshot raw, boolean economy, boolean device, long session, boolean active, CompoundTag moveRoot, String moveRevision, Set<String> moveRows, Map<String,SelectiveWarehouseSale.Row> saleRows) {
        Quote withSaleRows(Map<String,SelectiveWarehouseSale.Row> rows) {
            return new Quote(id,balance,stock,raw,economy,device,session,active,moveRoot,moveRevision,moveRows,Map.copyOf(rows));
        }
    }
}
