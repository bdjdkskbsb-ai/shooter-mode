package dev.shootermode.survival;

import com.google.gson.JsonObject;
import dev.shootermode.game.GameManager;
import dev.shootermode.game.MapRestore;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.StartupPack;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

public final class SurvivalLaunch {
    private static final String PENDING = "shootermode_survival_class_pending";
    private static final String ENTERED = "shootermode_survival_class_session";
    private static final String CLAIMED = "shootermode_survival_class_claimed";

    private SurvivalLaunch() {
    }

    public static boolean pending(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        return SurvivalScope.overworld(serverPlayer.m_9236_().m_46472_())
            && compoundTag.m_128425_("shootermode_survival_class_pending", 4)
            && compoundTag.m_128454_("shootermode_survival_class_pending") == worldData(serverPlayer).session;
    }

    static boolean enteredCurrentSession(ServerPlayer player) {
        CompoundTag data=persisted(player);
        long session=worldData(player).session;
        return session>0 && data.m_128425_(ENTERED,4) && data.m_128454_(ENTERED)==session;
    }

    /** Identifies an entered Survival outing, not a protected preparation screen. */
    public static long ordinaryDropSession(ServerPlayer player) {
        return SurvivalEvents.activeIn(player.m_284548_()) && !pending(player) && !Reentry.guarded(player) && enteredCurrentSession(player)
            ? worldData(player).session : 0L;
    }

    public static void cancel(ServerPlayer serverPlayer) {
        VoluntaryReturn.reset(serverPlayer,"session",true);
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        if (compoundTag.m_128441_("shootermode_survival_class_pending")) {
            compoundTag.m_128473_("shootermode_survival_class_pending");
        }

        if (!SurvivalEvents.activeIn(serverPlayer.m_284548_())) {
            Reentry.clear(serverPlayer);
        }

        Net.toPlayer(serverPlayer, "survivalCancel", "{}");
    }

    public static void cancelAll(MinecraftServer minecraftServer) {
        for (ServerPlayer serverPlayer : minecraftServer.m_6846_().m_11314_()) {
            cancel(serverPlayer);
        }
    }

    public static void preview(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (serverPlayer.m_20310_(2)) {
            String string = string(jsonObject, "token");
            if (string != null && string.length() <= 40) {
                String string1 = SurvivalEvents.menuStartProblem(serverPlayer);
                JsonObject jsonObject1 = string1 == null ? cards(serverPlayer) : new JsonObject();
                jsonObject1.addProperty("token", string);
                jsonObject1.addProperty("error", string1 == null ? "" : string1);
                Net.toPlayer(serverPlayer, "survivalPreview", jsonObject1.toString());
            }
        }
    }

    public static void start(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (serverPlayer.m_20310_(2)) {
            if (pending(serverPlayer) && SurvivalEvents.activeIn(serverPlayer.m_284548_())) {
                choose(serverPlayer, jsonObject);
            } else {
                String string = SurvivalEvents.menuStartProblem(serverPlayer);
                if (string != null) {
                    failure(serverPlayer, jsonObject, string);
                } else if (jsonObject.has("selectiveSale") || jsonObject.has("selectiveMove") || "warehouse".equals(string(jsonObject, "stage"))) {
                    arrange(serverPlayer, jsonObject);
                } else if (isFlag(jsonObject, "waves") && isFlag(jsonObject, "breach")) {
                    String string1 = string(jsonObject, "stage");
                    if ("purchase".equals(string1)) {
                        purchase(serverPlayer, jsonObject);
                    } else if (!"depart".equals(string1)) {
                        failure(serverPlayer, jsonObject, "Откройте закупку, затем соберите снаряжение со склада.");
                    } else {
                        StartupWarehouse.Planned planned = StartupWarehouse.plan(serverPlayer, jsonObject, persisted(serverPlayer));
                        if (planned.error() != null) {
                            failure(serverPlayer, jsonObject, planned.error());
                        } else {
                            Optional optional = SurvivalEntry.choose(serverPlayer.m_284548_(), serverPlayer);
                            if (optional.isEmpty()) {
                                failure(serverPlayer, jsonObject, "Нет безопасной точки. Режим не запущен, склад не изменён.");
                            } else {
                                string = SurvivalEvents.commitMenuStart(
                                    serverPlayer, new SurvivalEvents.Options(jsonObject.get("breach").getAsBoolean(), jsonObject.get("waves").getAsBoolean())
                                );
                                if (string != null) {
                                    failure(serverPlayer, jsonObject, string);
                                } else {
                                    if (!complete(serverPlayer, (BlockPos)optional.get(), planned.plan())) {
                                        if (serverPlayer.m_284548_() == worldDataLevel(serverPlayer)) {
                                            serverPlayer.getPersistentData().m_128356_("shootermode_survival_class_pending", worldData(serverPlayer).session);
                                        }

                                        failure(serverPlayer, jsonObject, "Режим запущен, но инвентарь изменился. Обновите склад и повторите выход.");
                                    }
                                }
                            }
                        }
                    }
                } else {
                    failure(serverPlayer, jsonObject, "Не удалось прочитать правила выживания.");
                }
            }
        }
    }

    /** A quote alone does not grant trading rights. A player already roaming can call
     * /shootersurvivalenter in some legacy worlds, so ordinary pending is not protected preparation. */
    static String economyProblem(ServerPlayer player) {
        if (player == null || !player.m_6084_() || player.m_213877_()
            || player.f_8941_.m_9290_() != GameType.SURVIVAL
            || !SurvivalScope.overworld(player.m_9236_().m_46472_())
            || GameManager.active() || MapRestore.restoring()) return "Счёт и продажа доступны только живому игроку при подготовке.";
        if (SurvivalEvents.activeIn(player.m_284548_())) {
            return pending(player) && Reentry.guarded(player) ? null : "Продажа и обмен наличных доступны только до вылазки.";
        }
        return player.m_20310_(2) && SurvivalEvents.menuStartProblem(player) == null
            ? null : "Откройте разрешённое меню подготовки перед вылазкой.";
    }

    /** Equipment transfer during preparation is separate from monetary authority.
     * An admin may prepare a class in Creative before enabling Survival. */
    static String devicePrepProblem(ServerPlayer player) {
        if (player == null || !player.m_6084_() || player.m_213877_()
            || !SurvivalScope.overworld(player.m_9236_().m_46472_())
            || GameManager.active() || MapRestore.restoring()) return "Устройства доступны в меню подготовки живого игрока.";
        GameType mode = player.f_8941_.m_9290_();
        if (SurvivalEvents.activeIn(player.m_284548_())) {
            return mode == GameType.SURVIVAL && pending(player) ? null : "Подготовка уже завершена.";
        }
        return (mode == GameType.SURVIVAL || mode == GameType.CREATIVE)
            && player.m_20310_(2) && SurvivalEvents.menuStartProblem(player) == null
            ? null : "Откройте меню подготовки.";
    }

    static long economySession(ServerPlayer player) {
        return worldData(player).session;
    }

    private static void purchase(ServerPlayer serverPlayer, JsonObject jsonObject) {
        warehouse(serverPlayer, SupplyAccount.purchase(serverPlayer, jsonObject, persisted(serverPlayer)));
    }

    private static void arrange(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (jsonObject.has("selectiveIssue")) {
            warehouse(serverPlayer, SupplyAccount.selectiveIssue(serverPlayer, jsonObject, persisted(serverPlayer)));
        } else if (jsonObject.has("selectiveSale")) {
            warehouse(serverPlayer, SupplyAccount.selectiveSale(serverPlayer, jsonObject, persisted(serverPlayer)));
        } else if (jsonObject.has("selectiveMove")) {
            warehouse(serverPlayer, SupplyAccount.selectiveMove(serverPlayer, jsonObject, persisted(serverPlayer)));
        } else if (jsonObject.has("sale") || jsonObject.has("cash")) {
            warehouse(serverPlayer, SupplyAccount.economy(serverPlayer, jsonObject, persisted(serverPlayer)));
        } else if (jsonObject.has("deviceMove") || jsonObject.has("packMove") || jsonObject.has("personalMove")) {
            warehouse(serverPlayer, SupplyAccount.deviceMove(serverPlayer, jsonObject, persisted(serverPlayer)));
        } else if (jsonObject.has("exchange")) {
            warehouse(serverPlayer, SupplyAccount.exchange(serverPlayer, jsonObject, persisted(serverPlayer)));
        } else if (!jsonObject.has("take")) {
            warehouse(serverPlayer, StartupWarehouse.move(serverPlayer, jsonObject, persisted(serverPlayer)));
        } else {
            StartupWarehouse.Planned planned = StartupWarehouse.plan(serverPlayer, jsonObject, persisted(serverPlayer));
            JsonObject jsonObject1 = cards(serverPlayer);
            if (planned.error() != null) {
                jsonObject1.addProperty("error", planned.error());
            } else {
                SupplyAccount.preview(serverPlayer, jsonObject1, planned.plan());
            }

            jsonObject1.addProperty("arranged", planned.error() == null);
            Net.toPlayer(serverPlayer, "survivalWarehouse", jsonObject1.toString());
        }
    }

    private static void failure(ServerPlayer serverPlayer, JsonObject jsonObject, String string) {
        String string1 = string(jsonObject, "stage");
        if (!"purchase".equals(string1) && !"depart".equals(string1) && !"warehouse".equals(string1)) {
            reply(serverPlayer, "class", string);
        } else {
            warehouse(serverPlayer, string);
        }
    }

    private static void warehouse(ServerPlayer serverPlayer, String string) {
        JsonObject jsonObject = cards(serverPlayer);
        jsonObject.addProperty("error", string);
        Net.toPlayer(serverPlayer, "survivalWarehouse", jsonObject.toString());
    }

    private static CompoundTag persisted(ServerPlayer serverPlayer) {
        return serverPlayer.getPersistentData().m_128469_("PlayerPersisted");
    }

    private static String string(JsonObject jsonObject, String string) {
        return jsonObject.has(string) && jsonObject.get(string).isJsonPrimitive() && jsonObject.getAsJsonPrimitive(string).isString()
            ? jsonObject.get(string).getAsString()
            : null;
    }

    private static SurvivalWorldData worldData(ServerPlayer serverPlayer) {
        return SurvivalWorldData.get(serverPlayer.m_284548_().m_7654_().m_129783_());
    }

    public static String join(ServerPlayer serverPlayer) {
        if (!SurvivalScope.overworld(serverPlayer.m_9236_().m_46472_())) {
            return "Выживание Shooter Mode доступно только в обычном мире.";
        } else {
            SurvivalWorldData survivalWorldData = worldData(serverPlayer);
            if (survivalWorldData.enabled && !GameManager.active() && !MapRestore.restoring()) {
                if (serverPlayer.m_6084_() && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL) {
                    CompoundTag compoundTag = serverPlayer.getPersistentData().m_128469_("PlayerPersisted");
                    if (compoundTag.m_128454_("shootermode_survival_class_session") == survivalWorldData.session) {
                        return "Вы уже вошли в это выживание.";
                    } else {
                        serverPlayer.getPersistentData().m_128356_("shootermode_survival_class_pending", survivalWorldData.session);
                        Net.toPlayer(serverPlayer, "survivalClasses", cards(serverPlayer).toString());
                        return null;
                    }
                } else {
                    return "Для входа нужен живой игрок в режиме выживания Minecraft.";
                }
            } else {
                return "Выживание сейчас недоступно.";
            }
        }
    }

    private static boolean isFlag(JsonObject jsonObject, String string) {
        return jsonObject.has(string) && jsonObject.get(string).isJsonPrimitive() && jsonObject.getAsJsonPrimitive(string).isBoolean();
    }

    public static void resume(ServerPlayer serverPlayer) {
        if (pending(serverPlayer) && SurvivalEvents.activeIn(serverPlayer.m_284548_())) {
            Net.toPlayer(serverPlayer, "survivalClasses", cards(serverPlayer).toString());
        }
    }

    /** Same explicit empty warehouse sync producer; never routes a supplied operation. */
    static JsonObject lobbyResetCards(ServerPlayer player){
        if(!SurvivalEvents.activeIn(player.m_284548_()) || !pending(player) || devicePrepProblem(player)!=null)return null;
        long session=economySession(player);JsonObject result=cards(player);
        return session==economySession(player) && SurvivalEvents.activeIn(player.m_284548_())
            && pending(player) && devicePrepProblem(player)==null?result:null;
    }

    private static JsonObject cards(ServerPlayer serverPlayer) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("phase", "survival");
        jsonObject.addProperty("mode", "survival");
        jsonObject.addProperty("left", 0);
        jsonObject.addProperty("myTeam", -1);
        jsonObject.addProperty("myClass", "");
        jsonObject.addProperty("chosen", false);
        CompoundTag compoundTag = persisted(serverPlayer);
        boolean bl = compoundTag.m_128471_("shootermode_survival_class_claimed");
        jsonObject.addProperty("kitClaimed", bl);
        StartupWarehouse.addStock(jsonObject, compoundTag);
        StarterShop.describe(jsonObject, bl, jsonObject.getAsJsonObject("stock"));
        StartupPack.describe(serverPlayer, jsonObject);
        SupplyAccount.quote(serverPlayer, compoundTag, jsonObject);
        jsonObject.addProperty("protectedPrep", Reentry.guarded(serverPlayer));
        jsonObject.addProperty("error", "");
        return jsonObject;
    }

    public static void choose(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if(PrepLobby.waiting(serverPlayer))return;
        if (!SurvivalScope.overworld(serverPlayer.m_9236_().m_46472_())) {
            cancel(serverPlayer);
            reply(serverPlayer, "class", "Выживание Shooter Mode доступно только в обычном мире.");
        } else if (!GameManager.active()
            && pending(serverPlayer)
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && !MapRestore.restoring()
            && serverPlayer.m_6084_()
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL) {
            String string = string(jsonObject, "stage");
            if (jsonObject.has("selectiveSale") || jsonObject.has("selectiveMove") || "warehouse".equals(string)) {
                arrange(serverPlayer, jsonObject);
            } else if ("purchase".equals(string)) {
                purchase(serverPlayer, jsonObject);
            } else if ("depart".equals(string) && PrepLobby.grouped(serverPlayer)) {
                failure(serverPlayer, jsonObject, "Для одиночного выхода сначала покиньте команду.");
            } else if (!"depart".equals(string)) {
                failure(serverPlayer, jsonObject, "Откройте закупку, затем соберите снаряжение со склада.");
            } else {
                StartupWarehouse.Planned planned = StartupWarehouse.plan(serverPlayer, jsonObject, persisted(serverPlayer));
                if (planned.error() != null) {
                    failure(serverPlayer, jsonObject, planned.error());
                } else if (!Reentry.mayRetry(serverPlayer)) {
                    failure(serverPlayer, jsonObject, "Повторите поиск безопасной точки через две секунды.");
                } else {
                    Optional optional = SurvivalEntry.choose(worldDataLevel(serverPlayer), serverPlayer);
                    if (optional.isEmpty()) {
                        failure(serverPlayer, jsonObject, "Нет безопасной точки. Инвентарь и склад не изменены.");
                    } else {
                        if (!complete(serverPlayer, (BlockPos)optional.get(), planned.plan())) {
                            failure(serverPlayer, jsonObject, "Инвентарь изменился. Обновите склад и повторите выход.");
                        }
                    }
                }
            }
        } else {
            failure(serverPlayer, jsonObject, "Запуск больше не доступен.");
        }
    }

    private static boolean complete(ServerPlayer serverPlayer, BlockPos blockPos, StartupWarehouse.Plan plan) {
        ServerLevel serverLevel = serverPlayer.m_284548_();
        if (!SurvivalScope.overworld(serverLevel.m_46472_())
            || serverLevel != worldDataLevel(serverPlayer)
            || !serverPlayer.m_6084_()
            || serverPlayer.f_8941_.m_9290_() != GameType.SURVIVAL) {
            return false;
        } else if (!Reentry.accept(serverLevel, serverPlayer, blockPos)) {
            return false;
        } else {
            CompoundTag compoundTag = StartupWarehouse.apply(serverPlayer, plan);
            if (compoundTag == null) {
                return false;
            } else {
                CompoundTag compoundTag1 = serverPlayer.getPersistentData();
                compoundTag1.m_128473_("shootermode_survival_class_pending");
                compoundTag.m_128356_("shootermode_survival_class_session", worldData(serverPlayer).session);
                compoundTag.m_128379_("shootermode_survival_starter", true);
                compoundTag.m_128379_("shootermode_survival_given_pda", true);
                compoundTag.m_128379_("shootermode_survival_given_radio", true);
                compoundTag1.m_128365_("PlayerPersisted", compoundTag);
                serverPlayer.f_36095_.m_38946_();
                SurvivalEvents.moveToStart(serverLevel, serverPlayer, blockPos);
                PrepLobby.soloStarted(serverPlayer);
                Reentry.clear(serverPlayer);
                reply(serverPlayer, "class", "");
                return true;
            }
        }
    }

    private static ServerLevel worldDataLevel(ServerPlayer serverPlayer) {
        return serverPlayer.m_284548_().m_7654_().m_129783_();
    }

    private static void reply(ServerPlayer serverPlayer, String string, String string1) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("stage", string);
        jsonObject.addProperty("error", string1);
        Net.toPlayer(serverPlayer, "survivalLaunchResult", jsonObject.toString());
    }
}
