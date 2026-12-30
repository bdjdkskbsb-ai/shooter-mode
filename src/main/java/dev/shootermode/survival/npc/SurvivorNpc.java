package dev.shootermode.survival.npc;

import dev.shootermode.cosmetic.AppearancePreset;
import dev.shootermode.cosmetic.NpcAppearanceId;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.SurvivalScope;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.AbstractArrow.Pickup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;

public final class SurvivorNpc extends PathfinderMob implements RangedAttackMob {
    private static final EntityDataAccessor<Boolean> GUN_AIMING = SynchedEntityData.m_135353_(SurvivorNpc.class, EntityDataSerializers.f_135035_);
    private static final EntityDataAccessor<Boolean> GUN_RELOADING = SynchedEntityData.m_135353_(SurvivorNpc.class, EntityDataSerializers.f_135035_);
    private static final EntityDataAccessor<Boolean> RAIDER_CONTRACT = SynchedEntityData.m_135353_(SurvivorNpc.class, EntityDataSerializers.f_135035_);
    // Cosmetic metadata for this mod-owned entity only. Unassigned retains its original texture.
    private static final java.util.Random APPEARANCE_RANDOM = new java.util.Random();
    private final NpcAppearanceId.Birth appearanceBirth = new NpcAppearanceId.Birth();
    private static final EntityDataAccessor<String> APPEARANCE_ID = SynchedEntityData.m_135353_(SurvivorNpc.class, EntityDataSerializers.f_135030_);
    private static final String PARTY_LEADER = "shootermode_survival_party_leader";
    private static final String PARTY_RAIDERS = "shootermode_survival_party_raiders";
    private SurvivorNpc loadedPartyLeader;
    private long nextPartyScan;
    private UUID partyContact;
    private long partyContactAt;
    private long missingPartyAt = -1L;
    private int followersInRange;
    private static final String MAGAZINES = "shootermode_survival_magazines_v1";
    private static final int MAGAZINE_RELOAD_TICKS = 34;
    private static final double IMMEDIATE_THREAT_RADIUS = 3.5;
    private static final double IMMEDIATE_THREAT_SQUARED = 12.25;
    private SurvivorMagazines.State magazineState;
    private ItemStack primaryWeapon = ItemStack.f_41583_;
    private ItemStack backupWeapon = ItemStack.f_41583_;
    private ItemStack managedHand = ItemStack.f_41583_;
    private boolean readMagazines;
    private LivingEntity nearbyThreat;
    private final SurvivorMagazineCombat.ContactMemory contactMemory = new SurvivorMagazineCombat.ContactMemory();
    private long nextThreatTick;
    private static final String FALLBACK_CHARGES = "shootermode_survival_fallback_charges";
    private static final String FALLBACK_CHARGE_SCHEMA = "shootermode_survival_fallback_charge_schema";
    private static final String FALLBACK_LAST_SHOT = "shootermode_survival_fallback_last_shot";
    private static final String GAME_SHOT_DUE = "shootermode_survival_game_shot_due";
    private static final String GAME_SHOT_ITEM = "shootermode_survival_game_shot_item";
    private final SurvivorVolley gunBurst = new SurvivorVolley();
    private UUID burstTarget;
    private boolean gunGoalRunning;
    private ItemStack lastGunPoseWeapon = ItemStack.f_41583_;
    private SurvivorBurstClock.Plan cachedCadence;
    private long nextCadenceRefresh;
    private ItemStack profileWeapon = ItemStack.f_41583_;
    private ItemStack burstWeapon = ItemStack.f_41583_;
    private static final String ARROWS = "shootermode_survival_kit_arrows";
    private static final String SERVER_CLASS = "shootermode_survival_class";
    private final SurvivorAggression aggression = new SurvivorAggression();
    private static final String HOME = "shootermode_survival_npc_home";
    private final HashMap<UUID, Long> nextTalkAt = new HashMap<>();
    private UUID boardTarget;
    private long boardUntil;
    private boolean restoredHome;
    private boolean modeActive;
    private SurvivorAgenda agenda;
    private boolean nearby;
    private long nextPresenceCheck;
    private int nextModeCheck;
    private int nextKitCheck;
    private SurvivorNpc.BoardingStatus boardingStatus = SurvivorNpc.BoardingStatus.IDLE;

    public SurvivorNpc.BoardingStatus boardingStatus() {
        return this.boardingStatus;
    }

    public SurvivorNpc(EntityType<? extends SurvivorNpc> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void m_8097_() {
        super.m_8097_();
        this.f_19804_.m_135372_(GUN_AIMING, false);
        this.f_19804_.m_135372_(GUN_RELOADING, false);
        this.f_19804_.m_135372_(RAIDER_CONTRACT, false);
        this.f_19804_.m_135372_(APPEARANCE_ID, NpcAppearanceId.UNASSIGNED);
    }

    public boolean isGunAiming() {
        return this.f_19804_.m_135370_(GUN_AIMING);
    }

    public boolean isGunReloading() {
        return this.f_19804_.m_135370_(GUN_RELOADING);
    }

    static Builder attributes() {
        return Mob.m_21552_()
            .m_22268_(Attributes.f_22276_, 20.0)
            .m_22268_(Attributes.f_22279_, 0.24)
            .m_22268_(Attributes.f_22277_, 47.0)
            .m_22268_(Attributes.f_22281_, 3.0);
    }

    /** Forge also calls this for direct additions without a finalize-spawn callback. */
    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        appearanceBirth.onAdded(this.m_9236_() instanceof ServerLevel,
            this.f_19804_.m_135370_(APPEARANCE_ID), APPEARANCE_RANDOM::nextInt)
            .ifPresent(preset -> setAppearancePreset(preset.id()));
    }

    public Optional<AppearancePreset> appearancePreset() {
        return NpcAppearanceId.assignedPreset(this.f_19804_.m_135370_(APPEARANCE_ID));
    }

    /** Server-thread cosmetic assignment only; malformed IDs or client calls do not change the value. */
    public boolean setAppearancePreset(String id) {
        if (!(this.m_9236_() instanceof ServerLevel)) return false;
        Optional<AppearancePreset> choice = NpcAppearanceId.assignedPreset(id);
        if (choice.isEmpty()) return false;
        this.f_19804_.m_135381_(APPEARANCE_ID, choice.get().id());
        return true;
    }

    public SurvivorNpcTypes.Faction faction() {
        return SurvivorNpcTypes.factionOf(this.m_6095_());
    }

    public boolean hostile() {
        return this.isHostileToPlayers();
    }

    public boolean isHostileToPlayers() {
        return SurvivorGroups.hostile(
            this.faction(),
            this.m_9236_().f_46443_ ? this.f_19804_.m_135370_(RAIDER_CONTRACT) : this.getPersistentData().m_128471_("shootermode_survival_party_raiders")
        );
    }

    public int currentPartySize() {
        return this.loadedPartyLeader != null && this.loadedPartyLeader.m_6084_() ? 1 + this.loadedPartyLeader.followersInRange : 1 + this.followersInRange;
    }

    @Override
    protected boolean m_8028_() {
        return this.faction().hostileToPlayers() && SurvivalScope.overworld(this.m_9236_().m_46472_());
    }

    @Override
    protected void m_8099_() {
        this.f_21345_.m_25352_(0, new FloatGoal(this));
        this.f_21345_.m_25352_(2, new RangedBowAttackGoal<SurvivorNpc>(this, 1.05, 35, 14.0F) {
            @Override
            public boolean m_8036_() {
                return SurvivorNpc.this.fightAllowed() && SurvivorNpc.this.canUseKitBow() && super.m_8036_();
            }

            @Override
            public boolean m_8045_() {
                return SurvivorNpc.this.fightAllowed() && SurvivorNpc.this.canUseKitBow() && super.m_8045_();
            }
        });
        this.f_21345_.m_25352_(2, new Goal() {
            {
                this.m_7021_(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean m_8036_() {
                return SurvivorNpc.this.fightAllowed() && SurvivorNpc.this.canUseSbwFallback();
            }

            @Override
            public boolean m_8045_() {
                return this.m_8036_();
            }

            @Override
            public boolean m_183429_() {
                return true;
            }

            @Override
            public void m_8056_() {
                SurvivorNpc.this.gunGoalRunning = true;
            }

            @Override
            public void m_8041_() {
                SurvivorNpc.this.gunGoalRunning = false;
                SurvivorNpc.this.m_21573_().m_26573_();
            }

            @Override
            public void m_8037_() {
                LivingEntity livingEntity = SurvivorNpc.this.m_5448_();
                if (livingEntity != null) {
                    SurvivorNpc.this.m_21563_().m_24960_(livingEntity, 30.0F, 30.0F);
                    if (SurvivorNpc.this.m_20280_(livingEntity) <= 756.25 && SurvivorNpc.this.m_21574_().m_148306_(livingEntity)) {
                        SurvivorNpc.this.m_21573_().m_26573_();
                    } else if (SurvivorNpc.this.m_21573_().m_26571_() || SurvivorNpc.this.f_19797_ % 10 == 0) {
                        SurvivorNpc.this.m_21573_().m_5624_(livingEntity, 1.0);
                    }
                }
            }
        });
        this.f_21345_.m_25352_(3, new MeleeAttackGoal(this, 1.15, false) {
            @Override
            public boolean m_8036_() {
                return SurvivorNpc.this.fightAllowed() && !SurvivorNpc.this.canUseKitBow() && !SurvivorNpc.this.canUseSbwFallback() && super.m_8036_();
            }

            @Override
            public boolean m_8045_() {
                return SurvivorNpc.this.fightAllowed() && !SurvivorNpc.this.canUseKitBow() && !SurvivorNpc.this.canUseSbwFallback() && super.m_8045_();
            }

            @Override
            protected void m_6739_(LivingEntity livingEntity, double d) {
                if (SurvivorNpc.this.mayAttackTarget(livingEntity) && SurvivorNpc.this.m_21574_().m_148306_(livingEntity)) {
                    super.m_6739_(livingEntity, d);
                }
            }
        });
        this.f_21346_.m_25352_(0, new TargetGoal(this, true, false) {
            private LivingEntity attacker;

            @Override
            protected double m_7623_() {
                return 47.0;
            }

            @Override
            public boolean m_8036_() {
                this.attacker = SurvivorNpc.this.m_21188_();
                return SurvivorNpc.this.recentMobAttacker(this.attacker) && SurvivorNpc.this.m_21574_().m_148306_(this.attacker);
            }

            @Override
            public void m_8056_() {
                SurvivorNpc.this.m_6710_(this.attacker);
                super.m_8056_();
            }

            @Override
            public boolean m_8045_() {
                return SurvivorNpc.this.m_5448_() == this.attacker && SurvivorNpc.this.recentMobAttacker(this.attacker) && super.m_8045_();
            }
        });
        this.f_21346_
            .m_25352_(
                1,
                new NearestAttackableTargetGoal<Player>(
                    this, Player.class, 6, true, false, livingEntity -> livingEntity instanceof Player player && this.mayAttackPlayer(player)
                ) {
                    @Override
                    protected double m_7623_() {
                        return 47.0;
                    }

                    @Override
                    public boolean m_8036_() {
                        return SurvivorNpc.this.modeActive && !SurvivorNpc.this.m_20159_() && super.m_8036_();
                    }

                    @Override
                    public boolean m_8045_() {
                        return SurvivorNpc.this.fightAllowed() && super.m_8045_();
                    }
                }
            );
        this.f_21346_
            .m_25352_(
                2,
                new NearestAttackableTargetGoal<Mob>(
                    this, Mob.class, 10, true, false, livingEntity -> livingEntity instanceof Mob mob && this.canAcquireHostileMob(mob)
                ) {
                    @Override
                    protected double m_7623_() {
                        return 47.0;
                    }

                    @Override
                    protected AABB m_7255_(double d) {
                        return SurvivorNpc.this.m_20191_().m_82377_(d, 12.0, d);
                    }

                    @Override
                    public boolean m_8036_() {
                        return SurvivorNpc.this.modeActive && !SurvivorNpc.this.m_20159_() && super.m_8036_();
                    }

                    @Override
                    public boolean m_8045_() {
                        return SurvivorNpc.this.m_5448_() instanceof Mob mob && SurvivorNpc.this.canAcquireHostileMob(mob) && super.m_8045_();
                    }
                }
            );
        this.f_21345_
            .m_25352_(
                4,
                new AvoidEntityGoal<Mob>(
                    this,
                    Mob.class,
                    livingEntity -> livingEntity instanceof Mob mob && this.mayDefendAgainst(mob) && this.m_21574_().m_148306_(mob),
                    47.0F,
                    1.1,
                    1.25,
                    livingEntity -> true
                ) {
                    private long nextScan;

                    @Override
                    public boolean m_8036_() {
                        if (SurvivorNpc.this.modeActive && SurvivorNpc.this.unarmedCivilian() && !SurvivorNpc.this.fightAllowed()) {
                            long l = SurvivorNpc.this.m_9236_().m_46467_();
                            if (l < this.nextScan) {
                                return false;
                            } else {
                                this.nextScan = l + 10L;
                                return super.m_8036_();
                            }
                        } else {
                            return false;
                        }
                    }

                    @Override
                    public boolean m_8045_() {
                        return SurvivorNpc.this.modeActive && SurvivorNpc.this.unarmedCivilian() && !SurvivorNpc.this.fightAllowed() && super.m_8045_();
                    }
                }
            );
        this.f_21345_.m_25352_(6, new SurvivorCamp(this));
        this.f_21345_
            .m_25352_(
                6,
                new Goal() {
                    private int nextPath;

                    {
                        this.m_7021_(EnumSet.of(Flag.MOVE));
                    }

                    @Override
                    public boolean m_8036_() {
                        return SurvivorNpc.this.canRegroup()
                            && SurvivorNpc.this.m_20280_(SurvivorNpc.this.loadedPartyLeader)
                                > (SurvivorCamp.resting(SurvivorNpc.this.loadedPartyLeader) ? 16.0 : 64.0)
                            && SurvivorNpc.this.f_19797_ >= this.nextPath;
                    }

                    @Override
                    public boolean m_8045_() {
                        return SurvivorNpc.this.canRegroup()
                            && SurvivorNpc.this.m_20280_(SurvivorNpc.this.loadedPartyLeader)
                                > (SurvivorCamp.resting(SurvivorNpc.this.loadedPartyLeader) ? 9.0 : 25.0);
                    }

                    @Override
                    public void m_8056_() {
                        this.nextPath = SurvivorNpc.this.f_19797_;
                    }

                    @Override
                    public void m_8041_() {
                        SurvivorNpc.this.m_21573_().m_26573_();
                    }

                    @Override
                    public void m_8037_() {
                        if (SurvivorNpc.this.f_19797_ >= this.nextPath
                            && SurvivorNpc.this.loadedPartyLeader != null
                            && SurvivorNpc.this.m_9236_() instanceof ServerLevel serverLevel) {
                            this.nextPath = SurvivorNpc.this.f_19797_ + 20;
                            BlockPos blockPos = SurvivorNpc.this.loadedPartyLeader.m_20183_();
                            if (serverLevel.m_46805_(blockPos) && serverLevel.m_143340_(blockPos)) {
                                Path path = SurvivorNpc.this.m_21573_().m_6570_(SurvivorNpc.this.loadedPartyLeader, 1);
                                if (path != null && path.m_77403_()) {
                                    for (int i = 0; i < path.m_77398_(); i++) {
                                        if (!serverLevel.m_46805_(path.m_77375_(i).m_77288_())) {
                                            return;
                                        }
                                    }

                                    SurvivorNpc.this.m_21573_().m_26536_(path, 0.96);
                                }
                            }
                        }
                    }
                }
            );
        this.f_21345_.m_25352_(7, new SurvivorRoute(this));
        this.f_21345_
            .m_25352_(
                7,
                new WaterAvoidingRandomStrollGoal(this, 0.88) {
                    @Override
                    public boolean m_8036_() {
                        return !SurvivorNpc.this.modeActive
                            && SurvivorNpc.this.loadedPartyLeader == null
                            && SurvivorNpc.this.boardTarget == null
                            && SurvivalScope.overworld(SurvivorNpc.this.m_9236_().m_46472_())
                            && super.m_8036_();
                    }

                    @Override
                    public boolean m_8045_() {
                        return !SurvivorNpc.this.modeActive
                            && SurvivorNpc.this.loadedPartyLeader == null
                            && SurvivorNpc.this.boardTarget == null
                            && SurvivalScope.overworld(SurvivorNpc.this.m_9236_().m_46472_())
                            && super.m_8045_();
                    }
                }
            );
        this.f_21345_
            .m_25352_(
                7,
                new LookAtPlayerGoal(this, Player.class, 47.0F, 0.1F) {
                    @Override
                    public boolean m_8036_() {
                        return SurvivorNpc.this.modeActive
                            && !SurvivorNpc.this.m_20159_()
                            && super.m_8036_()
                            && this.f_25513_ instanceof LivingEntity livingEntity
                            && SurvivorNpc.this.m_21574_().m_148306_(livingEntity);
                    }

                    @Override
                    public boolean m_8045_() {
                        return SurvivorNpc.this.modeActive
                            && !SurvivorNpc.this.m_20159_()
                            && super.m_8045_()
                            && this.f_25513_ instanceof LivingEntity livingEntity
                            && SurvivorNpc.this.m_21574_().m_148306_(livingEntity);
                    }
                }
            );
        this.f_21345_.m_25352_(8, new RandomLookAroundGoal(this));
        this.f_21345_.m_25352_(5, new DialogueHold(this));
    }

    final boolean mayAttackPlayer(Player player) {
        return this.modeActive
                && SurvivalScope.overworld(this.m_9236_().m_46472_())
                && this.m_9236_().m_46791_() != Difficulty.PEACEFUL
                && !this.m_20159_()
                && player.m_6084_()
                && !player.m_7500_()
                && !player.m_5833_()
            ? this.inPlayerPursuit(player)
            : false;
    }

    private boolean inPlayerPursuit(Player player) {
        return player.m_9236_() == this.m_9236_()
            && SurvivorDefense.inPlayerPursuit(
                this.hostile(),
                this.aggression.hostileTo(player.m_20148_(), this.m_9236_().m_46467_()),
                this.m_20280_(player),
                this.m_21536_() ? this.m_21534_().m_123331_(player.m_20183_()) : 0.0
            );
    }

    final boolean mayAttackTarget(LivingEntity livingEntity) {
        if (livingEntity == null || livingEntity.m_9236_() != this.m_9236_()) {
            return false;
        } else {
            return livingEntity instanceof Player player ? this.mayAttackPlayer(player) : livingEntity instanceof Mob mob && this.mayDefendAgainst(mob);
        }
    }

    private boolean mayDefendAgainst(Mob mob) {
        return this.modeActive
            && SurvivalScope.overworld(this.m_9236_().m_46472_())
            && !this.m_20159_()
            && mob.m_9236_() == this.m_9236_()
            && mob.m_6084_()
            && mob instanceof Enemy
            && !this.m_7307_(mob)
            && SurvivorDefense.inMobRange(this.m_20280_(mob), this.m_21536_() ? this.m_21534_().m_123331_(mob.m_20183_()) : 0.0);
    }

    private boolean recentMobAttacker(LivingEntity livingEntity) {
        return livingEntity instanceof Mob mob
            && mob == this.m_21188_()
            && this.mayDefendAgainst(mob)
            && SurvivorDefense.recentAttack(this.f_19797_ - this.m_21213_());
    }

    private boolean unarmedCivilian() {
        return this.faction() == SurvivorNpcTypes.Faction.SURVIVOR && this.m_21205_().m_41619_() && !this.m_20159_();
    }

    private boolean canAcquireHostileMob(Mob mob) {
        return this.mayDefendAgainst(mob) && SurvivorDefense.shouldEngage(this.unarmedCivilian(), this.m_20280_(mob), this.recentMobAttacker(mob));
    }

    private boolean fightAllowed() {
        return this.mayAttackTarget(this.m_5448_());
    }

    @Override
    public boolean m_6469_(DamageSource damageSource, float f) {
        float g = this.m_21223_() + this.m_6103_();
        boolean bl = super.m_6469_(damageSource, f);
        if (bl
            && this.m_6084_()
            && !this.hostile()
            && this.m_9236_() instanceof ServerLevel serverLevel
            && survivalActive(serverLevel)
            && this.m_21223_() + this.m_6103_() < g
            && damageSource.m_7639_() instanceof Player player
            && !player.m_7500_()
            && !player.m_5833_()) {
            long l = serverLevel.m_46467_();
            this.aggression.hit(player.m_20148_(), l);
            if (this.inPlayerPursuit(player) && this.m_21574_().m_148306_(player)) {
                if (this.m_20159_()) {
                    this.m_8127_();
                }

                if (this.boardTarget != null) {
                    this.finishBoarding(SurvivorNpc.BoardingStatus.IDLE);
                }

                if (this.modeActive) {
                    this.m_6710_(player);
                }
            }
        }

        return bl;
    }

    void setServerClass(String string, String string1) {
        if (string != null && !string.isBlank()) {
            this.getPersistentData().m_128359_("shootermode_survival_class", string);
            this.m_6593_(Component.m_237113_(this.faction().label() + " · " + (string1 != null && !string1.isBlank() ? string1 : string)));
        }
    }

    public String serverClassId() {
        return this.getPersistentData().m_128461_("shootermode_survival_class");
    }

    void setKitArrows(int i) {
        this.getPersistentData().m_128405_("shootermode_survival_kit_arrows", Math.max(0, Math.min(i, 64)));
    }

    void configureWeaponMagazines(ItemStack itemStack, ItemStack itemStack1, int i, int j) {
        if (!this.getPersistentData().m_128441_("shootermode_survival_magazines_v1")
            && !this.getPersistentData().m_128441_("shootermode_survival_fallback_charges")) {
            this.primaryWeapon = copySupported(itemStack);
            this.backupWeapon = copySupported(itemStack1);
            if (!this.primaryWeapon.m_41619_()) {
                if (this.backupWeapon.m_41720_() == this.primaryWeapon.m_41720_()) {
                    this.backupWeapon = ItemStack.f_41583_;
                }

                this.magazineState = new SurvivorMagazines.State(
                    this.newKitFeed(i, SurvivorMagazines.Slot.PRIMARY),
                    this.backupWeapon.m_41619_() ? SurvivorMagazines.Feed.empty() : this.newKitFeed(j, SurvivorMagazines.Slot.BACKUP),
                    SurvivorMagazines.Slot.PRIMARY
                );
                this.readMagazines = true;
                this.equipMagazineSelection();
                this.saveMagazines();
            }
        }
    }

    private SurvivorMagazines.Feed newKitFeed(int i, SurvivorMagazines.Slot slot) {
        return SurvivorMagazines.Feed.fromTotal(i, SurvivorKitMagazineRules.total(i, slot, this.m_217043_().m_188499_()));
    }

    private static ItemStack copySupported(ItemStack itemStack) {
        if (itemStack != null && SurvivorClassKits.isSbwFallbackItem(itemStack)) {
            ItemStack itemStack1 = itemStack.m_41777_();
            itemStack1.m_41764_(1);
            return itemStack1;
        } else {
            return ItemStack.f_41583_;
        }
    }

    private void saveMagazines() {
        CompoundTag compoundTag = new CompoundTag();
        compoundTag.m_128365_("PrimaryItem", this.primaryWeapon.m_41739_(new CompoundTag()));
        compoundTag.m_128365_("BackupItem", this.backupWeapon.m_41739_(new CompoundTag()));
        compoundTag.m_128365_("Feeds", SurvivorMagazines.save(this.magazineState));
        CompoundTag compoundTag1 = this.getPersistentData();
        compoundTag1.m_128365_("shootermode_survival_magazines_v1", compoundTag);
        compoundTag1.m_128473_("shootermode_survival_fallback_charges");
        compoundTag1.m_128473_("shootermode_survival_fallback_charge_schema");
    }

    private void readMagazinesIfNeeded() {
        if (!this.readMagazines) {
            this.readMagazines = true;
            CompoundTag compoundTag = this.getPersistentData();
            ItemStack itemStack = this.m_21205_();
            if (compoundTag.m_128441_("shootermode_survival_magazines_v1")) {
                if (compoundTag.m_128425_("shootermode_survival_magazines_v1", 10)) {
                    CompoundTag compoundTag1 = compoundTag.m_128469_("shootermode_survival_magazines_v1");
                    if (compoundTag1.m_128425_("PrimaryItem", 10) && compoundTag1.m_128425_("Feeds", 10)) {
                        SurvivorMagazines.State state = SurvivorMagazines.load(compoundTag1.m_128469_("Feeds")).orElse(null);
                        if (state != null) {
                            this.primaryWeapon = copySupported(ItemStack.m_41712_(compoundTag1.m_128469_("PrimaryItem")));
                            this.backupWeapon = copySupported(ItemStack.m_41712_(compoundTag1.m_128469_("BackupItem")));
                            if (!this.primaryWeapon.m_41619_()
                                && (state.backup().capacity() <= 0 || !this.backupWeapon.m_41619_())
                                && (state.backup().capacity() != 0 || this.backupWeapon.m_41619_())
                                && (this.backupWeapon.m_41619_() || this.backupWeapon.m_41720_() != this.primaryWeapon.m_41720_())) {
                                ItemStack itemStack2 = state.selected() == SurvivorMagazines.Slot.PRIMARY ? this.primaryWeapon : this.backupWeapon;
                                if (!itemStack2.m_41619_() && !itemStack.m_41619_() && itemStack.m_41720_() == itemStack2.m_41720_()) {
                                    this.magazineState = state;
                                    this.managedHand = itemStack;
                                }
                            }
                        }
                    }
                }
            } else if (compoundTag.m_128425_("shootermode_survival_fallback_charges", 3) && SurvivorClassKits.isSbwFallbackItem(itemStack)) {
                int i = compoundTag.m_128451_("shootermode_survival_fallback_charges");
                int j = compoundTag.m_128451_("shootermode_survival_fallback_charge_schema") < 2
                    ? SurvivorBurstClock.upgradeLegacyCharges(i)
                    : Math.max(0, Math.min(32, i));
                this.primaryWeapon = copySupported(itemStack);
                ItemStack itemStack1 = j > 0 ? SurvivorClassKits.legacyBackup(this.serverClassId(), itemStack) : ItemStack.f_41583_;
                int k = SurvivorClassKits.magazineCapacity(itemStack1);
                SurvivorBurstClock.Plan plan = this.cadence(itemStack);
                int l = SurvivorMagazineCombat.legacyBackupBudget(j, plan == null ? 1 : plan.legacyPrimaryFloor(), k);
                this.backupWeapon = l > 0 ? copySupported(itemStack1) : ItemStack.f_41583_;
                this.magazineState = new SurvivorMagazines.State(
                    SurvivorMagazines.Feed.fromTotal(SurvivorClassKits.magazineCapacity(itemStack), j - l),
                    this.backupWeapon.m_41619_() ? SurvivorMagazines.Feed.empty() : SurvivorMagazines.Feed.fromTotal(k, l),
                    SurvivorMagazines.Slot.PRIMARY
                );
                this.managedHand = itemStack;
                this.saveMagazines();
            }
        }
    }

    private void equipMagazineSelection() {
        this.gunBurst.resetCadence();
        ItemStack itemStack = this.magazineState.selected() == SurvivorMagazines.Slot.PRIMARY ? this.primaryWeapon : this.backupWeapon;
        this.m_8061_(EquipmentSlot.MAINHAND, itemStack.m_41777_());
        this.m_21409_(EquipmentSlot.MAINHAND, 0.0F);
        this.managedHand = this.m_21205_();
    }

    private boolean hasManagedHand() {
        return this.magazineState != null
            && !this.managedHand.m_41619_()
            && this.managedHand == this.m_21205_()
            && SurvivorClassKits.isSbwFallbackItem(this.managedHand);
    }

    private boolean canUseSbwFallback() {
        this.readMagazinesIfNeeded();
        if (this.hasManagedHand() && this.cadence(this.m_21205_()) != null) {
            SurvivorMagazines.Feed feed = this.magazineState.primary();
            SurvivorMagazines.Feed feed1 = this.magazineState.backup();
            return feed.loaded() > 0 || feed.reserve() > 0 || feed1.loaded() > 0 || feed1.reserve() > 0;
        } else {
            return false;
        }
    }

    private SurvivorBurstClock.Plan cadence(ItemStack itemStack) {
        long l = this.m_9236_().m_46467_();
        if (l >= this.nextCadenceRefresh || !ItemStack.m_150942_(this.profileWeapon, itemStack)) {
            this.profileWeapon = itemStack.m_41777_();
            this.nextCadenceRefresh = l + 20L;
            this.cachedCadence = SurvivorSbwCadence.plan(itemStack);
        }

        return this.cachedCadence;
    }

    private boolean canUseKitBow() {
        return this.m_21205_().m_150930_(Items.f_42411_) && this.getPersistentData().m_128451_("shootermode_survival_kit_arrows") > 0;
    }

    @Override
    public void m_6504_(LivingEntity livingEntity, float f) {
        if (this.m_9236_() instanceof ServerLevel serverLevel
            && survivalActive(serverLevel)
            && this.mayAttackTarget(livingEntity)
            && this.m_142582_(livingEntity)) {
            if (this.canUseKitBow()) {
                this.fireKitBow(serverLevel, livingEntity);
            }
        }
    }

    private boolean eligibleMagazineThreat(LivingEntity livingEntity) {
        return livingEntity != this
            && !this.m_7307_(livingEntity)
            && this.mayAttackTarget(livingEntity)
            && this.m_20280_(livingEntity) <= 12.25
            && this.m_21574_().m_148306_(livingEntity);
    }

    private LivingEntity immediateThreat(ServerLevel serverLevel, LivingEntity livingEntity, long l) {
        if (livingEntity != null && this.eligibleMagazineThreat(livingEntity)) {
            return livingEntity;
        } else {
            if (this.nearbyThreat != null && !this.eligibleMagazineThreat(this.nearbyThreat)) {
                this.nearbyThreat = null;
                this.nextThreatTick = l;
            }

            if (l >= this.nextThreatTick) {
                this.nextThreatTick = l + 4L;
                this.nearbyThreat = serverLevel.m_6443_(LivingEntity.class, this.m_20191_().m_82400_(3.5), this::eligibleMagazineThreat)
                    .stream()
                    .min(Comparator.comparingDouble(this::m_20280_))
                    .orElse(null);
            }

            return this.nearbyThreat;
        }
    }

    private void tickGunBurst(ServerLevel serverLevel) {
        this.readMagazinesIfNeeded();
        long l = serverLevel.m_46467_();
        LivingEntity livingEntity = this.m_5448_();
        ItemStack itemStack = this.m_21205_();
        CompoundTag compoundTag = this.getPersistentData();
        if (survivalActive(serverLevel) && this.modeActive && this.m_6084_() && !this.m_20159_() && this.hasManagedHand()) {
            boolean bl = livingEntity != null && this.mayAttackTarget(livingEntity);
            boolean bl1 = this.magazineState.selected() == SurvivorMagazines.Slot.BACKUP || this.magazineState.primary().loaded() == 0;
            LivingEntity livingEntity1 = bl1 ? this.immediateThreat(serverLevel, livingEntity, l) : null;
            if (bl
                && livingEntity1 != null
                && this.magazineState.selected() == SurvivorMagazines.Slot.BACKUP
                && (!this.gunBurst.active() || this.burstTarget != null && this.burstTarget.equals(livingEntity1.m_20148_()))) {
                livingEntity = livingEntity1;
                this.m_21563_().m_24960_(livingEntity1, 30.0F, 30.0F);
            }

            if (this.gunBurst.active() && (!bl || !livingEntity.m_20148_().equals(this.burstTarget) || this.burstWeapon != itemStack)) {
                this.gunBurst.interrupt("изменилась цель или предмет");
                this.finishGunBurst();
            }

            boolean bl2 = bl1 && this.contactMemory.close(l, livingEntity1 != null);
            SurvivorMagazines.Step step = SurvivorMagazines.step(this.magazineState, l, bl2, bl || bl2, this.gunBurst.active(), 34);
            boolean bl3 = !this.magazineState.equals(step.state());
            this.magazineState = step.state();
            switch (step.action()) {
                case SWITCH_PRIMARY:
                case SWITCH_BACKUP:
                    this.equipMagazineSelection();
                    serverLevel.m_5594_(null, this.m_20183_(), SoundEvents.f_11677_, SoundSource.NEUTRAL, 0.42F, 1.15F);
                    if (bl3) {
                        this.saveMagazines();
                    }

                    return;
                case START_RELOAD:
                    serverLevel.m_5594_(null, this.m_20183_(), SoundEvents.f_11843_, SoundSource.NEUTRAL, 0.45F, 1.1F);
                    break;
                case RELOAD_FINISHED:
                    serverLevel.m_5594_(null, this.m_20183_(), SoundEvents.f_11841_, SoundSource.NEUTRAL, 0.55F, 1.05F);
            }

            if (bl3) {
                this.saveMagazines();
            }

            if (step.action() == SurvivorMagazines.Action.READY && bl && (this.gunGoalRunning || this.gunBurst.active())) {
                boolean bl4 = this.gunBurst.active();
                ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
                if (resourceLocation != null) {
                    String string = resourceLocation.toString();
                    boolean bl5 = string.equals(compoundTag.m_128461_("shootermode_survival_game_shot_item"));
                    long m = bl5 && compoundTag.m_128441_("shootermode_survival_fallback_last_shot")
                        ? compoundTag.m_128454_("shootermode_survival_fallback_last_shot")
                        : -1L;
                    long n = bl5 ? compoundTag.m_128454_("shootermode_survival_game_shot_due") : 0L;
                    LivingEntity livingEntity2 = livingEntity;
                    SurvivorMagazineCombat.Result result = SurvivorMagazineCombat.fire(
                        this.gunBurst,
                        this.magazineState,
                        step.action(),
                        l,
                        this.cadence(itemStack),
                        m,
                        n,
                        serverLevel.f_46441_::m_188503_,
                        i -> SurvivorGameShot.fire(serverLevel, this, livingEntity2, i)
                    );
                    if (result.emitted()) {
                        if (!bl4 && this.gunBurst.active()) {
                            this.burstTarget = livingEntity2.m_20148_();
                            this.burstWeapon = itemStack;
                        }

                        this.lastGunPoseWeapon = itemStack;
                        this.magazineState = result.state();
                        compoundTag.m_128356_("shootermode_survival_fallback_last_shot", l);
                        compoundTag.m_128356_("shootermode_survival_game_shot_due", this.gunBurst.nextEligibleTick());
                        compoundTag.m_128359_("shootermode_survival_game_shot_item", string);
                        this.saveMagazines();
                    }

                    if (!this.gunBurst.active()) {
                        this.finishGunBurst();
                    }
                }
            }
        } else {
            if (this.gunBurst.active()) {
                this.gunBurst.interrupt("режим, посадка или оружие изменились");
            }

            this.finishGunBurst();
        }
    }

    private String magazineStatus() {
        if (!this.hasManagedHand()) {
            return "магазин не настроен";
        } else {
            SurvivorMagazines.Feed feed = this.magazineState.primary();
            SurvivorMagazines.Feed feed1 = this.magazineState.backup();
            SurvivorMagazines.Feed feed2 = this.magazineState.current();
            long l = feed2.reloadAt() < 0L ? 0L : Math.max(0L, feed2.reloadAt() - this.m_9236_().m_46467_());
            return "в руках "
                + (this.magazineState.selected() == SurvivorMagazines.Slot.PRIMARY ? "основное" : "запасное")
                + "; основное: "
                + feed.loaded()
                + "/"
                + feed.capacity()
                + ", резерв "
                + feed.reserve()
                + "; запасное: "
                + (feed1.capacity() == 0 ? "нет" : feed1.loaded() + "/" + feed1.capacity() + ", резерв " + feed1.reserve())
                + "; до конца перезарядки тиков: "
                + l;
        }
    }

    public String burstStatus() {
        ItemStack itemStack = this.m_21205_();
        ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
        boolean bl = SurvivorClassKits.isSbwFallbackItem(itemStack);
        SurvivorVirtualDamage.Base base = bl ? SurvivorVirtualDamage.forHeld(itemStack) : null;
        SurvivorBurstClock.Plan plan = bl ? this.cadence(itemStack) : null;
        return "предмет "
            + resourceLocation
            + "; режим/темп "
            + (
                plan == null
                    ? "не поддерживается"
                    : plan.mode()
                        + " / "
                        + plan.rpm()
                        + " выстрелов/мин"
                        + (plan.mode() == SurvivorBurstClock.Mode.BURST ? ", очередь " + plan.burstCount() : "")
                        + (plan.boltTicks() > 0 ? ", затвор " + plan.boltTicks() + " тиков" : "")
            )
            + (base == null ? "" : "; базовый урон " + base.hp() + " HP (" + (base.fromSbw() ? "Superb Warfare" : "резервное значение") + ")")
            + "; "
            + this.magazineStatus()
            + "; цель "
            + (this.m_5448_() == null ? "нет" : this.m_5448_().m_7755_().getString())
            + "; цель движения "
            + (this.gunGoalRunning ? "активна" : "нет")
            + "; поза поднятых рук (sync) "
            + (this.isGunAiming() ? "да" : "нет")
            + "; "
            + this.gunBurst.status();
    }

    private void finishGunBurst() {
        this.burstTarget = null;
        this.burstWeapon = ItemStack.f_41583_;
    }

    private void fireKitBow(ServerLevel serverLevel, LivingEntity livingEntity) {
        Arrow arrow = new Arrow(serverLevel, this);
        arrow.f_36705_ = Pickup.DISALLOWED;
        arrow.getPersistentData().m_128379_("shootermode_survivor_arrow", true);
        if (!this.hostile()) {
            arrow.getPersistentData().m_128362_("shootermode_neutral_arrow_target", livingEntity.m_20148_());
        }

        double d = livingEntity.m_20185_() - this.m_20185_();
        double e = livingEntity.m_20189_() - this.m_20189_();
        double f = livingEntity.m_20227_(0.3333333) - arrow.m_20186_();
        arrow.m_6686_(d, f + Math.sqrt(d * d + e * e) * 0.2, e, 1.5F, 4.0F);
        if (serverLevel.m_7967_(arrow)) {
            this.setKitArrows(this.getPersistentData().m_128451_("shootermode_survival_kit_arrows") - 1);
            this.m_5496_(SoundEvents.f_12382_, 0.8F, 1.0F);
        }
    }

    void setEncounterHome(BlockPos blockPos) {
        this.getPersistentData().m_128356_("shootermode_survival_npc_home", blockPos.m_121878_());
        this.m_21446_(blockPos, 18);
        this.restoredHome = true;
    }

    public boolean requestBoard(Entity entity) {
        if (!(this.m_9236_() instanceof ServerLevel serverLevel && survivalActive(serverLevel))) {
            return this.refuseBoarding(SurvivorNpc.BoardingStatus.INACTIVE);
        } else if (this.hostile() || !this.m_6084_()) {
            return this.refuseBoarding(SurvivorNpc.BoardingStatus.HOSTILE);
        } else if (this.boardTarget != null || this.m_20159_()) {
            return false;
        } else if (entity.m_9236_() != serverLevel || !entity.m_6084_()) {
            return this.refuseBoarding(SurvivorNpc.BoardingStatus.UNAVAILABLE);
        } else if (!SurvivorNpcTypes.isEncounterVehicle(entity)) {
            return this.refuseBoarding(SurvivorNpc.BoardingStatus.OTHER_VEHICLE);
        } else if (!entity.m_20197_().isEmpty()) {
            return this.refuseBoarding(SurvivorNpc.BoardingStatus.OCCUPIED);
        } else if (!SurvivorNpcRules.requestRange(this.m_20280_(entity)) || !this.m_21444_(entity.m_20183_())) {
            return this.refuseBoarding(SurvivorNpc.BoardingStatus.OUT_OF_RANGE);
        } else if (!SurvivorNpcRules.stationary(entity.m_20184_().m_165925_())) {
            return this.refuseBoarding(SurvivorNpc.BoardingStatus.MOVING);
        } else {
            this.boardTarget = entity.m_20148_();
            this.boardUntil = serverLevel.m_46467_() + 160L;
            this.boardingStatus = SurvivorNpc.BoardingStatus.APPROACHING;
            return true;
        }
    }

    private boolean refuseBoarding(SurvivorNpc.BoardingStatus boardingStatus) {
        this.boardingStatus = boardingStatus;
        return false;
    }

    private static boolean survivalActive(ServerLevel serverLevel) {
        return SurvivalEvents.activeIn(serverLevel);
    }

    @Override
    protected void m_8024_() {
        super.m_8024_();
        if (this.f_19797_ % 5 == 0 && this.m_9236_() instanceof ServerLevel serverLevel) {
            CampRecovery.observe(serverLevel, this);
        }

        if (this.m_9236_() instanceof ServerLevel serverLevel1) {
            if (!SurvivalScope.overworld(serverLevel1.m_46472_())) {
                if (this.modeActive) {
                    SurvivorMobility.apply(this.m_21051_(Attributes.f_22279_), false);
                }

                this.modeActive = false;
                if (this.m_5448_() != null) {
                    this.m_6710_(null);
                }

                this.aggression.clear();
                if (this.gunBurst.active()) {
                    this.gunBurst.interrupt("другое измерение");
                }

                this.finishGunBurst();
                if (this.boardTarget != null) {
                    this.finishBoarding(SurvivorNpc.BoardingStatus.INACTIVE);
                }

                this.f_19804_.m_135381_(GUN_AIMING, false);
                this.f_19804_.m_135381_(GUN_RELOADING, false);
            } else {
                if (!this.restoredHome) {
                    this.restoredHome = true;
                    if (this.getPersistentData().m_128441_("shootermode_survival_npc_home")) {
                        this.m_21446_(BlockPos.m_122022_(this.getPersistentData().m_128454_("shootermode_survival_npc_home")), 18);
                    }
                }

                if (this.f_19797_ >= this.nextModeCheck) {
                    this.nextModeCheck = this.f_19797_ + 20;
                    this.modeActive = survivalActive(serverLevel1);
                    SurvivorMobility.apply(this.m_21051_(Attributes.f_22279_), this.modeActive);
                    if (this.modeActive && this.f_19797_ >= this.nextKitCheck && this.serverClassId().isEmpty()) {
                        this.nextKitCheck = this.f_19797_ + 200;
                        SurvivorClassKits.apply(this, SurvivorClassKits.pick(serverLevel1, null));
                    }

                    if (!this.modeActive) {
                        if (!this.hostile()) {
                            this.aggression.clear();
                        }

                        if (this.m_5448_() != null) {
                            this.m_6710_(null);
                        }
                    } else if (this.m_5448_() != null && !this.mayAttackTarget(this.m_5448_())) {
                        this.m_6710_(null);
                    }

                    if (!this.modeActive && this.m_20202_() != null && SurvivorNpcTypes.isEncounterVehicle(this.m_20202_())) {
                        this.m_8127_();
                        this.boardingStatus = SurvivorNpc.BoardingStatus.INACTIVE;
                    } else if (this.boardingStatus == SurvivorNpc.BoardingStatus.MOUNTED && !this.m_20159_()) {
                        this.boardingStatus = SurvivorNpc.BoardingStatus.IDLE;
                    }
                }

                this.updatePresence(serverLevel1);
                if (!this.modeActive || this.nearby) this.tickParty(serverLevel1);
                if (this.modeActive && this.faction() == SurvivorNpcTypes.Faction.MILITARY && Math.floorMod((long)this.f_19797_ + this.m_19879_(), 120L) == 0L) {
                    SurvivorOutpost.offerAtVillage(serverLevel1, this);
                }

                this.tickGunBurst(serverLevel1);
                boolean bl = this.modeActive
                    && this.m_6084_()
                    && !this.m_20159_()
                    && survivalActive(serverLevel1)
                    && this.hasManagedHand()
                    && this.magazineState.current().reloadAt() >= 0L;
                this.f_19804_.m_135381_(GUN_RELOADING, bl);
                this.f_19804_
                    .m_135381_(
                        GUN_AIMING,
                        !bl
                            && this.m_6084_()
                            && !this.m_20159_()
                            && survivalActive(serverLevel1)
                            && !this.lastGunPoseWeapon.m_41619_()
                            && this.lastGunPoseWeapon == this.m_21205_()
                            && this.gunBurst.shouldPose(serverLevel1.m_46467_())
                    );
                if (this.boardTarget != null && this.f_19797_ % 10 == 0) {
                    Entity entity = serverLevel1.m_8791_(this.boardTarget);
                    if (!this.modeActive) {
                        this.finishBoarding(SurvivorNpc.BoardingStatus.INACTIVE);
                    } else if (serverLevel1.m_46467_() >= this.boardUntil) {
                        this.finishBoarding(SurvivorNpc.BoardingStatus.NO_PATH);
                    } else if (entity == null || !entity.m_6084_()) {
                        this.finishBoarding(SurvivorNpc.BoardingStatus.UNAVAILABLE);
                    } else if (!SurvivorNpcTypes.isEncounterVehicle(entity)) {
                        this.finishBoarding(SurvivorNpc.BoardingStatus.OTHER_VEHICLE);
                    } else if (!entity.m_20197_().isEmpty()) {
                        this.finishBoarding(SurvivorNpc.BoardingStatus.OCCUPIED);
                    } else if (!SurvivorNpcRules.stationary(entity.m_20184_().m_165925_())) {
                        this.finishBoarding(SurvivorNpc.BoardingStatus.MOVING);
                    } else if (this.m_21444_(entity.m_20183_()) && SurvivorNpcRules.approachRange(this.m_20280_(entity))) {
                        if (SurvivorNpcRules.reachableSeat(this.m_20280_(entity), this.m_142582_(entity))) {
                            if (this.m_7998_(entity, false)) {
                                this.finishBoarding(SurvivorNpc.BoardingStatus.MOUNTED);
                            }
                        } else {
                            this.m_21573_().m_5624_(entity, 1.1);
                        }
                    } else {
                        this.finishBoarding(SurvivorNpc.BoardingStatus.OUT_OF_RANGE);
                    }
                }
            }
        }
    }

    @Override
    public void m_7380_(CompoundTag tag) {
        super.m_7380_(tag);
        if (agenda != null) tag.m_128365_(SurvivorAgenda.KEY, agenda.save());
        Optional<AppearancePreset> appearance = appearancePreset();
        if (appearance.isPresent()) tag.m_128359_(NpcAppearanceId.SAVE_KEY, appearance.get().id());
        else tag.m_128473_(NpcAppearanceId.SAVE_KEY);
    }

    @Override
    public void m_7378_(CompoundTag tag) {
        super.m_7378_(tag);
        if (this.m_9236_() instanceof ServerLevel) {
            appearanceBirth.restored();
            boolean hasAppearanceString = tag.m_128425_(NpcAppearanceId.SAVE_KEY, 8);
            String appearance = NpcAppearanceId.readStored(hasAppearanceString, hasAppearanceString ? tag.m_128461_(NpcAppearanceId.SAVE_KEY) : null);
            this.f_19804_.m_135381_(APPEARANCE_ID, appearance);
        }
        agenda = tag.m_128425_(SurvivorAgenda.KEY, 10)
            ? SurvivorAgenda.read(tag.m_128469_(SurvivorAgenda.KEY), this.m_20148_()) : null;
        nextPresenceCheck = 0;
        nearby = false;
    }

    @Override
    protected void m_7472_(DamageSource source, int looting, boolean recentlyHit) {
        if (this.m_9236_() instanceof ServerLevel level && SurvivalEvents.activeIn(level)) {
            // Mob's default custom death drop randomly selects/damages equipped
            // items. In field survival move the actual slots once, without
            // duplicating the live hand from any cached kit data.
            NpcDeathLoot.equipment(this);
            if (agenda != null) agenda.pack.drop(this, true);
        } else {
            super.m_7472_(source, looting, recentlyHit);
            if (agenda != null) agenda.pack.drop(this, false);
        }
    }

    SurvivorAgenda agenda() {
        if (agenda == null) {
            agenda = new SurvivorAgenda(this.m_20148_());
            SurvivorRoute.importJourney(this, agenda);
        }
        return agenda;
    }

    private void updatePresence(ServerLevel level) {
        if (!modeActive) {
            nearby = false;
            nextPresenceCheck = 0;
            return;
        }
        long now = level.m_46467_();
        if (now >= nextPresenceCheck) {
            nearby = level.m_45914_(this.m_20185_(), this.m_20186_(), this.m_20189_(), SurvivorAgenda.RANGE);
            nextPresenceCheck = now + (nearby ? 20 : 80) + Math.floorMod(this.m_19879_(), 7);
        }
        if (nearby && Math.floorMod(now + this.m_19879_(), 20) == 0) {
            SurvivorAgenda state = agenda();
            state.advance();
            if (SurvivorCamp.resting(this)) {
                state.rest();
                if (state.seconds > 0) state.seconds--;
            }
        }
    }

    boolean routineReady() {
        return modeActive && nearby && partySocialIdle() && this.m_9236_() instanceof ServerLevel level
            && SurvivalEvents.activeIn(level);
    }

    SurvivorNpc partyLeader() {
        return canRegroup() ? loadedPartyLeader : null;
    }

    boolean companionOf(SurvivorNpc other) {
        if (this == other || this.hostile() != other.hostile() || !this.routineReady() || !other.routineReady()) return false;
        SurvivorNpc mine = partyLeader();
        SurvivorNpc theirs = other.partyLeader();
        return mine == other || theirs == this || mine != null && mine == theirs;
    }

    boolean routeLeader() {
        return this.modeActive
            && this.followersInRange > 0
            && !this.getPersistentData().m_128403_("shootermode_survival_party_leader")
            && this.getPersistentData().m_128425_("shootermode_survival_npc_home", 4);
    }

    boolean routeIdle() {
        return this.routeLeader() && this.routineReady();
    }

    BlockPos routeHome() {
        return BlockPos.m_122022_(this.getPersistentData().m_128454_("shootermode_survival_npc_home"));
    }

    private boolean canRegroup() {
        return this.modeActive && this.nearby
            && this.m_6084_()
            && !this.m_20159_()
            && this.boardTarget == null
            && this.m_5448_() == null
            && this.loadedPartyLeader != null
            && this.loadedPartyLeader.m_6084_()
            && !this.loadedPartyLeader.m_20159_()
            && this.loadedPartyLeader.m_9236_() == this.m_9236_()
            && this.m_20280_(this.loadedPartyLeader) <= 1764.0;
    }

    private void clearParty() {
        this.getPersistentData().m_128473_("shootermode_survival_party_leader");
        this.getPersistentData().m_128473_("shootermode_survival_party_raiders");
        this.loadedPartyLeader = null;
        this.missingPartyAt = -1L;
        this.f_19804_.m_135381_(RAIDER_CONTRACT, false);
        if (this.m_5448_() instanceof Player player && !this.mayAttackPlayer(player)) {
            this.m_6710_(null);
        }
    }

    private void tickParty(ServerLevel serverLevel) {
        if (!this.modeActive) {
            this.loadedPartyLeader = null;
            this.partyContact = null;
            this.followersInRange = 0;
        } else {
            long l = serverLevel.m_46467_();
            if (l >= this.nextPartyScan) {
                this.nextPartyScan = l + 40L + Math.floorMod(this.m_19879_(), 21);
                CompoundTag compoundTag = this.getPersistentData();
                this.f_19804_.m_135381_(RAIDER_CONTRACT, compoundTag.m_128471_("shootermode_survival_party_raiders"));
                if (compoundTag.m_128403_("shootermode_survival_party_leader")) {
                    UUID uUID = compoundTag.m_128342_("shootermode_survival_party_leader");
                    if (serverLevel.m_8791_(uUID) instanceof SurvivorNpc survivorNpc1
                        && survivorNpc1.m_6084_()
                        && SurvivorGroups.canFollow(this.faction(), this.m_20148_(), survivorNpc1.faction(), uUID)
                        && this.m_20280_(survivorNpc1) <= 1764.0
                        && !survivorNpc1.getPersistentData().m_128403_("shootermode_survival_party_leader")) {
                        this.loadedPartyLeader = survivorNpc1;
                        this.missingPartyAt = -1L;
                        return;
                    }

                    this.loadedPartyLeader = null;
                    if (this.missingPartyAt < 0L) {
                        this.missingPartyAt = l;
                    }

                    if (l - this.missingPartyAt < 600L) {
                        return;
                    }

                    this.clearParty();
                }

                if (!this.partySocialIdle()) {
                    this.partyContact = null;
                } else {
                    var list = serverLevel.m_6443_(
                        SurvivorNpc.class, this.m_20191_().m_82400_(42.0), survivorNpc6 -> survivorNpc6 != this && survivorNpc6.m_6084_()
                    );
                    HashMap<UUID, Integer> hashMap = new HashMap<>();

                    for (SurvivorNpc survivorNpc2 : list) {
                        CompoundTag compoundTag1 = survivorNpc2.getPersistentData();
                        if (compoundTag1.m_128403_("shootermode_survival_party_leader")) {
                            hashMap.merge(compoundTag1.m_128342_("shootermode_survival_party_leader"), 1, Integer::sum);
                        }
                    }

                    this.followersInRange = hashMap.getOrDefault(this.m_20148_(), 0);
                    if (this.followersInRange > 0) {
                        this.partyContact = null;
                    } else {
                        SurvivorNpc survivorNpc4 = null;
                        double e = 900.0;

                        for (SurvivorNpc survivorNpc3 : list) {
                            double d = this.m_20280_(survivorNpc3);
                            if (!(d > e)
                                && survivorNpc3.partySocialIdle()
                                && !survivorNpc3.getPersistentData().m_128403_("shootermode_survival_party_leader")
                                && SurvivorGroups.canFollow(this.faction(), this.m_20148_(), survivorNpc3.faction(), survivorNpc3.m_20148_())
                                && this.m_21574_().m_148306_(survivorNpc3)
                                && survivorNpc3.m_21574_().m_148306_(this)
                                && hashMap.getOrDefault(survivorNpc3.m_20148_(), 0) < 3
                                && survivorNpc3.followersInRange < 3) {
                                survivorNpc4 = survivorNpc3;
                                e = d;
                            }
                        }

                        if (survivorNpc4 == null) {
                            this.partyContact = null;
                        } else {
                            UUID uUID1 = survivorNpc4.m_20148_();
                            if (SurvivorGroups.confirmedContact(this.partyContact, uUID1, this.partyContactAt, l)) {
                                if (loadedFollowerCount(serverLevel, survivorNpc4) < 3) {
                                    this.bindParty(survivorNpc4);
                                } else {
                                    this.partyContact = null;
                                }
                            } else {
                                this.partyContact = uUID1;
                                this.partyContactAt = l;
                                if (e <= 144.0) {
                                    this.m_21563_().m_24960_(survivorNpc4, 25.0F, 30.0F);
                                    if (survivorNpc4.followersInRange == 0) {
                                        survivorNpc4.m_21563_().m_24960_(this, 25.0F, 30.0F);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static int loadedFollowerCount(ServerLevel serverLevel, SurvivorNpc survivorNpc) {
        UUID uUID = survivorNpc.m_20148_();
        return serverLevel.m_6443_(
                SurvivorNpc.class,
                survivorNpc.m_20191_().m_82400_(42.0),
                survivorNpc2 -> survivorNpc2 != survivorNpc
                    && survivorNpc2.m_6084_()
                    && survivorNpc2.getPersistentData().m_128403_("shootermode_survival_party_leader")
                    && uUID.equals(survivorNpc2.getPersistentData().m_128342_("shootermode_survival_party_leader"))
            )
            .size();
    }

    private boolean partySocialIdle() {
        return this.m_6084_() && !this.m_20159_() && this.boardTarget == null && this.m_5448_() == null;
    }

    public boolean tryJoinParty(SurvivorNpc survivorNpc1) {
        if (this.m_9236_() instanceof ServerLevel serverLevel
            && survivalActive(serverLevel)
            && this.m_6084_()
            && !this.m_20159_()
            && survivorNpc1.m_9236_() == serverLevel
            && survivorNpc1.m_6084_()
            && !survivorNpc1.m_20159_()
            && this.m_21444_(survivorNpc1.m_20183_())
            && !(this.m_20280_(survivorNpc1) > 900.0)
            && !this.getPersistentData().m_128403_("shootermode_survival_party_leader")
            && !survivorNpc1.getPersistentData().m_128403_("shootermode_survival_party_leader")
            && this.followersInRange <= 0
            && survivorNpc1.followersInRange < 3
            && loadedFollowerCount(serverLevel, survivorNpc1) < 3
            && SurvivorGroups.canFollow(this.faction(), this.m_20148_(), survivorNpc1.faction(), survivorNpc1.m_20148_())) {
            this.bindParty(survivorNpc1);
            return true;
        } else {
            return false;
        }
    }

    private void bindParty(SurvivorNpc survivorNpc1) {
        CompoundTag compoundTag = this.getPersistentData();
        this.loadedPartyLeader = survivorNpc1;
        this.partyContact = null;
        survivorNpc1.followersInRange = Math.min(3, survivorNpc1.followersInRange + 1);
        compoundTag.m_128362_("shootermode_survival_party_leader", survivorNpc1.m_20148_());
        boolean bl = this.faction() == SurvivorNpcTypes.Faction.MERCENARY && survivorNpc1.faction() == SurvivorNpcTypes.Faction.MARAUDER;
        compoundTag.m_128379_("shootermode_survival_party_raiders", bl);
        this.f_19804_.m_135381_(RAIDER_CONTRACT, bl);
    }

    private void finishBoarding(SurvivorNpc.BoardingStatus boardingStatus) {
        this.boardTarget = null;
        this.boardingStatus = boardingStatus;
        this.m_21573_().m_26573_();
    }

    @Override
    protected InteractionResult m_6071_(Player player, InteractionHand interactionHand) {
        if (this.hostile() || interactionHand != InteractionHand.MAIN_HAND) {
            return super.m_6071_(player, interactionHand);
        } else if (this.m_9236_().f_46443_) {
            return InteractionResult.SUCCESS;
        } else if (this.m_9236_() instanceof ServerLevel serverLevel
            && survivalActive(serverLevel)
            && !player.m_5833_()
            && player.m_6084_()
            && !this.aggression.hostileTo(player.m_20148_(), serverLevel.m_46467_())) {
            long l = serverLevel.m_46467_();
            if (this.nextTalkAt.getOrDefault(player.m_20148_(), 0L) > l) {
                return InteractionResult.CONSUME;
            } else {
                if (this.nextTalkAt.size() >= 24) {
                    this.nextTalkAt.values().removeIf(long1 -> long1 <= l);
                }

                if (this.nextTalkAt.size() >= 24) {
                    return InteractionResult.CONSUME;
                } else {
                    this.nextTalkAt.put(player.m_20148_(), l + 60L);
                    if (!(player instanceof ServerPlayer serverPlayer && SurvivorDialogue.eligible(serverPlayer, this))) {
                        return InteractionResult.PASS;
                    } else if (!this.boardingStatus.text().isEmpty()) {
                        SurvivorDialogue.show(serverPlayer, this, "info", this.boardingStatus.text(), "");
                        return InteractionResult.CONSUME;
                    } else if (!player.m_6144_() && CampRecovery.interact(serverPlayer, this)) {
                        return InteractionResult.CONSUME;
                    } else if (!player.m_6144_() && SurvivorOutpost.interact(serverPlayer, this)) {
                        return InteractionResult.CONSUME;
                    } else if (SurvivorErrands.interact(serverPlayer, this)) {
                        return InteractionResult.CONSUME;
                    } else {
                        String string = switch (this.faction()) {
                            case MILITARY -> "Если заметишь заражённых, не веди их к лагерю.";
                            case MERCENARY -> "Я не ищу драки. Дай пройти, и разойдёмся.";
                            default -> switch (this.f_19796_.m_188503_(3)) {
                                case 0 -> "Эфир по вечерам шумит. Держи рацию под рукой.";
                                case 1 -> "В темноте иногда проще переждать шум, чем искать его источник.";
                                default -> "Если услышишь только обрывки, попробуй поймать передачу с другого места.";
                            };
                        };
                        SurvivorDialogue.show(serverPlayer, this, "info", string, "");
                        return InteractionResult.CONSUME;
                    }
                }
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    public static enum BoardingStatus {
        IDLE(""),
        APPROACHING("Иду к машине."),
        MOUNTED("Я в машине."),
        INACTIVE("Выживание сейчас не активно."),
        HOSTILE("Этот персонаж не участвует в посадке."),
        OTHER_VEHICLE("Эта машина не принадлежит встрече."),
        OCCUPIED("Машина занята."),
        OUT_OF_RANGE("Машина слишком далеко."),
        MOVING("Дождусь, пока машина остановится."),
        UNAVAILABLE("Машина больше не доступна."),
        NO_PATH("Не нашёл путь к машине.");

        private final String text;

        private BoardingStatus(String string1) {
            this.text = string1;
        }

        public String text() {
            return this.text;
        }
    }

    UUID dialogueBoardTarget() {
        return this.boardTarget;
    }
}
