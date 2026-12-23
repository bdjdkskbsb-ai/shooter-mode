package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import java.util.ArrayList;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class CampRecovery extends SavedData {
    static final int CAP = 32;
    static final long LIFETIME = 12000L;
    static final long CLAIM_TICKS = 6000L;
    static final long OBSERVATION_TICKS = 900L;
    private static final String KEY = "shootermode_recovery_camps";
    private static final WeakHashMap<SurvivorNpc, CampRecovery.Trail> TRAILS = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, CampRecovery.Offered> OFFERED = new WeakHashMap<>();
    private final ArrayList<CampRecovery.Lead> leads = new ArrayList<>();

    private static CampRecovery data(ServerLevel serverLevel) {
        return serverLevel.m_8895_().m_164861_(CampRecovery::load, CampRecovery::new, "shootermode_recovery_camps");
    }

    static CampRecovery load(CompoundTag compoundTag) {
        CampRecovery campRecovery = new CampRecovery();

        for (Tag tag : compoundTag.m_128437_("records", 10)) {
            if (campRecovery.leads.size() >= 32) {
                break;
            }

            if (tag instanceof CompoundTag compoundTag1
                && compoundTag1.m_128403_("npc")
                && compoundTag1.m_128425_("camp", 4)
                && compoundTag1.m_128454_("wave") > 0L
                && compoundTag1.m_128454_("expires") > 0L) {
                CampRecovery.Lead lead = new CampRecovery.Lead(
                    compoundTag1.m_128342_("npc"),
                    BlockPos.m_122022_(compoundTag1.m_128454_("camp")),
                    compoundTag1.m_128454_("wave"),
                    compoundTag1.m_128454_("expires"),
                    compoundTag1.m_128471_("ready"),
                    compoundTag1.m_128403_("by") ? compoundTag1.m_128342_("by") : null,
                    compoundTag1.m_128454_("deadline"),
                    compoundTag1.m_128471_("seen"),
                    compoundTag1.m_128471_("done")
                );
                if (campRecovery.leads.stream().noneMatch(lead2 -> lead2.npc().equals(lead.npc()) && lead2.wave() == lead.wave())) {
                    campRecovery.leads.add(lead);
                }
            }
        }

        return campRecovery;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        ListTag listTag = new ListTag();

        for (CampRecovery.Lead lead : this.leads) {
            CompoundTag compoundTag1 = new CompoundTag();
            compoundTag1.m_128362_("npc", lead.npc());
            compoundTag1.m_128356_("camp", lead.camp().m_121878_());
            compoundTag1.m_128356_("wave", lead.wave());
            compoundTag1.m_128356_("expires", lead.expires());
            compoundTag1.m_128379_("ready", lead.ready());
            if (lead.claimant() != null) {
                compoundTag1.m_128362_("by", lead.claimant());
            }

            compoundTag1.m_128356_("deadline", lead.claimUntil());
            compoundTag1.m_128379_("seen", lead.inspected());
            compoundTag1.m_128379_("done", lead.done());
            listTag.add(compoundTag1);
        }

        compoundTag.m_128365_("records", listTag);
        return compoundTag;
    }

    static void plannedDeparture(ServerLevel serverLevel, SurvivorNpc survivorNpc, BlockPos blockPos) {
        if (blockPos != null && !survivorNpc.hostile() && survivorNpc.routeLeader()) {
            long l = SurvivalEvents.naturalCampWave(serverLevel, blockPos, true);
            if (l > 0L) {
                long m = serverLevel.m_46467_();
                TRAILS.put(survivorNpc, new CampRecovery.Trail(blockPos.m_7949_(), l, m, m + 900L));
            }
        }
    }

    static void observe(ServerLevel serverLevel, SurvivorNpc survivorNpc) {
        CampRecovery.Trail trail = TRAILS.get(survivorNpc);
        if (trail != null) {
            long l = serverLevel.m_46467_();
            if (l < trail.until() && survivorNpc.m_6084_() && !survivorNpc.hostile() && survivorNpc.routeLeader() && SurvivalEvents.activeIn(serverLevel)) {
                if (departureConfirmed(
                    trail.camp(), survivorNpc.m_20183_(), trail.wave(), SurvivalEvents.naturalCampWave(serverLevel, trail.camp(), false), l > trail.observed()
                )) {
                    TRAILS.remove(survivorNpc);
                    data(serverLevel).record(survivorNpc.m_20148_(), trail.camp(), trail.wave(), l);
                }
            } else {
                TRAILS.remove(survivorNpc);
            }
        }
    }

    static boolean departureConfirmed(BlockPos blockPos, BlockPos blockPos1, long l, long m, boolean bl) {
        return bl && l > 0L && l == m && blockPos.m_123331_(blockPos1) >= 16.0;
    }

    boolean record(UUID uUID, BlockPos blockPos, long l, long m) {
        if (this.leads.removeIf(lead -> lead.expires() <= m)) {
            this.m_77762_();
        }

        if (l > 0L && this.leads.size() < 32 && !this.leads.stream().anyMatch(lead -> lead.npc().equals(uUID) && lead.wave() == l)) {
            this.leads.add(new CampRecovery.Lead(uUID, blockPos, l, m + 12000L, false, null, 0L, false, false));
            this.m_77762_();
            return true;
        } else {
            return false;
        }
    }

    public static void waveEnded(ServerLevel serverLevel, long l) {
        if (l > 0L && SurvivalEvents.activeIn(serverLevel)) {
            data(serverLevel).ready(l, serverLevel.m_46467_());
        }
    }

    void ready(long l, long m) {
        for (int i = 0; i < this.leads.size(); i++) {
            CampRecovery.Lead lead = this.leads.get(i);
            if (lead.wave() == l && !lead.ready() && m < lead.expires()) {
                this.replace(i, lead.readyNow());
            }
        }
    }

    private void replace(int i, CampRecovery.Lead lead) {
        this.leads.set(i, lead);
        this.m_77762_();
    }

    int byGiver(UUID uUID, UUID uUID1, long l) {
        for (int i = this.leads.size() - 1; i >= 0; i--) {
            if (this.leads.get(i).npc().equals(uUID) && this.leads.get(i).held(uUID1, l)) {
                return i;
            }
        }

        for (int j = this.leads.size() - 1; j >= 0; j--) {
            if (this.leads.get(j).npc().equals(uUID) && this.leads.get(j).available(uUID1, l)) {
                return j;
            }
        }

        return -1;
    }

    int claimed(UUID uUID, long l) {
        for (int i = 0; i < this.leads.size(); i++) {
            if (this.leads.get(i).held(uUID, l)) {
                return i;
            }
        }

        return -1;
    }

    boolean claim(int i, UUID uUID, long l) {
        if (i >= 0 && i < this.leads.size() && this.claimed(uUID, l) < 0 && this.leads.get(i).available(uUID, l)) {
            this.replace(i, this.leads.get(i).claim(uUID, l));
            return true;
        } else {
            return false;
        }
    }

    boolean visit(int i, UUID uUID, BlockPos blockPos, long l) {
        if (i >= 0 && i < this.leads.size()) {
            CampRecovery.Lead lead = this.leads.get(i);
            if (lead.held(uUID, l)
                && !lead.inspected()
                && !(lead.camp().m_123331_(blockPos) > 16.0)
                && Math.abs(lead.camp().m_123342_() - blockPos.m_123342_()) <= 2) {
                this.replace(i, lead.inspect());
                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    boolean complete(int i, UUID uUID, long l) {
        if (i >= 0 && i < this.leads.size() && this.leads.get(i).held(uUID, l) && this.leads.get(i).inspected()) {
            CampRecovery.Lead before = this.leads.get(i);
            try {
                this.replace(i, before.finish());
                return true;
            } catch (RuntimeException ex) {
                this.leads.set(i, before);
                this.m_77762_();
                return false;
            }
        } else {
            return false;
        }
    }

    static boolean interact(ServerPlayer serverPlayer, SurvivorNpc survivorNpc) {
        if (!SurvivorDialogue.eligible(serverPlayer, survivorNpc)) {
            return false;
        } else {
            CampRecovery campRecovery = data(serverPlayer.m_284548_());
            long l = serverPlayer.m_284548_().m_46467_();
            int i = campRecovery.byGiver(survivorNpc.m_20148_(), serverPlayer.m_20148_(), l);
            if (i < 0) {
                return false;
            } else {
                CampRecovery.Lead lead = campRecovery.leads.get(i);
                OFFERED.put(serverPlayer, new CampRecovery.Offered(lead.npc(), lead.wave()));
                SurvivorDialogue.Choice choice = new SurvivorDialogue.Choice("errands", "Другие поручения");
                if (lead.held(serverPlayer.m_20148_(), l)) {
                    SurvivorDialogue.Choice choice1 = new SurvivorDialogue.Choice("release", "Отказаться от осмотра");
                    if (lead.inspected()) {
                        SurvivorDialogue.show(
                            serverPlayer,
                            survivorNpc,
                            "recovery",
                            "Ты осмотрел наш старый лагерь?",
                            CampReward.reminder(serverPlayer),
                            new SurvivorDialogue.Choice("report", "Рассказать об осмотре"),
                            choice1,
                            choice
                        );
                    } else {
                        SurvivorDialogue.show(serverPlayer, survivorNpc, "recovery", "Дойдёшь до старого укрытия?", details(lead), choice1, choice);
                    }
                } else {
                    SurvivorDialogue.show(
                        serverPlayer,
                        survivorNpc,
                        "recovery",
                        "Во время волны мы ушли из укрытия.",
                        CampReward.invitation(serverPlayer),
                        new SurvivorDialogue.Choice("accept", "Взяться за осмотр"),
                        choice
                    );
                }

                return true;
            }
        }
    }

    static void choose(ServerPlayer serverPlayer, SurvivorNpc survivorNpc, String string) {
        if (SurvivorDialogue.eligible(serverPlayer, survivorNpc)) {
            CampRecovery.Offered offered = OFFERED.remove(serverPlayer);
            if (string.equals("errands")) {
                SurvivorErrands.interact(serverPlayer, survivorNpc);
            } else if (offered != null && offered.npc().equals(survivorNpc.m_20148_())) {
                CampRecovery campRecovery = data(serverPlayer.m_284548_());
                long l = serverPlayer.m_284548_().m_46467_();
                int i = campRecovery.byGiver(survivorNpc.m_20148_(), serverPlayer.m_20148_(), l);
                if (i >= 0) {
                    CampRecovery.Lead lead = campRecovery.leads.get(i);
                    if (lead.wave() == offered.wave()) {
                        if (string.equals("accept") && campRecovery.claim(i, serverPlayer.m_20148_(), l)) {
                            interact(serverPlayer, survivorNpc);
                        } else if (string.equals("release") && lead.held(serverPlayer.m_20148_(), l)) {
                            campRecovery.replace(i, lead.release());
                            SurvivorDialogue.show(serverPlayer, survivorNpc, "recovery", "Понял. Поищем другого добровольца.", "");
                        } else if (string.equals("report")
                            && lead.held(serverPlayer.m_20148_(), l)
                            && lead.inspected()
                            && !CampReward.canPay(serverPlayer)) {
                            OFFERED.put(serverPlayer, offered);
                            SurvivorDialogue.show(
                                serverPlayer,
                                survivorNpc,
                                "recovery",
                                CampReward.available() ? "Освободи место для награды. Отчёт можно сдать позже." : "Награда временно недоступна. Отчёт можно сдать позже.",
                                "",
                                new SurvivorDialogue.Choice("report", "Забрать награду")
                            );
                        } else if (string.equals("report") && CampReward.pay(campRecovery, i, serverPlayer.m_20148_(), l, serverPlayer)) {
                            SurvivorDialogue.show(serverPlayer, survivorNpc, "recovery", CampReward.thanks(serverPlayer), "");
                        } else {
                            SurvivorDialogue.show(serverPlayer, survivorNpc, "recovery", "Это поручение сейчас недоступно.", "");
                        }
                    }
                }
            }
        }
    }

    private static String details(CampRecovery.Lead lead) {
        BlockPos blockPos = lead.camp();
        return "Старый лагерь: X "
            + blockPos.m_123341_()
            + ", Y "
            + blockPos.m_123342_()
            + ", Z "
            + blockPos.m_123343_()
            + ". Подойди к укрытию и вернись к командиру.";
    }

    public static String activeTask(ServerPlayer serverPlayer) {
        if (SurvivalEvents.activeIn(serverPlayer.m_284548_()) && !serverPlayer.m_7500_() && !serverPlayer.m_5833_() && serverPlayer.m_6084_()) {
            CampRecovery campRecovery = data(serverPlayer.m_284548_());
            int i = campRecovery.claimed(serverPlayer.m_20148_(), serverPlayer.m_284548_().m_46467_());
            if (i < 0) {
                return null;
            } else {
                CampRecovery.Lead lead = campRecovery.leads.get(i);
                return lead.inspected() ? "Старый лагерь осмотрен. Вернись к командиру отряда." : details(lead);
            }
        } else {
            return null;
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent playerTickEvent) {
        if (playerTickEvent.phase == Phase.END
            && playerTickEvent.player instanceof ServerPlayer serverPlayer
            && serverPlayer.f_19797_ % 10 == 0
            && serverPlayer.m_6084_()
            && !serverPlayer.m_7500_()
            && !serverPlayer.m_5833_()
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())) {
            ServerLevel serverLevel = serverPlayer.m_284548_();
            CampRecovery campRecovery = data(serverLevel);
            long l = serverLevel.m_46467_();
            int i = campRecovery.claimed(serverPlayer.m_20148_(), l);
            if (i >= 0 && campRecovery.visit(i, serverPlayer.m_20148_(), serverPlayer.m_20183_(), l)) {
                serverPlayer.m_5661_(Component.m_237113_("Лагерь осмотрен. Вернись к командиру."), true);
            }
        }
    }

    record Lead(UUID npc, BlockPos camp, long wave, long expires, boolean ready, UUID claimant, long claimUntil, boolean inspected, boolean done) {
        boolean open(long l) {
            return this.ready && !this.done && l < this.expires;
        }

        boolean held(UUID uUID, long l) {
            return this.open(l) && uUID.equals(this.claimant) && l < this.claimUntil;
        }

        boolean available(UUID uUID, long l) {
            return this.open(l) && (this.claimant == null || l >= this.claimUntil || this.held(uUID, l));
        }

        CampRecovery.Lead readyNow() {
            return new CampRecovery.Lead(this.npc, this.camp, this.wave, this.expires, true, null, 0L, false, false);
        }

        CampRecovery.Lead claim(UUID uUID, long l) {
            return new CampRecovery.Lead(this.npc, this.camp, this.wave, this.expires, true, uUID, Math.min(this.expires, l + 6000L), false, false);
        }

        CampRecovery.Lead inspect() {
            return new CampRecovery.Lead(this.npc, this.camp, this.wave, this.expires, true, this.claimant, this.claimUntil, true, false);
        }

        CampRecovery.Lead finish() {
            return new CampRecovery.Lead(this.npc, this.camp, this.wave, this.expires, true, null, 0L, true, true);
        }

        CampRecovery.Lead release() {
            return new CampRecovery.Lead(this.npc, this.camp, this.wave, this.expires, true, null, 0L, false, false);
        }
    }

    private record Offered(UUID npc, long wave) {
    }

    private record Trail(BlockPos camp, long wave, long observed, long until) {
    }
}
