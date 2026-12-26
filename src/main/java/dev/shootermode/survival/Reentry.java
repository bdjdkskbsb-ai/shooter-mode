package dev.shootermode.survival;

import dev.shootermode.net.Net;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

public final class Reentry {
    static final String STORE = "ShooterReentryV1";
    static final String ROOT = "PlayerPersisted";
    static final String PENDING = "shootermode_survival_class_pending";
    static final int MIN_DISTANCE = 96;
    private static final Map<ServerPlayer, Reentry.Anchor> anchors = new WeakHashMap<>();

    private Reentry() {
    }

    public static void register() {
        IEventBus iEventBus = MinecraftForge.EVENT_BUS;
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::attack);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::hurt);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::damage);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::protect);
        iEventBus.addListener(EventPriority.LOWEST, Reentry::died);
        iEventBus.addListener(EventPriority.LOWEST, Reentry::clonePlayer);
        iEventBus.addListener(EventPriority.LOWEST, Reentry::login);
        iEventBus.addListener(EventPriority.LOWEST, Reentry::respawn);
        iEventBus.addListener(Reentry::logout);
        iEventBus.addListener(Reentry::tick);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::travel);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::pick);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::hit);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::blockUse);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::itemUse);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::blockHit);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::interact);
        iEventBus.addListener(EventPriority.HIGHEST, Reentry::interactAt);
    }

    static boolean inScope(ServerPlayer serverPlayer) {
        return serverPlayer != null
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && !serverPlayer.m_284548_().m_7654_().m_7035_();
    }

    private static CompoundTag saved(ServerPlayer serverPlayer) {
        return serverPlayer.getPersistentData().m_128469_("PlayerPersisted");
    }

    private static CompoundTag state(ServerPlayer serverPlayer) {
        return saved(serverPlayer).m_128469_("ShooterReentryV1");
    }

    static boolean guarded(ServerPlayer serverPlayer) {
        if (serverPlayer != null && saved(serverPlayer).m_128441_("ShooterReentryV1") && inScope(serverPlayer)) {
            CompoundTag compoundTag = state(serverPlayer);
            return compoundTag.m_128425_("Session", 4) && compoundTag.m_128454_("Session") == SurvivalWorldData.get(serverPlayer.m_284548_()).session;
        } else {
            return false;
        }
    }

    private static boolean waiting(Entity entity) {
        return entity instanceof ServerPlayer serverPlayer && guarded(serverPlayer);
    }

    private static void cancel(Event event, Entity entity, Entity entity1) {
        if (event.isCancelable() && (waiting(entity) || waiting(entity1))) {
            event.setCanceled(true);
        }
    }

    private static void attack(LivingAttackEvent livingAttackEvent) {
        cancel(livingAttackEvent, livingAttackEvent.getEntity(), livingAttackEvent.getSource().m_7639_());
    }

    private static void hurt(LivingHurtEvent livingHurtEvent) {
        cancel(livingHurtEvent, livingHurtEvent.getEntity(), livingHurtEvent.getSource().m_7639_());
    }

    private static void damage(LivingDamageEvent livingDamageEvent) {
        cancel(livingDamageEvent, livingDamageEvent.getEntity(), livingDamageEvent.getSource().m_7639_());
    }

    static void protect(LivingDeathEvent livingDeathEvent) {
        if (livingDeathEvent.getEntity() instanceof ServerPlayer serverPlayer && guarded(serverPlayer)) {
            livingDeathEvent.setCanceled(true);
            serverPlayer.m_21153_(Math.max(1.0F, serverPlayer.m_21223_()));
        }
    }

    private static void travel(EntityTravelToDimensionEvent entityTravelToDimensionEvent) {
        cancel(entityTravelToDimensionEvent, entityTravelToDimensionEvent.getEntity(), null);
    }

    private static void pick(EntityItemPickupEvent entityItemPickupEvent) {
        cancel(entityItemPickupEvent, entityItemPickupEvent.getEntity(), null);
    }

    private static void hit(AttackEntityEvent attackEntityEvent) {
        cancel(attackEntityEvent, attackEntityEvent.getEntity(), attackEntityEvent.getTarget());
    }

    private static void blockUse(RightClickBlock rightClickBlock) {
        cancel(rightClickBlock, rightClickBlock.getEntity(), null);
    }

    private static void itemUse(RightClickItem rightClickItem) {
        cancel(rightClickItem, rightClickItem.getEntity(), null);
    }

    private static void blockHit(LeftClickBlock leftClickBlock) {
        cancel(leftClickBlock, leftClickBlock.getEntity(), null);
    }

    private static void interact(EntityInteract entityInteract) {
        cancel(entityInteract, entityInteract.getEntity(), entityInteract.getTarget());
    }

    private static void interactAt(EntityInteractSpecific entityInteractSpecific) {
        cancel(entityInteractSpecific, entityInteractSpecific.getEntity(), entityInteractSpecific.getTarget());
    }

    static void died(LivingDeathEvent livingDeathEvent) {
        if (!livingDeathEvent.isCanceled()
            && livingDeathEvent.getEntity() instanceof ServerPlayer serverPlayer
            && inScope(serverPlayer)
            && !guarded(serverPlayer)) {
            Net.toPlayer(serverPlayer, "recovery", "dead");
        }
    }

    static void clonePlayer(Clone clone) {
        if (clone.isWasDeath()
            && clone.getOriginal() instanceof ServerPlayer serverPlayer
            && clone.getEntity() instanceof ServerPlayer serverPlayer1
            && inScope(serverPlayer)
            && inScope(serverPlayer1)
            && serverPlayer.m_284548_() == serverPlayer1.m_284548_()) {
            long l = SurvivalWorldData.get(serverPlayer.m_284548_()).session;
            CompoundTag compoundTag = saved(serverPlayer1);
            if (compoundTag.m_128456_()) {
                compoundTag = saved(serverPlayer);
            }

            CompoundTag compoundTag1 = compoundTag.m_6426_();
            if (!compoundTag1.m_128425_("shootermode_survival_credit_v2", 3)) {
                int i = compoundTag1.m_128454_("shootermode_survival_class_session") > 0L ? SupplyAccount.balance(compoundTag1) : 0;
                compoundTag1.m_128405_("shootermode_survival_credit_v2", i);
            }

            CompoundTag compoundTag2 = new CompoundTag();
            compoundTag2.m_128356_("Session", l);
            compoundTag2.m_128347_("X", serverPlayer.m_20185_());
            compoundTag2.m_128347_("Z", serverPlayer.m_20189_());
            compoundTag1.m_128365_("ShooterReentryV1", compoundTag2);
            serverPlayer1.getPersistentData().m_128365_("PlayerPersisted", compoundTag1);
            serverPlayer1.getPersistentData().m_128356_("shootermode_survival_class_pending", l);
            anchors.remove(serverPlayer);
        }
    }

    /** Internal completion only: the caller has spent the full voluntary-return
     * wait and checked the same live server player/level. Preserve all inventory
     * and economy keys; write only the standard persisted protected-prep record. */
    static boolean beginVoluntaryPreparation(ServerPlayer player,ServerLevel level,long session) {
        if(player==null || player.m_284548_()!=level || VoluntaryReturn.eligible(player)!=null
                || SurvivalWorldData.get(level).session!=session) return false;
        CompoundTag data=player.getPersistentData();
        CompoundTag before=saved(player).m_6426_();
        net.minecraft.nbt.Tag oldPending=data.m_128423_(PENDING);
        if(oldPending!=null) oldPending=oldPending.m_6426_();
        CompoundTag next=before.m_6426_();
        CompoundTag entry=new CompoundTag();
        double x=player.m_20185_(),z=player.m_20189_();
        if(!Double.isFinite(x+z)) return false;
        entry.m_128356_("Session",session);
        entry.m_128347_("X",x);entry.m_128347_("Z",z);
        next.m_128365_(STORE,entry);
        boolean committed=false;
        try {
            data.m_128365_(ROOT,next);
            data.m_128356_(PENDING,session);
            if(!guarded(player) || !SurvivalLaunch.pending(player)|| !saved(player).equals(next)) return false;
            anchors.remove(player);
            committed=true;
            return true;
        } catch(RuntimeException failure) {
            return false;
        } finally {
            if(!committed) {
                data.m_128365_(ROOT,before);
                if(oldPending==null) data.m_128473_(PENDING);
                else data.m_128365_(PENDING,oldPending);
            }
        }
    }

    static void resume(ServerPlayer serverPlayer) {
        if (guarded(serverPlayer) && serverPlayer.m_6084_()) {
            serverPlayer.getPersistentData().m_128356_("shootermode_survival_class_pending", state(serverPlayer).m_128454_("Session"));
            anchors.computeIfAbsent(serverPlayer, Reentry.Anchor::new);
            SurvivalLaunch.resume(serverPlayer);
        }
    }

    private static void login(PlayerLoggedInEvent playerLoggedInEvent) {
        if (playerLoggedInEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            if (!serverPlayer.m_6084_() && inScope(serverPlayer)) {
                Net.toPlayer(serverPlayer, "recovery", "dead");
            } else {
                resume(serverPlayer);
            }
        }
    }

    private static void respawn(PlayerRespawnEvent playerRespawnEvent) {
        if (!playerRespawnEvent.isEndConquered() && playerRespawnEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            resume(serverPlayer);
        }
    }

    private static void logout(PlayerLoggedOutEvent playerLoggedOutEvent) {
        anchors.remove(playerLoggedOutEvent.getEntity());
    }

    private static void tick(PlayerTickEvent playerTickEvent) {
        if (playerTickEvent.phase == Phase.END && playerTickEvent.player instanceof ServerPlayer serverPlayer) {
            hold(serverPlayer);
        }
    }

    static void hold(ServerPlayer serverPlayer) {
        if (guarded(serverPlayer) && serverPlayer.m_6084_()) {
            Reentry.Anchor anchor = anchors.computeIfAbsent(serverPlayer, Reentry.Anchor::new);
            ServerLevel serverLevel = serverPlayer.m_284548_();
            long l = serverLevel.m_46467_();
            if (!SurvivalLaunch.pending(serverPlayer)) {
                serverPlayer.getPersistentData().m_128356_("shootermode_survival_class_pending", state(serverPlayer).m_128454_("Session"));
            }

            serverPlayer.m_20256_(Vec3.f_82478_);
            serverPlayer.f_19789_ = 0.0F;
            double d = serverPlayer.m_20185_() - anchor.x;
            double e = serverPlayer.m_20186_() - anchor.y;
            double f = serverPlayer.m_20189_() - anchor.z;
            if (d * d + e * e + f * f > 0.04 && serverLevel.m_46805_(anchor.pos)) {
                serverPlayer.f_8906_.m_9774_(anchor.x, anchor.y, anchor.z, serverPlayer.m_146908_(), serverPlayer.m_146909_());
            }

            if (l >= anchor.prompt || anchor.prompt - l > 40L) {
                anchor.prompt = l + 40L;
                Net.toPlayer(serverPlayer, "recovery", "prompt");
            }
        } else {
            anchors.remove(serverPlayer);
        }
    }

    public static boolean receive(ServerPlayer serverPlayer, String string, String string1) {
        if ("recovery".equals(string)) {
            if (guarded(serverPlayer) && "resume".equals(string1)) {
                Reentry.Anchor anchor = anchors.computeIfAbsent(serverPlayer, Reentry.Anchor::new);
                long l = serverPlayer.m_284548_().m_46467_();
                if (l >= anchor.request || anchor.request - l > 15L) {
                    anchor.request = l + 15L;
                    resume(serverPlayer);
                }
            }

            return true;
        } else {
            return guarded(serverPlayer) && !"survivalChoose".equals(string) && !"survivalCatalogRead".equals(string) && !"survivalLobby".equals(string) && !"survivalLobbyReset".equals(string);
        }
    }

    static boolean mayRetry(ServerPlayer serverPlayer) {
        if (!guarded(serverPlayer)) {
            return true;
        } else {
            Reentry.Anchor anchor = anchors.computeIfAbsent(serverPlayer, Reentry.Anchor::new);
            long l = serverPlayer.m_284548_().m_46467_();
            if (l < anchor.retry && anchor.retry - l <= 40L) {
                return false;
            } else {
                anchor.retry = l + 40L;
                return true;
            }
        }
    }

    public static boolean accept(ServerLevel serverLevel, ServerPlayer serverPlayer, BlockPos blockPos) {
        if (!guarded(serverPlayer)) {
            return true;
        } else if (serverLevel == serverPlayer.m_284548_() && blockPos != null && serverLevel.m_46805_(blockPos)) {
            CompoundTag compoundTag = state(serverPlayer);
            if (compoundTag.m_128425_("X", 6) && compoundTag.m_128425_("Z", 6)) {
                double d = blockPos.m_123341_() + 0.5 - compoundTag.m_128459_("X");
                double e = blockPos.m_123343_() + 0.5 - compoundTag.m_128459_("Z");
                if (!Double.isFinite(d) || !Double.isFinite(e) || d * d + e * e < 9216.0) {
                    return false;
                } else if (SurvivalEvents.waveThreatAt(serverLevel, blockPos)) {
                    return false;
                } else {
                    SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
                    return survivalWorldData.waveCenter == null
                        || survivalWorldData.waveWarningUntil <= 0L && survivalWorldData.waveEndsAt <= serverLevel.m_46467_()
                        || !WaveDistrict.canWitness(survivalWorldData.waveCenter, blockPos.m_123341_() + 0.5, blockPos.m_123342_(), blockPos.m_123343_() + 0.5);
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    static void clear(ServerPlayer serverPlayer) {
        if (saved(serverPlayer).m_128441_("ShooterReentryV1")) {
            saved(serverPlayer).m_128473_("ShooterReentryV1");
        }

        anchors.remove(serverPlayer);
    }

    private static final class Anchor {
        final double x;
        final double y;
        final double z;
        final BlockPos pos;
        long retry;
        long request;
        long prompt;

        Anchor(ServerPlayer serverPlayer) {
            this.x = serverPlayer.m_20185_();
            this.y = serverPlayer.m_20186_();
            this.z = serverPlayer.m_20189_();
            this.pos = serverPlayer.m_20183_();
            this.prompt = serverPlayer.m_284548_().m_46467_() + 40L;
        }
    }
}
