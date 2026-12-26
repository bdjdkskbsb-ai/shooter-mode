package dev.shootermode.survival;

import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.npc.NpcDeathLoot;
import dev.shootermode.survival.npc.SurvivorNpc;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.survival.pack.FieldPacks;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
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
            if (playerInteractEvent.getHand() == InteractionHand.MAIN_HAND && canOpen(serverPlayer, entity)) {
                // Whole-container pickup belongs to the next stage. Never sweep the contents
                // when the player intended to carry the intact bag.
                if (serverPlayer.m_6144_()) {
                    serverPlayer.m_5661_(Component.m_237113_("Подбор целого рюкзака пока недоступен."), true);
                } else {
                    ListTag current=contents(entity);
                    if (current!=null && current.isEmpty()) {
                        retireEmpty(serverPlayer,entity,current);
                        serverPlayer.m_5661_(Component.m_237113_("Рюкзак пуст."),true);
                    } else RecoveryMenu.open(serverPlayer, entity);
                }
            }
        }
    }

    static boolean accessible(ServerPlayer player, Entity entity) {
        return entity != null && bag(entity) && Reentry.inScope(player)
            && !Reentry.guarded(player) && player.m_6084_() && !player.m_213877_()
            && !entity.m_213877_() && player.m_284548_() == entity.m_9236_()
            && player.m_284548_().m_8791_(entity.m_20148_()) == entity
            && player.m_20280_(entity) <= 20.25 && player.m_142582_(entity)
            && player.f_36095_.getClass() == InventoryMenu.class
            && player.f_36095_.m_142621_().m_41619_();
    }

    static boolean canOpen(ServerPlayer player, Entity entity) {
        return accessible(player, entity) && player.f_36096_ == player.f_36095_;
    }

    static ListTag contents(Entity entity) {
        Tag tag = entity.getPersistentData().m_128423_(ITEMS);
        return tag instanceof ListTag list ? list : null;
    }

    /** Only exact, bounded rows can become a selectable descriptor or transfer source. */
    static ItemStack decodeRow(Tag raw) {
        if (!(raw instanceof CompoundTag tag) || !bounded(raw)) return ItemStack.f_41583_;
        try {
            ItemStack stack = ItemStack.m_41712_(tag.m_6426_());
            return !stack.m_41619_() && stack.m_41613_() > 0 && stack.m_41613_() <= stack.m_41741_()
                && tag.equals(encode(stack)) ? stack : ItemStack.f_41583_;
        } catch (RuntimeException failure) {
            return ItemStack.f_41583_;
        }
    }

    // Bounded depth, entries and string/array sizes before recursive copy/serialization.
    // Locked rows stay in the original list byte-for-byte; no lossy rewrite.
    static boolean bounded(Tag raw) {
        return spend(raw, 0, new long[]{16384, 1024});
    }

    private static boolean spend(Tag raw, int depth, long[] budget) {
        if (raw == null || depth > 24 || --budget[1] < 0 || (budget[0] -= 16) < 0) return false;
        if (raw instanceof CompoundTag c) {
            if (c.m_128440_() > budget[1]) return false;
            for (String key : c.m_128431_()) {
                if ((budget[0] -= 3L * key.length()) < 0 || !spend(c.m_128423_(key), depth + 1, budget)) return false;
            }
        } else if (raw instanceof ListTag list) {
            if (list.size() > budget[1]) return false;
            for (Tag child : list) if (!spend(child, depth + 1, budget)) return false;
        } else {
            long bytes = raw instanceof net.minecraft.nbt.ByteArrayTag a ? a.size()
                : raw instanceof net.minecraft.nbt.IntArrayTag a ? 4L * a.size()
                : raw instanceof net.minecraft.nbt.LongArrayTag a ? 8L * a.size()
                : raw instanceof net.minecraft.nbt.StringTag t ? 3L * t.m_7916_().length() : 16;
            if ((budget[0] -= bytes) < 0) return false;
        }
        return true;
    }

    static final int MAX_MUTABLE_ROWS = 4096;
    enum TakeResult { OK, INVALID, NO_SPACE, UNSAFE_INVENTORY }

    private static void retireEmpty(ServerPlayer player, Entity entity, ListTag expected) {
        if (!entity.m_213877_() && contents(entity)==expected && expected.isEmpty()) {
            try { RecoveryMarks.of(player.m_284548_()).forget(entity.m_20148_()); }
            finally { entity.m_146870_(); }
        }
    }

    /** One selected stack and exact requested quantity, never an automatic bag sweep. */
    static TakeResult takeSelected(ServerPlayer player, Entity entity, RecoveryMenu menu,
                                ListTag expected, int index, Tag exact, int quantity) {
        if (!accessible(player, entity) || player.f_36096_ != menu
                || !menu.m_142621_().m_41619_() || expected == null || contents(entity) != expected
                || expected.size() > MAX_MUTABLE_ROWS || index < 0 || index >= expected.size()
                || quantity < 1 || exact == null || !bounded(expected.get(index))
                || !exact.equals(expected.get(index))) return TakeResult.INVALID;
        UUID bagId = entity.m_20148_(), playerId = player.m_20148_();
        if (!busy.add(bagId)) return TakeResult.INVALID;
        if (!claimants.add(playerId)) { busy.remove(bagId); return TakeResult.INVALID; }
        try {
            ItemStack stack = decodeRow(exact);
            if (stack.m_41619_() || quantity > stack.m_41613_()) return TakeResult.INVALID;
            ItemStack selected = stack.m_255036_(quantity);
            CompoundTag remainder = quantity == stack.m_41613_() ? null
                : encode(stack.m_255036_(stack.m_41613_() - quantity));
            if (quantity < stack.m_41613_() && remainder == null) return TakeResult.INVALID;
            Inventory inventory = player.m_150109_();
            ItemStack[] before = new ItemStack[36], copies = new ItemStack[36];
            for (int i = 0; i < 36; i++) {
                before[i] = inventory.m_8020_(i);
                Tag nested = before[i].m_41783_();
                // Fail closed on an unsafe inventory snapshot rather than copy an unbounded tag.
                if (nested != null && !bounded(nested)) return TakeResult.UNSAFE_INVENTORY;
                copies[i] = before[i].m_41777_();
            }
            LinkedHashMap<Integer, ItemStack> plan = new LinkedHashMap<>();
            if (stage(player, inventory, plan, selected) != 0 || plan.isEmpty()) return TakeResult.NO_SPACE;
            LinkedHashMap<Integer, CompoundTag> verify = new LinkedHashMap<>();
            for (var change : plan.entrySet()) {
                CompoundTag encoded = encode(change.getValue());
                if (encoded == null) return TakeResult.INVALID;
                verify.put(change.getKey(), encoded);
            }
            if (!accessible(player, entity) || player.f_36096_ != menu || contents(entity) != expected
                    || index >= expected.size() || !bounded(expected.get(index))
                    || !exact.equals(expected.get(index))) return TakeResult.INVALID;
            for (int i = 0; i < 36; i++) if (inventory.m_8020_(i) != before[i]
                    || !same(copies[i],before[i])) return TakeResult.INVALID;
            ListTag next = new ListTag();
            Tag[] rawRows = new Tag[expected.size()];
            for (int i = 0; i < expected.size(); i++) {
                rawRows[i] = expected.get(i);
                if (i != index) next.add(rawRows[i]); // preserve every raw locked row
                else if (remainder != null) next.add(remainder);
            }
            try {
                for (var change : plan.entrySet()) inventory.m_6836_(change.getKey(), change.getValue());
                for (var check : verify.entrySet()) {
                    if (!check.getValue().equals(encode(inventory.m_8020_(check.getKey()))))
                        throw new IllegalStateException("inventory changed");
                }
                if (!accessible(player, entity) || player.f_36096_ != menu || contents(entity) != expected
                        || expected.size() != rawRows.length || !bounded(expected.get(index)) || !exact.equals(expected.get(index)))
                    throw new IllegalStateException("recovery changed");
                for (int i = 0; i < rawRows.length; i++) if (expected.get(i) != rawRows[i]) throw new IllegalStateException("recovery row changed");
                for (int i = 0; i < 36; i++) if (!plan.containsKey(i) &&
                        (inventory.m_8020_(i) != before[i] || !same(copies[i],before[i])))
                    throw new IllegalStateException("other inventory slot changed");
                entity.getPersistentData().m_128365_(ITEMS, next);
            } catch (RuntimeException failure) {
                for (Integer slot : plan.keySet()) if (inventory.m_8020_(slot) != before[slot])
                    inventory.m_6836_(slot, before[slot]);
                return TakeResult.INVALID;
            }
            if (next.isEmpty()) retireEmpty(player,entity,next);
            inventory.m_6596_();
            player.f_36095_.m_38946_();
            return TakeResult.OK;
        } finally {
            busy.remove(bagId);
            claimants.remove(playerId);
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
