package dev.shootermode.survival;

import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.npc.NpcDeathLoot;
import dev.shootermode.survival.npc.SurvivorNpc;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.survival.pack.FieldPacks;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;

public final class RecoveryLoot {
    public static final String NAME = "Рюкзак · ПКМ";
    static final String OWNER = "ShooterLostOwnerV1";
    static final String ITEMS = "ShooterLostItemsV1";
    public static final String NPC = "ShooterNpcLootV1";
    private static final Map<ServerLevel, Map<UUID, RecoveryLoot.Candidate>> pending = new WeakHashMap<>();
    private static final Set<UUID> busy = new HashSet<>();
    private static final Set<UUID> claimants = new HashSet<>();

    private RecoveryLoot() {
    }

    public static void register() {
        IEventBus iEventBus = MinecraftForge.EVENT_BUS;
        iEventBus.addListener(EventPriority.LOWEST, RecoveryLoot::capture);
        iEventBus.addListener(EventPriority.LOWEST, RecoveryLoot::tick);
        iEventBus.addListener(RecoveryLoot::interact);
        iEventBus.addListener(RecoveryLoot::specific);
        iEventBus.addListener(RecoveryLoot::leave);
        iEventBus.addListener(EventPriority.LOWEST, RecoveryLoot::joined);
    }

    static void capture(LivingDropsEvent event) {
        if (event.isCanceled() || !(event.getEntity().m_9236_() instanceof ServerLevel level)) return;
        Entity source = event.getEntity();
        boolean npc = source instanceof SurvivorNpc && SurvivalEvents.activeIn(level)
            && level.m_46469_().m_46207_(GameRules.f_46135_);
        if (!npc) {
            if (!(source instanceof ServerPlayer player) || !Reentry.inScope(player)
                    || Reentry.guarded(player) || level.m_46469_().m_46207_(GameRules.f_46133_)) return;
            // Worn pack belongs to the existing normal player death pipeline.
            FieldPacks.collectDeathDrop(player, event.getDrops());
        }
        LinkedHashMap<UUID, ItemEntity> drops = new LinkedHashMap<>();
        for (ItemEntity item : event.getDrops()) {
            if (item != null && item.getClass() == ItemEntity.class
                    && (!npc || NpcDeathLoot.matches(item, source.m_20148_()))) {
                drops.putIfAbsent(item.m_20148_(), item);
            }
        }
        if (!drops.isEmpty()) {
            Candidate candidate = new Candidate(event, source.m_20148_(), source.m_20185_(), source.m_20186_(),
                source.m_20189_(), source.m_20183_(), List.copyOf(drops.values()), npc);
            pending.computeIfAbsent(level, key -> new LinkedHashMap<>()).putIfAbsent(candidate.owner, candidate);
        }
    }

    private static void tick(ServerTickEvent serverTickEvent) {
        if (serverTickEvent.phase == Phase.END) {
            flush(serverTickEvent.getServer().m_129783_());
        }
    }

    static void flush(ServerLevel serverLevel) {
        var map = pending.remove(serverLevel);
        if (map != null) {
            for (RecoveryLoot.Candidate candidate : map.values()) {
                pack(serverLevel, candidate);
            }
        }
    }

    private static boolean present(ServerLevel serverLevel, ItemEntity itemEntity) {
        return !itemEntity.m_213877_()
            && itemEntity.m_9236_() == serverLevel
            && serverLevel.m_8791_(itemEntity.m_20148_()) == itemEntity
            && !itemEntity.m_32055_().m_41619_();
    }

    private static boolean same(ItemStack itemStack, ItemStack itemStack1) {
        return itemStack.m_41613_() == itemStack1.m_41613_() && ItemStack.m_150942_(itemStack, itemStack1);
    }

    private static CompoundTag encode(ItemStack itemStack) {
        if (itemStack.m_41619_()) {
            return null;
        } else {
            try {
                CompoundTag compoundTag = itemStack.m_41739_(new CompoundTag());
                ItemStack itemStack1 = ItemStack.m_41712_(compoundTag.m_6426_());
                return same(itemStack, itemStack1) && compoundTag.equals(itemStack1.m_41739_(new CompoundTag())) ? compoundTag : null;
            } catch (RuntimeException runtimeException) {
                return null;
            }
        }
    }

    private static void pack(ServerLevel serverLevel, RecoveryLoot.Candidate candidate) {
        if (!candidate.event.isCanceled()
            && serverLevel.m_46805_(candidate.pos)
            && !(candidate.y < serverLevel.m_141937_())
            && !(candidate.y >= serverLevel.m_151558_())
            && Double.isFinite(candidate.x + candidate.y + candidate.z)
            && !candidate.drops.stream().noneMatch(itemEntity1 -> present(serverLevel, itemEntity1))) {
            EntityType entityType = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("minecraft:interaction"));
            if (entityType != null && entityType.m_20615_(serverLevel) instanceof Interaction interaction) {
                interaction.m_6034_(candidate.x, candidate.y, candidate.z);
                interaction.m_6593_(Component.m_237113_("Рюкзак · ПКМ"));
                CompoundTag compoundTag1 = interaction.getPersistentData();
                compoundTag1.m_128362_("ShooterLostOwnerV1", candidate.owner);
                if (candidate.npc) compoundTag1.m_128379_(NPC,true);
                ListTag listTag = new ListTag();
                compoundTag1.m_128365_("ShooterLostItemsV1", listTag);
                if (serverLevel.m_7967_(interaction) && serverLevel.m_8791_(interaction.m_20148_()) == interaction && !interaction.m_213877_()) {
                    for (ItemEntity itemEntity : candidate.drops) {
                        if (present(serverLevel, itemEntity) && !interaction.m_213877_()
                                && (!candidate.npc || NpcDeathLoot.matches(itemEntity,candidate.owner))) {
                            CompoundTag compoundTag = encode(itemEntity.m_32055_());
                            if (compoundTag != null && present(serverLevel, itemEntity)) {
                                itemEntity.m_146870_();
                                if (itemEntity.m_213877_()) {
                                    listTag.add(compoundTag);
                                }
                            }
                        }
                    }

                    if (listTag.isEmpty()) {
                        interaction.m_146870_();
                    } else if (!candidate.npc) {
                        RecoveryMarks.of(serverLevel).note(interaction.m_20148_(), candidate.owner, candidate.pos);
                    }
                }
            }
        }
    }

    static boolean bag(Entity entity) {
        return entity instanceof Interaction
            && entity.getPersistentData().m_128403_("ShooterLostOwnerV1")
            && entity.getPersistentData().m_128423_("ShooterLostItemsV1") instanceof ListTag;
    }

    private static void joined(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (!entityJoinLevelEvent.isCanceled() && entityJoinLevelEvent.getLevel() instanceof ServerLevel serverLevel && bag(entityJoinLevelEvent.getEntity())) {
            Entity entity = entityJoinLevelEvent.getEntity();
            if (!entity.getPersistentData().m_128471_(NPC)
                    && entity.getPersistentData().m_128423_("ShooterLostItemsV1") instanceof ListTag listTag && !listTag.isEmpty()) {
                RecoveryMarks.of(serverLevel).note(entity.m_20148_(), entity.getPersistentData().m_128342_("ShooterLostOwnerV1"), entity.m_20183_());
            }
        }
    }

    private static void leave(EntityLeaveLevelEvent entityLeaveLevelEvent) {
        Entity entity = entityLeaveLevelEvent.getEntity();
        if (entityLeaveLevelEvent.getLevel() instanceof ServerLevel serverLevel && bag(entity) && entity.m_146911_() != null && entity.m_146911_().m_146965_()) {
            RecoveryMarks.of(serverLevel).forget(entity.m_20148_());
        }
    }

    static void interact(EntityInteract entityInteract) {
        click(entityInteract, entityInteract.getTarget());
    }

    static void specific(EntityInteractSpecific entityInteractSpecific) {
        click(entityInteractSpecific, entityInteractSpecific.getTarget());
    }

    private static void click(PlayerInteractEvent playerInteractEvent, Entity entity) {
        if (!playerInteractEvent.isCanceled()
            && playerInteractEvent.getEntity() instanceof ServerPlayer serverPlayer
            && bag(entity)
            && Reentry.inScope(serverPlayer)) {
            playerInteractEvent.setCancellationResult(InteractionResult.SUCCESS);
            playerInteractEvent.setCanceled(true);
            if (playerInteractEvent.getHand() == InteractionHand.MAIN_HAND) {
                int i = take(serverPlayer, entity);
                if (i >= 0) {
                    serverPlayer.m_5661_(Component.m_237113_(i == 0 ? "Нет подходящего места для вещей." : "Получено предметов · " + i), true);
                }
            }
        }
    }

    static int take(ServerPlayer serverPlayer, Entity entity) {
        if (bag(entity)
            && Reentry.inScope(serverPlayer)
            && !Reentry.guarded(serverPlayer)
            && serverPlayer.m_6084_()
            && !serverPlayer.m_213877_()
            && !entity.m_213877_()
            && serverPlayer.m_284548_() == entity.m_9236_()
            && serverPlayer.m_284548_().m_8791_(entity.m_20148_()) == entity
            && !(serverPlayer.m_20280_(entity) > 20.25)
            && serverPlayer.m_142582_(entity)
            && serverPlayer.f_36096_ == serverPlayer.f_36095_
            && serverPlayer.f_36095_.getClass() == InventoryMenu.class
            && serverPlayer.f_36095_.m_142621_().m_41619_()) {
            UUID uUID = entity.m_20148_();
            if (!busy.add(uUID)) {
                return -1;
            } else if (!claimants.add(serverPlayer.m_20148_())) {
                busy.remove(uUID);
                return -1;
            } else {
                int i;
                try {
                    i = transfer(serverPlayer, entity);
                } finally {
                    busy.remove(uUID);
                    claimants.remove(serverPlayer.m_20148_());
                }

                return i;
            }
        } else {
            return -1;
        }
    }

    private static int transfer(ServerPlayer serverPlayer, Entity entity) {
        CompoundTag compoundTag = entity.getPersistentData();
        if (!(compoundTag.m_128423_("ShooterLostItemsV1") instanceof ListTag listTag)) {
            return -1;
        } else if (listTag.isEmpty()) {
            RecoveryMarks.of(serverPlayer.m_284548_()).forget(entity.m_20148_());
            entity.m_146870_();
            return -1;
        } else {
            Inventory inventory = serverPlayer.m_150109_();
            LinkedHashMap<Integer, ItemStack> linkedHashMap = new LinkedHashMap<>();
            ListTag listTag1 = new ListTag();
            int i = 0;
            CompoundTag compoundTag1;
            Iterator iterator = listTag.iterator();

            while (true) {
                ItemStack itemStack;
                while (true) {
                    if (!iterator.hasNext()) {
                        if (i == 0) {
                            return 0;
                        }

                        if (!entity.m_213877_() && compoundTag.m_128423_("ShooterLostItemsV1") == listTag) {
                            LinkedHashMap<Integer, ItemStack> linkedHashMap2 = new LinkedHashMap<>();
                            LinkedHashMap<Integer, CompoundTag> linkedHashMap3 = new LinkedHashMap<>();

                            for (Entry entry : linkedHashMap.entrySet()) {
                                CompoundTag compoundTag3 = encode((ItemStack)entry.getValue());
                                if (compoundTag3 == null) {
                                    return -1;
                                }

                                linkedHashMap3.put((Integer)entry.getKey(), compoundTag3);
                                linkedHashMap2.put((Integer)entry.getKey(), inventory.m_8020_((Integer)entry.getKey()));
                            }

                            try {
                                for (Entry entry1 : linkedHashMap.entrySet()) {
                                    inventory.m_6836_((Integer)entry1.getKey(), (ItemStack)entry1.getValue());
                                }

                                for (Entry entry2 : linkedHashMap3.entrySet()) {
                                    if (!((CompoundTag)entry2.getValue()).equals(encode(inventory.m_8020_((Integer)entry2.getKey())))) {
                                        throw new IllegalStateException("inventory changed");
                                    }
                                }

                                if (entity.m_213877_() || compoundTag.m_128423_("ShooterLostItemsV1") != listTag) {
                                    throw new IllegalStateException();
                                }

                                compoundTag.m_128365_("ShooterLostItemsV1", listTag1);
                            } catch (RuntimeException runtimeException) {
                                for (Entry entry3 : linkedHashMap2.entrySet()) {
                                    if (inventory.m_8020_((Integer)entry3.getKey()) != entry3.getValue()) {
                                        inventory.m_6836_((Integer)entry3.getKey(), (ItemStack)entry3.getValue());
                                    }
                                }

                                return -1;
                            }

                            if (listTag1.isEmpty()) {
                                RecoveryMarks.of(serverPlayer.m_284548_()).forget(entity.m_20148_());
                                entity.m_146870_();
                            }

                            inventory.m_6596_();
                            serverPlayer.f_36095_.m_38946_();
                            return i;
                        }

                        return -1;
                    }

                    Tag tag = (Tag)iterator.next();
                    if (tag instanceof CompoundTag) {
                        compoundTag1 = (CompoundTag)tag;
                        try {
                            itemStack = ItemStack.m_41712_(compoundTag1.m_6426_());
                            break;
                        } catch (RuntimeException runtimeException1) {
                            listTag1.add(compoundTag1);
                        }
                    } else {
                        listTag1.add(tag);
                    }
                }

                if (!itemStack.m_41619_() && compoundTag1.equals(encode(itemStack))) {
                    var linkedHashMap1 = new LinkedHashMap<>(linkedHashMap);
                    int j = stage(serverPlayer, inventory, linkedHashMap, itemStack);
                    if (j == itemStack.m_41613_()) {
                        listTag1.add(compoundTag1);
                    } else {
                        if (j > 0) {
                            CompoundTag compoundTag2 = encode(itemStack.m_255036_(j));
                            if (compoundTag2 == null) {
                                linkedHashMap = linkedHashMap1;
                                listTag1.add(compoundTag1);
                                continue;
                            }

                            listTag1.add(compoundTag2);
                        }

                        i += itemStack.m_41613_() - j;
                    }
                } else {
                    listTag1.add(compoundTag1);
                }
            }
        }
    }

    private static int stage(ServerPlayer serverPlayer, Inventory inventory, Map<Integer, ItemStack> map, ItemStack itemStack) {
        int i = itemStack.m_41613_();

        for (int j = 0; j < 2 && i > 0; j++) {
            for (int step = 0; step < 36 && i > 0; step++) {
                int k = FieldLoadout.supply(itemStack) ? (step + FieldLoadout.WEAPONS) % 36 :
                    FieldLoadout.weapon(itemStack) ? step : (step + 9) % 36;
                if (!FieldLoadout.accepts(k, itemStack)) continue;
                ItemStack itemStack1 = map.getOrDefault(k, inventory.m_8020_(k));
                boolean bl = itemStack1.m_41619_();
                if (bl == (j == 1) && (bl || ItemStack.m_150942_(itemStack1, itemStack))) {
                    if (!bl) {
                        CompoundTag compoundTag = encode(itemStack1.m_255036_(1));
                        if (compoundTag == null || !compoundTag.equals(encode(itemStack.m_255036_(1)))) {
                            continue;
                        }
                    }

                    Slot slot = serverPlayer.f_36095_.m_38853_(k < 9 ? 36 + k : k);
                    if (slot.f_40218_ == inventory && slot.m_150661_() == k && slot.m_6659_() && slot.m_5857_(itemStack)) {
                        int l = bl ? 0 : itemStack1.m_41613_();
                        int m = Math.min(i, Math.min(slot.m_5866_(itemStack), itemStack.m_41741_()) - l);
                        if (m > 0) {
                            ItemStack itemStack2 = (bl ? itemStack : itemStack1).m_255036_(l + m);
                            if (itemStack2.m_41613_() == l + m
                                && ItemStack.m_150942_(itemStack, itemStack2)
                                && (!bl || k < 9 || FieldGrid.stageExact(inventory, map, itemStack2, k))) {
                                map.put(k, itemStack2);
                                i -= m;
                            }
                        }
                    }
                }
            }
        }

        return i;
    }

    private record Candidate(LivingDropsEvent event, UUID owner, double x, double y, double z, BlockPos pos, List<ItemEntity> drops, boolean npc) {
    }
}
