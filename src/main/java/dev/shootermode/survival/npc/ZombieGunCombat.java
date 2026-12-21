package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.ForgeRegistries;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class ZombieGunCombat {
    private static final Set<Zombie> INSTALLED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final String GEARED = "shootermode_survival_zombie_gear_applied";
    private static final String INFECTED = "shootermode_infected_survivor";
    private static final String ISSUED = "shootermode_survival_zombie_virtual_issue";
    private static final String LOADED = "shootermode_survival_zombie_virtual_loaded";
    private static final String LAST = "shootermode_survival_zombie_virtual_last";
    private static final String DUE = "shootermode_survival_zombie_virtual_due";
    private static final double MELEE_DIST_SQ = 5.76;
    private static final double RANGE_SQ = 900.0;

    private ZombieGunCombat() {
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (entityJoinLevelEvent.getLevel() instanceof ServerLevel serverLevel
            && serverLevel == serverLevel.m_7654_().m_129783_()
            && entityJoinLevelEvent.getEntity() instanceof Zombie zombie
            && zombie.m_6095_() == EntityType.f_20501_
            && INSTALLED.add(zombie)) {
            zombie.f_21345_.m_25352_(1, new ZombieGunCombat.GameGunGoal(zombie));
        }
    }

    static boolean range(double d) {
        return d > 5.76 && d <= 900.0;
    }

    static int initial(int i) {
        return Math.max(0, Math.min(64, i));
    }

    static int afterRound(int i, boolean bl) {
        return Math.max(0, Math.min(64, i) - (bl ? 1 : 0));
    }

    static boolean active(boolean bl, boolean bl1, boolean bl2, boolean bl3) {
        return bl && bl1 && !bl2 && !bl3;
    }

    private static final class GameGunGoal extends Goal {
        private final Zombie zombie;
        private final SurvivorVolley volley = new SurvivorVolley();
        private LivingEntity selected;
        private ItemStack held = ItemStack.f_41583_;
        private SurvivorBurstClock.Plan plan;
        private long blockedUntil;
        private long profileCheck;

        GameGunGoal(Zombie zombie) {
            this.zombie = zombie;
            this.m_7021_(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean eligible(ServerLevel serverLevel, LivingEntity livingEntity) {
            CompoundTag compoundTag = this.zombie.getPersistentData();
            return (compoundTag.m_128471_("shootermode_survival_zombie_gear_applied") || compoundTag.m_128471_("shootermode_infected_survivor"))
                    && this.zombie.m_6084_()
                    && ZombieGunCombat.active(true, SurvivalEvents.activeIn(serverLevel), serverLevel.m_46791_() == Difficulty.PEACEFUL, this.zombie.m_20159_())
                    && livingEntity != null
                    && livingEntity.m_6084_()
                    && !livingEntity.m_5833_()
                    && livingEntity.m_9236_() == serverLevel
                    && !this.zombie.m_7307_(livingEntity)
                    && this.zombie.m_6779_(livingEntity)
                    && !(livingEntity instanceof Player player && player.m_7500_())
                    && !livingEntity.m_20147_()
                    && ZombieGunCombat.range(this.zombie.m_20280_(livingEntity))
                    && this.zombie.m_21574_().m_148306_(livingEntity)
                ? serverLevel.m_46467_() >= this.blockedUntil
                : false;
        }

        private boolean checkWeapon(ServerLevel serverLevel) {
            ItemStack itemStack = this.zombie.m_21205_();
            CompoundTag compoundTag = this.zombie.getPersistentData();
            if (!SurvivorClassKits.isSbwFallbackItem(itemStack)) {
                return false;
            } else {
                ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
                if (resourceLocation == null) {
                    return false;
                } else if (!compoundTag.m_128441_("shootermode_survival_zombie_virtual_issue")
                    || resourceLocation.toString().equals(compoundTag.m_128461_("shootermode_survival_zombie_virtual_issue"))
                        && compoundTag.m_128451_("shootermode_survival_zombie_virtual_loaded") > 0) {
                    long l = serverLevel.m_46467_();
                    if (itemStack != this.held || l >= this.profileCheck) {
                        if (itemStack != this.held) {
                            this.volley.interrupt("предмет изменился");
                        }

                        this.held = itemStack;
                        this.plan = SurvivorSbwCadence.plan(this.held);
                        this.profileCheck = l + 20L;
                    }

                    if (this.plan == null) {
                        return false;
                    } else {
                        if (!compoundTag.m_128441_("shootermode_survival_zombie_virtual_issue")) {
                            int i = ZombieGunCombat.initial(SurvivorClassKits.magazineCapacity(this.held));
                            compoundTag.m_128359_("shootermode_survival_zombie_virtual_issue", resourceLocation.toString());
                            compoundTag.m_128405_("shootermode_survival_zombie_virtual_loaded", i);
                        }

                        return compoundTag.m_128451_("shootermode_survival_zombie_virtual_loaded") > 0;
                    }
                } else {
                    return false;
                }
            }
        }

        @Override
        public boolean m_8036_() {
            if (this.zombie.m_9236_() instanceof ServerLevel serverLevel) {
                LivingEntity livingEntity = this.zombie.m_5448_();
                if (this.eligible(serverLevel, livingEntity) && this.checkWeapon(serverLevel)) {
                    this.selected = livingEntity;
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        }

        @Override
        public boolean m_8045_() {
            return this.zombie.m_9236_() instanceof ServerLevel serverLevel
                && this.selected == this.zombie.m_5448_()
                && this.held == this.zombie.m_21205_()
                && this.eligible(serverLevel, this.selected)
                && this.checkWeapon(serverLevel);
        }

        @Override
        public void m_8056_() {
            this.zombie.m_21573_().m_26573_();
            this.zombie.m_21561_(true);
        }

        @Override
        public void m_8041_() {
            this.selected = null;
            this.zombie.m_21561_(false);
            this.volley.interrupt("цель недоступна");
        }

        @Override
        public boolean m_183429_() {
            return true;
        }

        @Override
        public void m_8037_() {
            if (this.m_8045_() && this.zombie.m_9236_() instanceof ServerLevel serverLevel) {
                this.zombie.m_21563_().m_24960_(this.selected, 30.0F, 30.0F);
                CompoundTag compoundTag = this.zombie.getPersistentData();
                long l = serverLevel.m_46467_();
                int i = ZombieGunCombat.initial(compoundTag.m_128451_("shootermode_survival_zombie_virtual_loaded"));
                long m = compoundTag.m_128425_("shootermode_survival_zombie_virtual_last", 4)
                    ? compoundTag.m_128454_("shootermode_survival_zombie_virtual_last")
                    : -1L;
                if (this.volley
                    .tick(l, this.plan, i, m, compoundTag.m_128454_("shootermode_survival_zombie_virtual_due"), null, serverLevel.f_46441_::m_188503_, j -> {
                        SurvivorVolley.Round round = SurvivorGameShot.fireZombie(serverLevel, this.zombie, this.selected, j);
                        if (!round.emitted()) {
                            this.blockedUntil = l + 10L;
                        }

                        return round;
                    })) {
                    compoundTag.m_128405_("shootermode_survival_zombie_virtual_loaded", ZombieGunCombat.afterRound(i, true));
                    compoundTag.m_128356_("shootermode_survival_zombie_virtual_last", l);
                    compoundTag.m_128356_("shootermode_survival_zombie_virtual_due", this.volley.nextEligibleTick());
                }
            }
        }
    }
}
