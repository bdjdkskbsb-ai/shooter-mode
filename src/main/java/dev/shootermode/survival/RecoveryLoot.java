package dev.shootermode.survival;

import java.util.IdentityHashMap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.net.Net;
import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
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
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import java.util.function.BooleanSupplier;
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
    static final String ORIGIN = "ShooterRecoveryOriginV1";

    private static final Map<ServerLevel, Map<UUID, RecoveryLoot.Candidate>> pending = new WeakHashMap<>();
    private static final Set<UUID> busy = new HashSet<>();
    private static final Set<UUID> claimants = new HashSet<>();

    private RecoveryLoot() {
    }

    public static void register() {
        IEventBus iEventBus = MinecraftForge.EVENT_BUS;
        iEventBus.addListener(EventPriority.LOWEST, RecoveryLoot::rememberWorn);
        iEventBus.addListener(EventPriority.LOWEST, RecoveryLoot::capture);
        iEventBus.addListener(EventPriority.LOWEST, RecoveryLoot::tick);
        iEventBus.addListener(RecoveryLoot::interact);
        iEventBus.addListener(RecoveryLoot::specific);
        iEventBus.addListener(EventPriority.HIGHEST, RecoveryLoot::guardPickup);
        iEventBus.addListener(RecoverySealReturns::tick);
        iEventBus.addListener(RecoveryLoot::leave);
        iEventBus.addListener(EventPriority.LOWEST, RecoveryLoot::joined);
    }

    // Inventory.dropAll passes each physical stack through Player.drop to ItemEntity.
    // Keep references only until the drops event or end of tick. Never match a copy by value.
    private static final Map<ServerPlayer, IdentityHashMap<ItemStack, EquipmentSlot>> worn =
        new IdentityHashMap<>();

    private static void rememberWorn(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        worn.remove(player);
        if (event.isCanceled() || !Reentry.inScope(player) || Reentry.guarded(player)
                || player.m_284548_().m_46469_().m_46207_(GameRules.f_46133_)) return;
        var snapshot = new IdentityHashMap<ItemStack, EquipmentSlot>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) continue;
            ItemStack stack = player.m_6844_(slot);
            if (stack.m_41619_()) continue;
            snapshot.put(stack, snapshot.containsKey(stack) ? null : slot);
        }
        if (!snapshot.isEmpty()) worn.put(player, snapshot);
    }

    static void capture(LivingDropsEvent event) {
        if (event.isCanceled() || !(event.getEntity().m_9236_() instanceof ServerLevel level)) return;
        Entity source = event.getEntity();
        ItemEntity wornPack = null;
        var armor = source instanceof ServerPlayer player ? worn.remove(player) : null;
        boolean npc = source instanceof SurvivorNpc && SurvivalEvents.activeIn(level)
            && level.m_46469_().m_46207_(GameRules.f_46135_);
        if (!npc) {
            if (!(source instanceof ServerPlayer player) || !Reentry.inScope(player)
                    || Reentry.guarded(player) || level.m_46469_().m_46207_(GameRules.f_46133_)) return;
            // Worn pack belongs to the existing normal player death pipeline.
            wornPack = FieldPacks.collectWornDrop(player, event.getDrops());
        }
        LinkedHashMap<UUID, ItemEntity> drops = new LinkedHashMap<>();
        for (ItemEntity item : event.getDrops()) {
            if (item != null && item.getClass() == ItemEntity.class
                    && !SealedRecoveryBackpack.is(item.m_32055_())
                    && (!npc || NpcDeathLoot.matches(item, source.m_20148_()))) {
                drops.putIfAbsent(item.m_20148_(), item);
            }
        }
        if (!drops.isEmpty()) {
            if (armor != null) {
                var seen = new IdentityHashMap<ItemStack, Boolean>();
                for (ItemEntity item : drops.values()) {
                    ItemStack stack = item.m_32055_();
                    if (seen.put(stack, true) != null) armor.remove(stack);
                }
            }
            Candidate candidate = new Candidate(event, source.m_20148_(), source.m_20185_(), source.m_20186_(),
                source.m_20189_(), source.m_20183_(), List.copyOf(drops.values()), npc, armor, wornPack,
                RestingRecoveryBody.fromYaw(source.m_146908_()));
            pending.computeIfAbsent(level, key -> new LinkedHashMap<>()).putIfAbsent(candidate.owner, candidate);
        }
    }

    private static void tick(ServerTickEvent serverTickEvent) {
        if (serverTickEvent.phase == Phase.END) {
            worn.clear();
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

    static CompoundTag encode(ItemStack itemStack) {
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
            if (entityType != null && entityType.m_20615_(serverLevel) instanceof Interaction first) {
                Interaction interaction=first;
                ListTag listTag = new ListTag();
                initializeDeathTarget(interaction,candidate,listTag);
                Set<UUID> sourceDrops = new HashSet<>();
                for (ItemEntity item:candidate.drops) sourceDrops.add(item.m_20148_());
                if (RestingRecoveryBody.clearSupport(serverLevel,candidate.x,candidate.y,candidate.z,
                        candidate.axis,candidate.owner,sourceDrops)
                        && !RestingRecoveryBody.prepareFrom(interaction,candidate.axis,candidate.event.getEntity())) {
                    // The larger target is not verified: keep a fresh ordinary
                    // recovery bag, never spawn a mismatched body or two targets.
                    if (!(entityType.m_20615_(serverLevel) instanceof Interaction fallback)) return;
                    interaction=fallback;
                    initializeDeathTarget(interaction,candidate,listTag);
                }
                if (serverLevel.m_7967_(interaction) && serverLevel.m_8791_(interaction.m_20148_()) == interaction && !interaction.m_213877_()) {
                    for (ItemEntity itemEntity : candidate.drops) {
                        if (present(serverLevel, itemEntity) && !interaction.m_213877_()
                                && (!candidate.npc || NpcDeathLoot.matches(itemEntity,candidate.owner))) {
                            ItemStack physical = itemEntity.m_32055_();
                            CompoundTag compoundTag = encode(physical);
                            if (compoundTag != null && present(serverLevel, itemEntity)) {
                                itemEntity.m_146870_();
                                if (itemEntity.m_213877_()) {
                                    listTag.add(compoundTag);
                                    if (itemEntity == candidate.wornPack) RestingPack.attach(interaction, listTag);
                                    if (candidate.npc) RestingArmor.attach(interaction, listTag,
                                        NpcDeathLoot.takeSlot(itemEntity));
                                    else if (candidate.armor != null)
                                        RestingArmor.attach(interaction, listTag, candidate.armor.remove(physical));
                                }
                            }
                        }
                    }

                    if (listTag.isEmpty()) {
                        interaction.m_146870_();
                    } else {
                        if (!candidate.npc) RecoveryMarks.of(serverLevel).note(interaction.m_20148_(), candidate.owner, candidate.pos);
                        RecoveryBodyPulse.fresh(serverLevel,interaction);
                    }
                }
            }
        }
    }

    private static void initializeDeathTarget(Interaction interaction, RecoveryLoot.Candidate candidate,ListTag rows) {
        interaction.m_6034_(candidate.x,candidate.y,candidate.z);
        interaction.m_6593_(Component.m_237113_(NAME));
        CompoundTag data=interaction.getPersistentData();
        data.m_128362_(OWNER,candidate.owner);
        if(candidate.npc) data.m_128379_(NPC,true);
        data.m_128365_(ITEMS,rows);
    }

    static boolean bag(Entity entity) {
        return entity instanceof Interaction
            && entity.getPersistentData().m_128403_("ShooterLostOwnerV1")
            && entity.getPersistentData().m_128423_("ShooterLostItemsV1") instanceof ListTag;
    }

    private static void joined(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (!entityJoinLevelEvent.isCanceled()
                && entityJoinLevelEvent.getLevel() instanceof ServerLevel itemLevel
                && entityJoinLevelEvent.getEntity().getClass() == ItemEntity.class) {
            ItemEntity item=(ItemEntity)entityJoinLevelEvent.getEntity();
            if (SealedRecoveryBackpack.is(item.m_32055_())) SealedRecoveryBackpack.protect(item);
        }
        if (!entityJoinLevelEvent.isCanceled() && entityJoinLevelEvent.getLevel() instanceof ServerLevel serverLevel && bag(entityJoinLevelEvent.getEntity())) {
            Entity entity = entityJoinLevelEvent.getEntity();
            if (entity instanceof Interaction interaction) RestingRecoveryBody.restore(interaction);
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

    private static void guardPickup(EntityItemPickupEvent event) {
        if (SealedRecoveryBackpack.protectedDrop(event.getItem()) || loosePack(event.getItem())) event.setCanceled(true);
    }

    private static boolean loosePack(ItemEntity item){
        return item.m_9236_() instanceof ServerLevel level && SurvivalEvents.activeIn(level)
            && FieldPacks.portable(item.m_32055_());
    }

    private static boolean reachablePack(ServerPlayer player,ItemEntity item,ItemStack stack){
        return Reentry.inScope(player) && !Reentry.guarded(player) && player.m_6084_()
            && present(player.m_284548_(),item) && item.m_32055_()==stack && FieldPacks.portable(stack)
            && player.m_20280_(item)<=20.25 && player.m_142582_(item);
    }

    private static void openLoose(ServerPlayer player,ItemEntity item){
        ItemStack stack=item.m_32055_();
        if(!mayCarry(player) || !reachablePack(player,item,stack))return;
        if(player.m_6144_()){
            UUID id=item.m_20148_();
            if(!busy.add(id))return;
            try {
                CompoundTag exact=encode(stack);
                WholeResult result=exact==null?WholeResult.INVALID:storeWhole(player,item,stack.m_41777_(),
                    ()->reachablePack(player,item,stack) && exact.equals(encode(stack)));
                player.m_5661_(Component.m_237115_("gui.shootermode.recovery.whole."+result.name().toLowerCase(java.util.Locale.ROOT)),true);
            } finally {busy.remove(id);}
        } else if(!dev.shootermode.survival.pack.GridPackMenu.openGround(player,stack,
                ()->reachablePack(player,item,stack))){
            player.m_5661_(Component.m_237113_("Сетка недоступна. Shift + ПКМ — забрать целиком"),true);
        }
    }

    private static void click(PlayerInteractEvent playerInteractEvent, Entity entity) {
        if(!playerInteractEvent.isCanceled() && playerInteractEvent.getEntity() instanceof ServerPlayer player
                && entity instanceof ItemEntity item && loosePack(item)){
            playerInteractEvent.setCancellationResult(InteractionResult.SUCCESS);
            playerInteractEvent.setCanceled(true);
            if(playerInteractEvent.getHand()==InteractionHand.MAIN_HAND)openLoose(player,item);
            return;
        }
        if (!playerInteractEvent.isCanceled()
            && playerInteractEvent.getEntity() instanceof ServerPlayer serverPlayer
            && (bag(entity) && Reentry.inScope(serverPlayer)
                || entity.getClass()==ItemEntity.class && SealedRecoveryBackpack.is(((ItemEntity)entity).m_32055_())
                    && SealedRecoveryBackpack.nativeSurvival(serverPlayer))) {
            playerInteractEvent.setCancellationResult(InteractionResult.SUCCESS);
            playerInteractEvent.setCanceled(true);
            if (playerInteractEvent.getHand()!=InteractionHand.MAIN_HAND) return;
            if (entity instanceof ItemEntity item) {
                if (!accessibleDrop(serverPlayer,item)) return;
                if (serverPlayer.m_6144_()) {
                    WholeResult result=takeDroppedWhole(serverPlayer,item);
                    serverPlayer.m_5661_(Component.m_237115_("gui.shootermode.recovery.whole."+result.name().toLowerCase(java.util.Locale.ROOT)),true);
                } else {
                    if(!Reentry.inScope(serverPlayer)) {
                        serverPlayer.m_5661_(Component.m_237115_("gui.shootermode.recovery.drop_outside"),true);
                        return;
                    }
                    Interaction converted=convertDrop(item,serverPlayer);
                    if (converted==null || !RecoveryMenu.open(serverPlayer,converted))
                        serverPlayer.m_5661_(Component.m_237115_("gui.shootermode.recovery.drop_blocked"),true);
                }
                return;
            }
            if (canOpen(serverPlayer, entity)) {
                if (serverPlayer.m_6144_()) {
                    if (RestingRecoveryBody.isBody(entity)) {
                        serverPlayer.m_5661_(Component.m_237115_("gui.shootermode.recovery.body.open_hint"),true);
                        return;
                    }
                    WholeResult result=takeWhole(serverPlayer,entity);
                    serverPlayer.m_5661_(Component.m_237115_("gui.shootermode.recovery.whole."+result.name().toLowerCase(java.util.Locale.ROOT)),true);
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
                                ListTag expected, int index, Tag exact, int quantity, int dst, boolean turn) {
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
            if(dst>=0){
                if(RestingRecoveryBody.isBody(entity) || dst>=36)return TakeResult.INVALID;
                Slot slot=player.f_36095_.m_38853_(dst<9?36+dst:dst);
                ItemStack placed=FieldGrid.copyTurn(selected,BoardMenu.grid(dst) && turn);
                if(slot.f_40218_!=inventory || slot.m_150661_()!=dst || !slot.m_6659_()
                        || !slot.m_5857_(placed) || quantity>slot.m_5866_(placed)
                        || !inventory.m_8020_(dst).m_41619_() || !FieldLoadout.accepts(dst,placed)
                        || BoardMenu.grid(dst) && !FieldGrid.stageExact(inventory,plan,placed,dst))return TakeResult.NO_SPACE;
                plan.put(dst,placed);
            }else if (stage(player, inventory, plan, selected) != 0 || plan.isEmpty()) return TakeResult.NO_SPACE;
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
            else RestingArmor.afterTake(entity, expected, index, remainder != null);
            inventory.m_6596_();
            // RecoveryMenu mirrors items separately. Broadcasting inactive menu 0 here consumes
            // its diff while the client ignores non-hotbar slots. Let it sync once active.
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

    enum WholeResult { OK, NO_SPACE, INVALID }
    enum DeployResult { OK, NO_GROUND, INVALID }

    /** One legal cargo slot receives an intact sealed item; never distribute rows. */
    static WholeResult takeWhole(ServerPlayer player, Entity entity) {
        if (!canOpen(player,entity) || RestingRecoveryBody.isBody(entity)) return WholeResult.INVALID;
        UUID id=entity.m_20148_(), who=player.m_20148_();
        if (!busy.add(id)) return WholeResult.INVALID;
        if (!claimants.add(who)) { busy.remove(id); return WholeResult.INVALID; }
        try {
            ListTag rows=contents(entity);
            CompoundTag data=entity.getPersistentData();
            if (rows==null || rows.isEmpty() || !data.m_128403_(OWNER)
                    || data.m_128423_(ORIGIN)!=null && !data.m_128403_(ORIGIN)
                    || data.m_128423_(NPC)!=null && !data.m_128425_(NPC,1)) return WholeResult.INVALID;
            UUID owner=data.m_128342_(OWNER), origin=data.m_128403_(ORIGIN)?data.m_128342_(ORIGIN):id;
            boolean npc=data.m_128471_(NPC);
            ItemStack sealed=SealedRecoveryBackpack.create(owner,npc,origin,rows,data.m_128403_(ORIGIN));
            SealedRecoveryBackpack.Payload exact=SealedRecoveryBackpack.read(sealed);
            if (exact==null) return WholeResult.INVALID;
            return storeWhole(player,entity,sealed,()->canOpen(player,entity)
                && contents(entity)==rows && bounded(rows) && rows.equals(exact.rows())
                && data.m_128403_(OWNER) && owner.equals(data.m_128342_(OWNER))
                && npc==data.m_128471_(NPC)
                && (data.m_128403_(ORIGIN)?data.m_128342_(ORIGIN):id).equals(origin));
        } finally { busy.remove(id);claimants.remove(who); }
    }

    private static boolean accessibleDrop(ServerPlayer player,ItemEntity item) {
        return mayCarry(player) && present(player.m_284548_(),item)
            && SealedRecoveryBackpack.protectedDrop(item)
            && player.m_20280_(item)<=20.25 && player.m_142582_(item);
    }

    private static WholeResult takeDroppedWhole(ServerPlayer player,ItemEntity item) {
        if (!accessibleDrop(player,item)) return WholeResult.INVALID;
        UUID id=item.m_20148_(),who=player.m_20148_();
        if(!busy.add(id)) return WholeResult.INVALID;
        if(!claimants.add(who)) {busy.remove(id);return WholeResult.INVALID;}
        try {
            ItemStack before=item.m_32055_();
            var payload=SealedRecoveryBackpack.read(before);
            CompoundTag exact=payload==null?null:encode(before);
            if(exact==null) return WholeResult.INVALID;
            ItemStack sealed=SealedRecoveryBackpack.create(payload.owner(),payload.npc(),payload.origin(),payload.rows(),true);
            return storeWhole(player,item,sealed,()->accessibleDrop(player,item)
                && item.m_32055_()==before && exact.equals(encode(before)));
        } finally {busy.remove(id);claimants.remove(who);}
    }

    private static WholeResult storeWhole(ServerPlayer player,Entity source,ItemStack sealed,BooleanSupplier unchanged) {
        CompoundTag itemTag=encode(sealed);
        if (itemTag==null || !unchanged.getAsBoolean()) return WholeResult.INVALID;
        Inventory inventory=player.m_150109_();
        BoardMenu board=BoardMenu.inspect(player,player.f_36095_);
        if (board==null || !board.personal()) return WholeResult.INVALID;
        int dst=-1;
        for (int i=9;i<36;i++) {
            Slot slot=player.f_36095_.m_38853_(board.slot(i));
            if (slot.f_40218_==inventory && slot.m_150661_()==i
                    && slot.m_6659_() && slot.m_5857_(sealed) && slot.m_5866_(sealed)>=1
                    && inventory.m_8020_(i).m_41619_() && FieldGrid.stageExact(inventory,Map.of(),sealed,i)) {
                dst=i;break;
            }
        }
        if (dst<0) return WholeResult.NO_SPACE;
        ItemStack previous=inventory.m_8020_(dst);
        if (!unchanged.getAsBoolean() || !previous.m_41619_()
                || !FieldGrid.stageExact(inventory,Map.of(),sealed,dst)) return WholeResult.INVALID;
        boolean inserted=false,retired=false;
        try {
            inserted=true;
            inventory.m_6836_(dst,sealed);
            if (!itemTag.equals(encode(inventory.m_8020_(dst))) || FieldGrid.isOverflow(inventory,dst)
                    || !unchanged.getAsBoolean()) return WholeResult.INVALID;
            try { source.m_146870_(); }
            finally { retired=source.m_213877_(); }
            return retired?WholeResult.OK:WholeResult.INVALID;
        } catch (RuntimeException failure) {
            return retired?WholeResult.OK:WholeResult.INVALID;
        } finally {
            if(inserted&&!retired&&inventory.m_8020_(dst)==sealed)inventory.m_6836_(dst,previous);
            if(retired && source instanceof Interaction)RecoveryMarks.of(player.m_284548_()).forget(source.m_20148_());
            inventory.m_6596_();player.f_36095_.m_38946_();
        }
    }

    /** The personal UI sends only a current inventory anchor and opaque carry ticket. */
    public static void receiveDeploy(ServerPlayer player, JsonObject json) {
        if (json==null || json.size()!=2) return;
        JsonElement rawValue=json.get("raw"), carryValue=json.get("carry");
        if (rawValue==null || !rawValue.isJsonPrimitive() || !rawValue.getAsJsonPrimitive().isNumber()
                || !rawValue.getAsString().matches("[0-9]{1,2}") || carryValue==null
                || !carryValue.isJsonPrimitive() || !carryValue.getAsJsonPrimitive().isString()) return;
        int raw=Integer.parseInt(rawValue.getAsString());
        String carry=carryValue.getAsString();
        if (raw>40 || carry.length()!=36) return;
        UUID ticket=UUID.fromString(carry);
        if (!ticket.toString().equals(carry)) return;
        DeployResult result=deploy(player,raw,ticket);
        String code=result.name().toLowerCase(java.util.Locale.ROOT);
        player.m_5661_(Component.m_237115_("gui.shootermode.recovery.deploy."+code),true);
        Net.toPlayer(player,"recoveryDeployResult",code);
    }

    /** Existing revision-checked BoardTransfer only; exact expected stack is
     * verified before direct ground deployment, with no transient loose item. */
    public static boolean deployBoardSeal(ServerPlayer player,int raw,ItemStack expected) {
        if (raw<9 || raw>=36 || !SealedRecoveryBackpack.validTransport(expected)) return false;
        ItemStack current=player.m_150109_().m_8020_(raw);
        if (!same(current,expected) || !java.util.Objects.equals(encode(current),encode(expected))) return false;
        DeployResult result=deploy(player,raw,SealedRecoveryBackpack.carryId(expected));
        player.m_5661_(Component.m_237115_("gui.shootermode.recovery.deploy."+result.name().toLowerCase(java.util.Locale.ROOT)),true);
        return result==DeployResult.OK;
    }

    private static boolean mayDeploy(ServerPlayer player) { return Reentry.inScope(player) && mayCarry(player); }

    private static boolean mayCarry(ServerPlayer player) {
        return SealedRecoveryBackpack.nativeSurvival(player) && !Reentry.guarded(player)
            && !dev.shootermode.game.GameManager.active() && player.m_6084_()
            && !player.m_213877_() && player.f_36096_==player.f_36095_
            && player.f_36095_.getClass()==InventoryMenu.class && player.f_36095_.m_142621_().m_41619_();
    }

    static DeployResult deploy(ServerPlayer player,int raw,UUID carry) {
        if (!mayDeploy(player) || raw<0 || raw>40 || carry==null) return DeployResult.INVALID;
        UUID who=player.m_20148_();
        if (!claimants.add(who)) return DeployResult.INVALID;
        try {
            Inventory inventory=player.m_150109_();
            BoardMenu board=BoardMenu.inspect(player,player.f_36095_);
            if(board==null || !board.personal()) return DeployResult.INVALID;
            Slot slot=player.f_36095_.m_38853_(board.slot(raw));
            if (slot.f_40218_!=inventory || slot.m_150661_()!=raw || !slot.m_6659_() || !slot.m_8010_(player))
                return DeployResult.INVALID;
            ItemStack exactStack=inventory.m_8020_(raw);
            SealedRecoveryBackpack.Payload payload=SealedRecoveryBackpack.read(exactStack);
            CompoundTag exact=payload==null?null:encode(exactStack);
            if (payload==null || exact==null || !carry.equals(payload.carry())) return DeployResult.INVALID;
            BlockPos ground=groundNear(player);
            if (ground==null) return DeployResult.NO_GROUND;
            ServerLevel level=player.m_284548_();
            Interaction spawned=spawnSeal(level,ground,payload,player);
            if (spawned==null) return DeployResult.NO_GROUND;
            boolean consumed=false;
            try {
                if (!mayDeploy(player) || inventory.m_8020_(raw)!=exactStack || !exact.equals(encode(exactStack))
                        || !exactBag(level,spawned,payload)) return DeployResult.INVALID;
                inventory.m_6836_(raw,ItemStack.f_41583_);
                consumed=inventory.m_8020_(raw).m_41619_();
                return consumed?DeployResult.OK:DeployResult.INVALID;
            } catch (RuntimeException failure) {
                consumed=inventory.m_8020_(raw).m_41619_();
                return consumed?DeployResult.OK:DeployResult.INVALID;
            } finally {
                if (!consumed) discardSpawn(level,spawned);
                inventory.m_6596_();
                player.f_36095_.m_38946_();
            }
        } finally { claimants.remove(who); }
    }

    private static BlockPos groundNear(ServerPlayer player) {
        if (!player.m_20096_()) return null;
        Vec3 facing=player.m_20154_();
        double length=Math.hypot(facing.f_82479_,facing.f_82481_);
        double dx=length>.01?facing.f_82479_/length:1, dz=length>.01?facing.f_82481_/length:0;
        double x=player.m_20185_(), y=player.m_20186_(), z=player.m_20189_();
        // Nearby ground only. Try forward, right, left, behind, never through a wall.
        for (double[] direction:new double[][]{{dx,dz},{-dz,dx},{dz,-dx},{-dx,-dz}}) {
            BlockPos pos=BlockPos.m_274561_(x+1.5*direction[0],y+.01,z+1.5*direction[1]);
            if (safeGround(player.m_284548_(),pos,player)
                    && player.m_284548_().m_45547_(new ClipContext(new Vec3(x,y+.45,z),
                        new Vec3(pos.m_123341_()+.5,pos.m_123342_()+.45,pos.m_123343_()+.5),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).m_6662_()==HitResult.Type.MISS)
                return pos;
        }
        return null;
    }

    private static boolean safeGround(ServerLevel level,BlockPos pos,Entity excluded) {
        if (pos.m_123342_()<=level.m_141937_() || pos.m_123342_()+1>=level.m_151558_()
                || !level.m_46805_(pos) || !level.m_46805_(pos.m_7495_())) return false;
        AABB space=new AABB(pos.m_123341_()+.001,pos.m_123342_()+.002,pos.m_123343_()+.001,
            pos.m_123341_()+.999,pos.m_123342_()+1.01,pos.m_123343_()+.999);
        return level.m_6857_().m_61935_(space)
            && level.m_8055_(pos.m_7495_()).m_60783_(level,pos.m_7495_(),Direction.UP)
            && level.m_6425_(pos).m_76178_() && level.m_45756_(excluded,space)
            && level.m_6249_(excluded,space,other->!other.m_213877_()).isEmpty();
    }

    private static Interaction spawnSeal(ServerLevel level, BlockPos ground, SealedRecoveryBackpack.Payload payload, Entity excluded) {
        if (!safeGround(level,ground,excluded)) return null;
        return spawnSealAt(level,ground.m_123341_()+.5,ground.m_123342_()+.01,ground.m_123343_()+.5,payload,excluded,true);
    }

    private static Interaction spawnSealAt(ServerLevel level,double x,double y,double z,
                                          SealedRecoveryBackpack.Payload payload,Entity excluded,boolean clear) {
        if (!Double.isFinite(x+y+z) || y<level.m_141937_() || y>=level.m_151558_()) return null;
        BlockPos pos=BlockPos.m_274561_(x,y,z);
        if(!level.m_46805_(pos) || !level.m_6857_().m_61937_(pos)) return null;
        EntityType<?> type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("minecraft:interaction"));
        if (type==null || !(type.m_20615_(level) instanceof Interaction interaction)) return null;
        interaction.m_6034_(x,y,z);
        if(clear && (!level.m_45756_(excluded,interaction.m_20191_())
                || !level.m_6249_(excluded,interaction.m_20191_(),e->!e.m_213877_()).isEmpty())) return null;
        interaction.m_6593_(Component.m_237113_(NAME));
        CompoundTag data=interaction.getPersistentData();
        data.m_128362_(OWNER,payload.owner());
        data.m_128362_(ORIGIN,payload.origin());
        if (payload.npc()) data.m_128379_(NPC,true);
        data.m_128365_(ITEMS,payload.rows().m_6426_());
        boolean ready=false;
        try {
            ready=level.m_7967_(interaction) && exactBag(level,interaction,payload);
            return ready?interaction:null;
        } catch (RuntimeException failure) { return null; }
        finally { if (!ready) discardSpawn(level,interaction); }
    }

    private static boolean exactBag(ServerLevel level,Interaction entity,SealedRecoveryBackpack.Payload payload) {
        if (entity.m_213877_() || level.m_8791_(entity.m_20148_())!=entity || !bag(entity)) return false;
        CompoundTag data=entity.getPersistentData();
        ListTag rows=contents(entity);
        return data.m_128403_(OWNER) && payload.owner().equals(data.m_128342_(OWNER))
            && data.m_128403_(ORIGIN) && payload.origin().equals(data.m_128342_(ORIGIN))
            && payload.npc()==data.m_128471_(NPC) && bounded(rows) && payload.rows().equals(rows);
    }

    private static void discardSpawn(ServerLevel level,Interaction entity) {
        try { if (!entity.m_213877_()) entity.m_146870_(); }
        finally { RecoveryMarks.of(level).forget(entity.m_20148_()); }
    }

    /** Each protected item converts independently; no finite queue, retry
     * deadline, or falling through to regular pickup/expiry. A visible loose seal
     * blocked by ground can be retrieved with the same explicit Shift+RMB. */
    static boolean convertSettled(ItemEntity item) {
        if(!item.m_20096_() || item.f_19797_%10!=0) return false;
        return convertDrop(item,null)!=null;
    }

    private static Interaction convertDrop(ItemEntity item,ServerPlayer requester) {
        if(!(item.m_9236_() instanceof ServerLevel level) || !present(level,item)
                || !SurvivalEvents.activeIn(level) || !SealedRecoveryBackpack.protectedDrop(item)
                || requester!=null&&!accessibleDrop(requester,item)) return null;
        UUID id=item.m_20148_();
        if(!busy.add(id)) return null;
        try {
            ItemStack before=item.m_32055_();
            var payload=SealedRecoveryBackpack.read(before);
            CompoundTag exact=payload==null?null:encode(before);
            if(exact==null) return null;
            // Natural settled position supports slabs as well as full blocks. If
            // nearby entities or a narrow gap prevent conversion, retain the
            // protected targetable item rather than displacing it through terrain.
            Interaction spawned=spawnSealAt(level,item.m_20185_(),item.m_20186_()+.01,
                item.m_20189_(),payload,item,true);
            if(spawned==null) return null;
            boolean retired=false;
            try {
                if(present(level,item) && item.m_32055_()==before && exact.equals(encode(before))
                    && exactBag(level,spawned,payload) && (requester==null || canOpen(requester,spawned)))
                    try { item.m_146870_(); } finally { retired=item.m_213877_(); }
                return retired?spawned:null;
            } catch(RuntimeException failure) { return retired?spawned:null; }
            finally { if(!retired) discardSpawn(level,spawned); }
        } finally {busy.remove(id);}
    }

    private record Candidate(LivingDropsEvent event, UUID owner, double x, double y, double z, BlockPos pos, List<ItemEntity> drops, boolean npc,
                             IdentityHashMap<ItemStack, EquipmentSlot> armor, ItemEntity wornPack, RestingRecoveryBody.Axis axis) {
    }
}
