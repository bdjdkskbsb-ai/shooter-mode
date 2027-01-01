package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.SurvivalEventStatus;
import dev.shootermode.survival.SurvivalLaunch;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One Overworld event. The visual has no physical entity or inventory. Only touchdown creates a container. */
@Mod.EventBusSubscriber(modid = "shootermode")
public final class SupplyDrop extends SavedData {
    static final int RELEASE = 140;
    static final int TOUCHDOWN = 440;
    static final int END = TOUCHDOWN + 1800;
    static final int HEIGHT = 32;
    static final String MARK = "shootermode_supply_drop";
    private static final Set<Block> GROUND = Set.of(Blocks.f_50440_, Blocks.f_50493_, Blocks.f_50546_, Blocks.f_50599_,
        Blocks.f_49992_, Blocks.f_49993_, Blocks.f_49994_, Blocks.f_50127_, Blocks.f_50195_, Blocks.f_152544_, Blocks.f_152549_);
    private static final int[][] SITES = {
        {0, 26}, {-16, 18}, {22, -13}, {-25, -6}, {15, 17}, {-7, -28},
        {24, 5}, {-22, 12}, {7, -24}, {-14, -17}, {17, -20}, {8, 29}
    };

    // Negative means the initial interval has not been drawn yet. The clock counts active player seconds.
    private int remaining = -1;
    private BlockPos site;
    private UUID id;
    private long start;
    private boolean landed;
    private boolean manual; // Preserve the suspended natural countdown across saves.

    static SupplyDrop get(ServerLevel level) {
        return level.m_8895_().m_164861_(SupplyDrop::read, SupplyDrop::new, "shootermode_supply_drop_v1");
    }

    static SupplyDrop read(CompoundTag tag) {
        SupplyDrop drop = new SupplyDrop();
        if (tag.m_128425_("remaining", 3)) drop.remaining = Math.max(-1, Math.min(1500, tag.m_128451_("remaining")));
        if (tag.m_128403_("id") && tag.m_128425_("site", 4) && tag.m_128425_("start", 4)) {
            drop.manual = tag.m_128471_("manual");
            drop.id = tag.m_128342_("id");
            drop.site = BlockPos.m_122022_(tag.m_128454_("site"));
            drop.start = tag.m_128454_("start");
            drop.landed = tag.m_128471_("landed");
        }
        return drop;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag tag) {
        tag.m_128405_("remaining", remaining);
        if (site != null) {
            if (manual) tag.m_128379_("manual", true);
            tag.m_128362_("id", id);
            tag.m_128356_("site", site.m_121878_());
            tag.m_128356_("start", start);
            tag.m_128379_("landed", landed);
        }
        return tag;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_46467_() % 20 != 0) return;
        SupplyDrop drop = get(level);
        if (!SurvivalEvents.activeIn(level)) {
            if (drop.site != null) drop.finish(level);
            SurvivalEventStatus.dropInactive(level);
            return;
        }
        if (drop.site == null) drop.schedule(level);
        else {
            drop.advance(level);
            SurvivalEventStatus.dropSample(level, drop.remaining,
                drop.site == null ? SurvivalEventStatus.DropPhase.UNKNOWN :
                    drop.landed ? SurvivalEventStatus.DropPhase.LANDED : SurvivalEventStatus.DropPhase.PRESENT);
        }
    }

    private static boolean playing(ServerPlayer player) {
        return player.m_6084_() && !player.m_7500_() && !player.m_5833_() && !SurvivalLaunch.pending(player);
    }

    private void schedule(ServerLevel level) {
        if (level.m_6907_().stream().noneMatch(SupplyDrop::playing)) {
            SurvivalEventStatus.dropSample(level, remaining, SurvivalEventStatus.DropPhase.PAUSED);
            return;
        }
        RandomSource random = level.m_213780_();
        if (remaining < 0) remaining = 900 + random.m_188503_(601);
        m_77762_();
        if (--remaining > 0) {
            SurvivalEventStatus.dropSample(level, remaining, SurvivalEventStatus.DropPhase.WAITING);
            return;
        }
        if (launch(level, level.m_6907_().stream().filter(SupplyDrop::playing).toList(), random, false)) return;
        remaining = 60; // A bounded retry even on a map without an eligible location.
        SurvivalEventStatus.dropSample(level, remaining, SurvivalEventStatus.DropPhase.RETRY);
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.m_82127_("shootersupplydrop")
            .requires(source -> source.m_6761_(2))
            .executes(context -> request(context.getSource())));
    }

    private static int reject(CommandSourceStack source, String reason) {
        source.m_81352_(Component.m_237113_(reason));
        return 0;
    }

    private static int request(CommandSourceStack source) {
        if (!source.m_6761_(2)) return 0;
        ServerLevel level = source.m_81372_();
        if (level != source.m_81377_().m_129783_() || !SurvivalEvents.activeIn(level))
            return reject(source, "Поставка доступна только в обычном мире при активном режиме выживания.");
        SupplyDrop drop = get(level);
        if (drop.site != null) return reject(source, "Поставка уже активна. Дождитесь завершения события.");
        List<ServerPlayer> players = level.m_6907_().stream().filter(SupplyDrop::playing).toList();
        if (players.isEmpty()) return reject(source, "Нет подходящих участников вылазки.");
        if (!drop.launch(level, players, RandomSource.m_216327_(), true))
            return reject(source, "Нет подходящей загруженной площадки. Попробуйте в другом месте.");
        source.m_288197_(() -> Component.m_237113_("Поставка запущена. Посадка зависит от условий на площадке."), false);
        return 1;
    }

    private boolean launch(ServerLevel level, List<ServerPlayer> players, RandomSource random, boolean requested) {
        BlockPos from = players.get(random.m_188503_(players.size())).m_20183_();
        int offset = random.m_188503_(SITES.length);
        for (int i = 0; i < SITES.length; i++) {
            int[] step = SITES[(i + offset) % SITES.length];
            BlockPos column = from.m_7918_(step[0], 0, step[1]);
            if (!SurvivorSupplies.loaded(level, column)) continue;
            BlockPos point = level.m_5452_(Heightmap.Types.WORLD_SURFACE, column);
            if (Math.abs(point.m_123342_() - from.m_123342_()) > 5 || !safe(level, point) || !walkable(level, from, point)) continue;
            site = point;
            id = UUID.randomUUID();
            start = level.m_46467_();
            landed = false;
            manual = requested;
            m_77762_();
            SupplyDropSync.send(level, site, start);
            sound(level, 0.7F);
            SurvivalEventStatus.dropSample(level, remaining, SurvivalEventStatus.DropPhase.PRESENT);
            return true;
        }
        return false;
    }

    /** Sample the approach at block intervals. No path search, tickets or reads outside ticking chunks. */
    private static boolean walkable(ServerLevel level, BlockPos from, BlockPos to) {
        int dx = to.m_123341_() - from.m_123341_(), dz = to.m_123343_() - from.m_123343_();
        int n = Math.max(Math.abs(dx), Math.abs(dz));
        int y = from.m_123342_();
        for (int i = 1; i <= n; i++) {
            BlockPos probe = from.m_7918_(Math.round((float) dx * i / n), 0, Math.round((float) dz * i / n));
            if (!SurvivorSupplies.loaded(level, probe)) return false;
            BlockPos surface = level.m_5452_(Heightmap.Types.MOTION_BLOCKING, probe);
            if (Math.abs(y - surface.m_123342_()) > 1 || !SurvivorCamp.canStand(level, surface)) return false;
            y = surface.m_123342_();
        }
        return true;
    }

    static boolean safe(ServerLevel level, BlockPos point) {
        if (!SurvivalEvents.activeIn(level) || !SurvivorSupplies.loaded(level, point) || level.m_151570_(point.m_6630_(HEIGHT + 6))) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = point.m_7918_(dx, 0, dz);
                if (!SurvivorSupplies.loaded(level, p) || !SurvivorCamp.canStand(level, p)
                    || !GROUND.contains(level.m_8055_(p.m_7495_()).m_60734_())
                    || level.m_6924_(Heightmap.Types.WORLD_SURFACE, p.m_123341_(), p.m_123343_()) != p.m_123342_()) return false;
            }
        }
        return level.m_7702_(point) == null && level.m_45933_(null, new AABB(point)).isEmpty();
    }

    private void advance(ServerLevel level) {
        long age = level.m_46467_() - start;
        if (age < 0 || age >= END || !landed && age >= TOUCHDOWN + 20) {
            finish(level);
            return;
        }
        if (age < TOUCHDOWN && !landed) {
            SupplyDropSync.send(level, site, start);
            return;
        }
        if (!landed) {
            // Never replay a missed landing. Recheck both the area and audience after the descent.
            if (level.m_6907_().stream().noneMatch(p -> playing(p) && site.m_203195_(p.m_20182_(), 72))
                || !safe(level, site) || !place(level)) {
                finish(level);
                return;
            }
            landed = true;
            m_77762_();
            SupplyDropSync.send(level, site, -1);
            sound(level, 1.4F);
        }
        if (!SurvivorSupplies.loaded(level, site)) return; // No chunk tickets while the signal times out.
        BarrelBlockEntity barrel = barrel(level);
        if (barrel == null || barrel.m_7770_() != null || barrel.m_7983_()) {
            finish(level);
            return;
        }
        level.m_8767_(ParticleTypes.f_175828_, site.m_123341_() + 0.5, site.m_123342_() + 1.25,
            site.m_123343_() + 0.5, 4, 0.35, 0.1, 0.35, 0.015);
    }

    private boolean place(ServerLevel level) {
        RandomSource random = level.m_213780_();
        List<ItemStack> items = List.of(new ItemStack(Items.f_42415_, 2 + random.m_188503_(2)),
            new ItemStack(Items.f_42616_, 3 + random.m_188503_(3)), new ItemStack(Items.f_42436_, 2),
            new ItemStack(Items.f_42580_, 4 + random.m_188503_(3)), new ItemStack(Items.f_42416_, 4));
        // Use the NPC whitelist, including the server's existing banned-item settings.
        if (items.stream().noneMatch(stack -> SurvivorSatchel.kind(stack) == SurvivorSatchel.Kind.TREASURE)) return false;
        if (!level.m_46597_(site, Blocks.f_50618_.m_49966_().m_61124_(BarrelBlock.f_49042_, Direction.UP))
            || !(level.m_7702_(site) instanceof BarrelBlockEntity barrel) || barrel.m_7770_() != null || !barrel.m_7983_()) return false;
        barrel.getPersistentData().m_128362_(MARK, id);
        int slot = 2;
        for (ItemStack item : items) {
            if (SurvivorSatchel.kind(item) != SurvivorSatchel.Kind.NONE) barrel.m_6836_(slot, item);
            slot += 5;
        }
        barrel.m_6596_();
        return true;
    }

    private void sound(ServerLevel level, float pitch) {
        level.m_5594_(null, site, SoundEvents.f_144243_, SoundSource.AMBIENT, 2.5F, pitch);
    }

    private BarrelBlockEntity barrel(ServerLevel level) {
        return SurvivorSupplies.loaded(level, site) && level.m_7702_(site) instanceof BarrelBlockEntity barrel
            && matches(barrel) ? barrel : null;
    }

    private boolean matches(BarrelBlockEntity barrel) {
        CompoundTag data = barrel.getPersistentData();
        return landed && barrel.m_58899_().equals(site) && data.m_128403_(MARK) && id.equals(data.m_128342_(MARK));
    }

    @SubscribeEvent
    public static void opened(PlayerContainerEvent.Open event) {
        if (event.getEntity().m_9236_() instanceof ServerLevel level && event.getContainer() instanceof ChestMenu menu
            && menu.m_39261_() instanceof BarrelBlockEntity barrel && barrel.getPersistentData().m_128403_(MARK)
            && level.m_46472_() == net.minecraft.world.level.Level.f_46428_) {
            SupplyDrop drop = get(level);
            if (drop.matches(barrel)) drop.finish(level);
        }
    }

    static boolean current(ServerLevel level, BarrelBlockEntity barrel) {
        return barrel.getPersistentData().m_128403_(MARK) && SurvivalEvents.activeIn(level) && get(level).matches(barrel);
    }

    record Notice(BlockPos site, UUID id) {}

    static Notice notice(ServerLevel level, SurvivorNpc npc) {
        SupplyDrop drop = get(level);
        if (!drop.landed || !drop.site.m_203195_(npc.m_20182_(), 24) || !npc.m_21444_(drop.site)) return null;
        BarrelBlockEntity barrel = drop.barrel(level);
        return barrel != null && SurvivorSupplies.candidate(level, barrel) ? new Notice(drop.site, drop.id) : null;
    }

    private void finish(ServerLevel level) {
        if (!landed) SupplyDropSync.send(level, site, -1);
        BarrelBlockEntity barrel = barrel(level);
        if (barrel != null) {
            barrel.getPersistentData().m_128473_(MARK);
            barrel.m_6596_();
        }
        // Never remove or refill a landed barrel. A dormant marker without a matching live event conveys no rights.
        site = null;
        id = null;
        start = 0;
        landed = false;
        if (!manual) remaining = -1;
        manual = false;
        m_77762_();
    }
}
