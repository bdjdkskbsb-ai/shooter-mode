package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.device.RadioBroadcasts;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local, visible sources only. A candidate is a hint, never a reservation or a copy of the loot. */
@Mod.EventBusSubscriber(modid = "shootermode")
public final class SurvivorSupplies {
    private static final String CACHE = "shootermode_radio_cache";
    private static final String CLOSED = "shootermode_npc_reserved";
    private static final String OFFER = "shootermode_npc_salvage";
    private static final int SCAN_LIMIT = 32;
    private static final int GRACE = 200;

    private SurvivorSupplies() {}

    record Find(BlockPos pos, UUID item, Kind kind) {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void dropped(LivingDropsEvent event) {
        if (!(event.getEntity().m_9236_() instanceof ServerLevel level)
            || !(event.getEntity() instanceof Animal || event.getEntity() instanceof Monster || event.getEntity() instanceof SurvivorNpc)
            || event.getSource().m_7639_() instanceof Player || !SurvivalEvents.activeIn(level)) return;
        for (ItemEntity drop : event.getDrops()) {
            // Physical NPC death items are reserved for the imminent public bag,
            // not re-acquired by nearby NPCs before the end-of-tick transfer.
            if (!drop.getPersistentData().m_128403_(NpcDeathLoot.SOURCE)
                    && SurvivorSatchel.kind(drop.m_32055_()) != Kind.NONE) {
                drop.getPersistentData().m_128405_(OFFER, drop.m_32055_().m_41613_());
            }
        }
    }

    /** Once a player uses a cache, even a later refill is private. */
    @SubscribeEvent
    public static void opened(PlayerContainerEvent.Open event) {
        if (event.getEntity().m_9236_() instanceof ServerLevel level
            && event.getContainer() instanceof ChestMenu menu && menu.m_39261_() instanceof BarrelBlockEntity barrel
            && barrel.getPersistentData().m_128403_(CACHE) && SurvivalEvents.activeIn(level)) {
            reserve(barrel);
        }
    }

    private static void reserve(BarrelBlockEntity barrel) {
        barrel.getPersistentData().m_128379_(CLOSED, true);
        barrel.m_6596_();
    }

    static boolean loaded(ServerLevel level, BlockPos pos) {
        return pos != null && !level.m_151570_(pos) && level.m_6857_().m_61937_(pos)
            && level.m_7726_().m_7131_(pos.m_123341_() >> 4, pos.m_123343_() >> 4) != null && level.m_143340_(pos);
    }

    static boolean visible(ServerLevel level, SurvivorNpc npc, BlockPos pos) {
        if (!loaded(level, pos) || !level.m_46832_(npc.m_20183_(), pos)) return false;
        return level.m_45547_(new ClipContext(npc.m_146892_(), Vec3.m_82512_(pos),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, npc)).m_82425_().equals(pos);
    }

    static Find nearby(ServerLevel level, SurvivorNpc npc, SurvivorAgenda state) {
        if (!ForgeEventFactory.getMobGriefingEvent(level, npc)) return null;
        int range = state.experience >= 20 ? 12 : 9;
        List<ItemEntity> drops = new ArrayList<>();
        level.m_260826_(EntityTypeTest.m_156916_(ItemEntity.class), npc.m_20191_().m_82377_(range, 3, range),
            item -> item.getPersistentData().m_128451_(OFFER) > 0, drops, 12);
        Find best = null;
        double score = 0;
        for (ItemEntity drop : drops) {
            BlockPos pos = drop.m_20183_();
            if (state.avoids(pos) || !npc.m_21444_(pos) || !loaded(level, pos)
                || npc.m_20280_(drop) > range * range || !available(drop) || !npc.m_142582_(drop)) continue;
            double value = priority(npc, state, drop.m_32055_()) - npc.m_20280_(drop);
            if (value > score) {
                score = value;
                best = new Find(pos, drop.m_20148_(), SurvivorSatchel.kind(drop.m_32055_()));
            }
        }
        // Only inspect block entities in already loaded local chunks, with a hard work cap.
        BlockPos here = npc.m_20183_();
        for (int x = (here.m_123341_() - range) >> 4; x <= (here.m_123341_() + range) >> 4; x++) {
            for (int z = (here.m_123343_() - range) >> 4; z <= (here.m_123343_() + range) >> 4; z++) {
                LevelChunk chunk = level.m_7726_().m_7131_(x, z);
                if (chunk == null) continue;
                int checked = 0;
                for (BlockEntity be : chunk.m_62954_().values()) {
                    if (++checked > SCAN_LIMIT) break;
                    if (!(be instanceof BarrelBlockEntity barrel) || barrel.getPersistentData().m_128403_(SupplyDrop.MARK)) continue;
                    BlockPos pos = be.m_58899_();
                    double d = here.m_123331_(pos);
                    if (d > range * range || state.avoids(pos) || !npc.m_21444_(pos) || !candidate(level, barrel)
                        || !visible(level, npc, pos)) continue;
                    // Contents remain unknown until the NPC has walked up and searched.
                    double value = 220 - d;
                    if (value > score) {
                        score = value;
                        best = new Find(pos, null, Kind.NONE);
                    }
                }
            }
        }
        return best;
    }

    static int priority(SurvivorNpc npc, SurvivorAgenda state, ItemStack stack) {
        if (state.pack.room(stack) == 0) return 0;
        return switch (SurvivorSatchel.kind(stack)) {
            case FOOD -> state.hunger >= SurvivorAgenda.HUNGRY ? 850 : 330;
            case MEDICINE -> npc.m_21223_() < npc.m_21233_() ? 900 : 350;
            case ARMOR -> SurvivorSatchel.upgrade(npc, stack) ? 480 : 0;
            case TREASURE -> 380;
            case SUPPLY -> 230;
            default -> 0;
        };
    }

    static boolean candidate(ServerLevel level, BarrelBlockEntity barrel) {
        CompoundTag tag = barrel.getPersistentData();
        return !tag.m_128471_(CLOSED) && !barrel.m_58901_()
            && barrel.m_7770_() == null && !barrel.m_58900_().m_61143_(BarrelBlock.f_49043_)
            && (SupplyDrop.current(level, barrel)
                || tag.m_128403_(CACHE) && RadioBroadcasts.hasSourceAt(level, barrel.m_58899_()));
    }

    private static boolean available(ItemEntity drop) {
        if (!drop.m_6084_() || drop.m_32063_() || drop.m_32059_() < GRACE
            || drop.getPersistentData().m_128451_(OFFER) <= 0 || drop.m_19749_() != null) return false;
        CompoundTag data = new CompoundTag();
        drop.m_7380_(data);
        return !data.m_128441_("Owner") && !data.m_128441_("Thrower");
    }

    static boolean collect(ServerLevel level, SurvivorNpc npc, SurvivorAgenda state) {
        BlockPos pos = state.target;
        if (!loaded(level, pos) || !npc.m_21444_(pos) || !pos.m_203195_(npc.m_20182_(), 2.5)
            || !ForgeEventFactory.getMobGriefingEvent(level, npc) || level.m_45914_(pos.m_123341_() + 0.5,
                pos.m_123342_(), pos.m_123343_() + 0.5, 3.0)) return false;
        if (state.subject != null) {
            if (!(level.m_8791_(state.subject) instanceof ItemEntity drop) || !available(drop)
                || npc.m_20280_(drop) > 4 || !npc.m_142582_(drop) || priority(npc, state, drop.m_32055_()) == 0) return false;
            ItemStack left = drop.m_32055_().m_41777_();
            int offered = drop.getPersistentData().m_128451_(OFFER);
            int taken = state.pack.accept(left, Math.min(2, offered));
            if (taken == 0) return false;
            drop.getPersistentData().m_128405_(OFFER, offered - taken);
            npc.m_7938_(drop, taken);
            if (left.m_41619_()) drop.m_146870_();
            else drop.m_32045_(left);
            return true;
        }
        if (!(level.m_7702_(pos) instanceof BarrelBlockEntity barrel) || !candidate(level, barrel) || !visible(level, npc, pos)) return false;
        // Do not switch to a different container if a block was replaced during the search.
        if ((state.purpose == SurvivorAgenda.Purpose.DROP) != SupplyDrop.current(level, barrel)) return false;
        CompoundTag saved = barrel.m_187482_();
        if (saved.m_128441_("Lock") || saved.m_128441_("LootTable")) return false;
        int selected = -1;
        int score = 0;
        for (int slot = 0; slot < barrel.m_6643_(); slot++) {
            ItemStack stack = barrel.m_8020_(slot);
            // Preserve a player's last unit. Never drain a radio cache or touch personal storage.
            if (stack.m_41613_() < 2) continue;
            int value = priority(npc, state, stack);
            if (value > score) {
                selected = slot;
                score = value;
            }
        }
        if (selected < 0 || state.pack.accept(barrel.m_8020_(selected), 1) != 1) return false;
        reserve(barrel);
        return true;
    }
}
