package dev.shootermode.survival.npc;

import dev.shootermode.data.ClassDef;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.KitUtil;
import dev.shootermode.survival.SurvivalEvents;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class ZombieInfection {
    private static final String INFECTED = "shootermode_infected_survivor";
    private static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final WeakHashMap<ServerLevel, List<LivingDamageEvent>> PENDING = new WeakHashMap<>();

    private ZombieInfection() {
    }

    public static boolean isInfectedSurvivor(Zombie zombie) {
        return zombie.getPersistentData().m_128471_("shootermode_infected_survivor");
    }

    private static boolean active(ServerLevel serverLevel) {
        return SurvivalEvents.activeIn(serverLevel) && serverLevel.m_46791_() != Difficulty.PEACEFUL;
    }

    private static boolean zombieMelee(DamageSource damageSource) {
        return damageSource.m_276093_(DamageTypes.f_268566_) && damageSource.m_7639_() instanceof Zombie && damageSource.m_7640_() == damageSource.m_7639_();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent livingDamageEvent) {
        if (livingDamageEvent.getEntity() instanceof SurvivorNpc survivorNpc
            && survivorNpc.m_9236_() instanceof ServerLevel serverLevel
            && zombieMelee(livingDamageEvent.getSource())
            && active(serverLevel)) {
            PENDING.computeIfAbsent(serverLevel, serverLevel1 -> new ArrayList<>()).add(livingDamageEvent);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent livingDeathEvent) {
        if (livingDeathEvent.getEntity() instanceof SurvivorNpc survivorNpc && survivorNpc.m_9236_() instanceof ServerLevel serverLevel && active(serverLevel)) {
            var list = PENDING.get(serverLevel);
            if (list != null && !list.isEmpty()) {
                ArrayList<LivingDamageEvent> arrayList = new ArrayList<>();
                list.removeIf(livingDamageEvent1 -> {
                    if (livingDamageEvent1.getEntity() != survivorNpc) {
                        return false;
                    } else {
                        arrayList.add(livingDamageEvent1);
                        return true;
                    }
                });

                for (LivingDamageEvent livingDamageEvent : arrayList) {
                    if (tryHit(serverLevel, survivorNpc, livingDamageEvent)) {
                        livingDeathEvent.setCanceled(true);
                        return;
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent serverTickEvent) {
        if (serverTickEvent.phase == Phase.END) {
            ServerLevel serverLevel = serverTickEvent.getServer().m_129783_();
            var list = PENDING.remove(serverLevel);
            if (list != null && active(serverLevel)) {
                for (LivingDamageEvent livingDamageEvent : list) {
                    SurvivorNpc survivorNpc = (SurvivorNpc)livingDamageEvent.getEntity();
                    if (survivorNpc.m_6084_() && survivorNpc.m_9236_() == serverLevel) {
                        tryHit(serverLevel, survivorNpc, livingDamageEvent);
                    }
                }
            }
        }
    }

    private static boolean tryHit(ServerLevel serverLevel, SurvivorNpc survivorNpc, LivingDamageEvent livingDamageEvent) {
        if (!survivorNpc.m_213877_()
            && ZombieInfectionRules.effective(livingDamageEvent.isCanceled(), livingDamageEvent.getAmount(), zombieMelee(livingDamageEvent.getSource()))
            && ZombieInfectionRules.infected(serverLevel.f_46441_.m_188503_(100))) {
            Zombie zombie = EntityType.f_20501_.m_20615_(serverLevel);
            if (zombie == null) {
                return false;
            } else {
                zombie.m_7678_(survivorNpc.m_20185_(), survivorNpc.m_20186_(), survivorNpc.m_20189_(), survivorNpc.m_146908_(), 0.0F);
                zombie.m_6863_(false);
                AABB aABB = zombie.m_20191_();
                if (!serverLevel.m_6857_().m_61937_(zombie.m_20183_())) {
                    return false;
                } else {
                    for (int i = Mth.m_14107_(aABB.f_82288_ - 2.0) >> 4; i <= Mth.m_14107_(aABB.f_82291_ + 2.0) >> 4; i++) {
                        for (int j = Mth.m_14107_(aABB.f_82290_ - 2.0) >> 4; j <= Mth.m_14107_(aABB.f_82293_ + 2.0) >> 4; j++) {
                            if (serverLevel.m_7726_().m_7131_(i, j) == null) {
                                return false;
                            }
                        }
                    }

                    if (serverLevel.m_186434_(zombie, aABB).iterator().hasNext()) {
                        return false;
                    } else {
                        zombie.getPersistentData().m_128379_("shootermode_infected_survivor", true);
                        zombie.m_21553_(false);
                        int k = serverLevel.f_46441_.m_188503_(100);
                        ArrayList arrayList = new ArrayList(ARMOR.length);

                        for (EquipmentSlot equipmentSlot : ARMOR) {
                            if (!survivorNpc.m_6844_(equipmentSlot).m_41619_()) {
                                arrayList.add(equipmentSlot);
                            }
                        }

                        Collections.shuffle(arrayList, new Random(serverLevel.f_46441_.m_188505_()));
                        int l = ZombieInfectionRules.armorCount(k, arrayList.size(), serverLevel.f_46441_.m_188503_(Math.max(1, arrayList.size() - 1)));

                        for (EquipmentSlot equipmentSlot1 : EquipmentSlot.values()) {
                            zombie.m_21409_(equipmentSlot1, 0.0F);
                        }

                        for (int m = 0; m < l; m++) {
                            EquipmentSlot equipmentSlot2 = (EquipmentSlot)arrayList.get(m);
                            zombie.m_8061_(equipmentSlot2, survivorNpc.m_6844_(equipmentSlot2).m_255036_(1));
                        }

                        if (ZombieInfectionRules.keepGun(k, true)) {
                            ItemStack itemStack = legitGun(survivorNpc);
                            if (!itemStack.m_41619_()) {
                                zombie.m_8061_(EquipmentSlot.MAINHAND, SurvivorSbwCadence.copySelectedMode(itemStack));
                            }
                        }

                        if (!serverLevel.m_7967_(zombie)) {
                            return false;
                        } else {
                            survivorNpc.m_146870_();
                            return true;
                        }
                    }
                }
            }
        } else {
            return false;
        }
    }

    private static ItemStack legitGun(SurvivorNpc survivorNpc) {
        ItemStack itemStack = survivorNpc.m_21205_();
        if (SurvivorClassKits.isSbwFallbackItem(itemStack)) {
            return itemStack;
        } else {
            ItemStack itemStack1 = survivorNpc.m_21206_();
            if (SurvivorClassKits.isSbwFallbackItem(itemStack1)) {
                return itemStack1;
            } else {
                ClassDef classDef = ClassStore.get(survivorNpc.serverClassId());
                return classDef != null && classDef.kit != null
                    ? classDef.kit
                        .stream()
                        .filter(kitEntry -> kitEntry != null && kitEntry.nbt != null && kitEntry.slot >= 0 && kitEntry.slot <= 40)
                        .sorted(Comparator.comparingInt(kitEntry -> kitEntry.slot))
                        .limit(41L)
                        .map(kitEntry -> KitUtil.decode(kitEntry.nbt))
                        .filter(SurvivorClassKits::isSbwFallbackItem)
                        .findFirst()
                        .orElse(ItemStack.f_41583_)
                    : ItemStack.f_41583_;
            }
        }
    }
}
