package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.npc.SurvivorAgenda.Purpose;
import dev.shootermode.survival.npc.SurvivorNpcTypes.Faction;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.shootermode.survival.npc.NpcField.require;
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** Test-only schedules and observations in a disposable integrated server. No production test commands. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcAirdrop {
    private static final String MODE = NpcMetrics.MODE;
    private static final File FILE = new File("flight.nbt"), LANDED = new File("landed.nbt");
    private static final String DATA = "shootermode_supply_drop_v1";
    private static final List<SurvivorNpc> team = new ArrayList<>();
    private static int t, elapsed, before;
    private static long start;
    private static UUID id;
    private static volatile BlockPos site;
    private static volatile boolean done, pause, synced, cleared, use, inspected;
    private static volatile String shot, clientError;
    private static volatile CompoundTag barrelImage;
    private static volatile boolean watching;
    private static int observer, eventActors, fixtures, incidental;

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!TEST || !watching || done || event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel)
            || !(event.getEntity() instanceof SurvivorNpc)) return;
        // Count actual additions by origin. Ambient encounters from .77 may enter the same area at any tick.
        boolean scenario = false;
        for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
            if (frame.getClassName().equals(SupplyDrop.class.getName())) {
                eventActors++;
                return;
            }
            if (frame.getClassName().equals(NpcField.class.getName())) scenario = true;
        }
        if (scenario) fixtures++;
        else incidental++;
    }
    private static final boolean TEST = List.of("air", "airresume", "airopen", "airguard", "airidle", "airfirst").contains(MODE);

    @SubscribeEvent
    public static void client(TickEvent.ClientTickEvent event) {
        if (!TEST || event.phase != TickEvent.Phase.END || clientError != null || !watching) return;
        try {
            Minecraft mc = Minecraft.m_91087_();
            if (mc.f_91074_ == null || mc.f_91073_ == null || mc.f_91072_ == null) return;
            if (shot != null) {
                String name = shot;
                shot = null;
                Screenshot.m_92295_(new File("."), name + ".png", mc.m_91385_(), ignored -> log("SCREEN " + name));
            }
            if (pause) {
                pause = false;
                mc.m_91358_(false);
            }
            if (site != null && (!synced || !cleared)) {
                var field = SupplyDropView.class.getDeclaredField("flight");
                field.setAccessible(true);
                SupplyDropSync.Flight signal = (SupplyDropSync.Flight) field.get(null);
                if (!synced && signal != null) {
                    require(signal.site().equals(site) && signal.start() == start, "packet different from authority");
                    synced = true;
                    log("CLIENT synced original time and site");
                }
                if (synced && signal == null) cleared = true;
            }
            if (use && mc.f_91080_ == null && mc.f_91073_.m_8055_(site).m_60713_(Blocks.f_50618_)) {
                use = false;
                mc.f_91072_.m_233732_(mc.f_91074_, InteractionHand.MAIN_HAND, new BlockHitResult(
                    Vec3.m_82512_(site).m_82520_(0, 0, -.5), Direction.NORTH, site, false));
                log("CLIENT used the landed barrel");
            }
            if (barrelImage != null && !inspected && mc.f_91074_.f_36096_ instanceof ChestMenu menu) {
                for (int i = 0; i < 27; i++) {
                    ItemStack stack = ItemStack.m_41712_(barrelImage.m_128469_("slot" + i));
                    if (!ItemStack.m_41728_(stack, menu.m_38853_(i).m_7993_())) return;
                }
                inspected = true;
                log("CLIENT exact 27/27 slots in " + mc.f_91080_.getClass().getSimpleName());
                shot = "07-inventory";
            }
        } catch (Throwable ex) {
            clientError = ex.toString();
            ex.printStackTrace();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void server(TickEvent.ServerTickEvent event) {
        if (!TEST || done || event.phase != TickEvent.Phase.END) return;
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_6907_().size() != 1) return;
        try {
            if (t == 0) {
                require(NpcMetrics.disposable(event.getServer()) && SurvivalEvents.activeIn(level) != MODE.equals("airidle"), "guarded fixture");
                watching = true;
            }
            require(clientError == null, "client " + clientError);
            ++t;
            ServerPlayer player = level.m_6907_().get(0);
            switch (MODE) {
                case "air" -> begin(level, player);
                case "airresume" -> resume(level, player);
                case "airopen" -> open(level, player);
                case "airguard" -> boundaries(level, player);
                case "airfirst" -> first(level, player);
                case "airidle" -> inactive(level);
                default -> throw new AssertionError();
            }
            require(t < 1600 || done, "timeout");
        } catch (Throwable problem) {
            done = true;
            log("FAIL tick=" + t + " " + problem);
            problem.printStackTrace();
        }
    }

    static CompoundTag data(ServerLevel level) {
        return SupplyDrop.get(level).m_7176_(new CompoundTag());
    }

    private static void set(ServerLevel level, CompoundTag tag) {
        SupplyDrop state = SupplyDrop.read(tag);
        level.m_8895_().m_164855_(DATA, state);
        state.m_77762_();
    }

    private static void timer(ServerLevel level, int seconds) {
        CompoundTag tag = new CompoundTag();
        tag.m_128405_("remaining", seconds);
        set(level, tag);
    }

    private static void read(CompoundTag tag) {
        id = tag.m_128342_("id");
        start = tag.m_128454_("start");
        site = BlockPos.m_122022_(tag.m_128454_("site"));
    }

    private static void face(ServerLevel level, ServerPlayer p, double distance, float pitch) {
        p.m_8999_(level, site.m_123341_() + .5, site.m_123342_(), site.m_123343_() + .5 - distance, 0, pitch);
    }

    private static void checkpoint(ServerLevel level, CompoundTag tag, File file, String message) throws Exception {
        NbtIo.m_128944_(tag, file);
        level.m_7654_().m_195514_(true, true, true);
        pause = true;
        done = true;
        log("PASS " + message + " ticks=" + t + " save and quit now");
    }

    private static void begin(ServerLevel level, ServerPlayer player) throws Exception {
        if (t == 20) player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        if (t == 160) {
            int wait = data(level).m_128451_("remaining");
            require(wait >= 890 && wait <= 1500, "initial delay " + wait);
            log("START observed countdown=" + wait + " shortening only idle interval");
            timer(level, 1);
        }
        if (t <= 160) return;
        CompoundTag tag = data(level);
        if (site == null) {
            require(t <= 181, "schedule");
            if (!tag.m_128403_("id")) return;
            read(tag);
            face(level, player, 28, -49);
            log("START scheduled site=" + site + " start=" + start + " id=" + id);
        }
        long age = level.m_46467_() - start;
        require(!tag.m_128471_("landed") && level.m_8055_(site).m_60795_(), "container before touchdown");
        if (age == 120) shot = "01-plane";
        if (age == 158) shot = "02-release";
        if (age == 195) shot = "03-canopy";
        if (age == 210) {
            require(synced && !cleared && tag.equals(SupplyDrop.read(tag).m_7176_(new CompoundTag())), "flight persistence");
            checkpoint(level, tag, FILE, "airborne clientSynced=true age=" + age + " physicalBarrels=0");
        }
    }

    private static void populate(ServerLevel level) {
        for (int side : new int[]{-1, 1}) {
            SurvivorNpc lead = null;
            for (int i = 0; i < 4; i++) {
                BlockPos pos = site.m_7918_(side * (12 + (i % 2) * 2), 0, 2 * (i / 2));
                Faction faction = i > 0 ? Faction.MERCENARY : (side < 0 ? Faction.SURVIVOR : Faction.MILITARY);
                SurvivorNpc npc = NpcField.spawn(level, pos, faction);
                if (lead == null) lead = npc;
                else require(npc.tryJoinParty(lead), "group setup");
                team.add(npc);
            }
        }
        team.add(NpcField.spawn(level, site.m_7918_(0, 0, 13), Faction.MERCENARY));
        team.add(NpcField.spawn(level, site.m_7918_(35, 0, 0), Faction.MERCENARY));
        level.m_46469_().m_46170_(GameRules.f_46132_).m_46246_(false, level.m_7654_());
        log("START existing groups=2x4 solo=1 distantControl=1 mobGriefing=false");
    }

    private static int count(BarrelBlockEntity barrel) {
        int n = 0;
        for (int i = 0; i < 27; i++) n += barrel.m_8020_(i).m_41613_();
        return n;
    }

    private static CompoundTag contents(BarrelBlockEntity barrel) {
        CompoundTag tag = new CompoundTag();
        for (int i = 0; i < 27; i++) tag.m_128365_("slot" + i, barrel.m_8020_(i).m_41739_(new CompoundTag()));
        return tag;
    }

    private static int totalHeld() {
        int total = 0;
        for (SurvivorNpc npc : team) for (Kind kind : Kind.values()) if (kind != Kind.NONE) total += npc.agenda().pack.count(kind);
        return total;
    }

    private static void resume(ServerLevel level, ServerPlayer player) throws Exception {
        CompoundTag current = data(level);
        if (t == 1) {
            CompoundTag expected = NbtIo.m_128937_(FILE);
            require(current.equals(expected), "airborne state after restart");
            read(expected);
            elapsed = (int) (level.m_46467_() - start);
            log("OK flight reloaded same id, origin and tick age=" + elapsed);
        }
        long age = level.m_46467_() - start;
        if (t == 40) {
            require(age < 365, "restart was too late");
            face(level, player, 19, -40);
            populate(level);
        }
        if (age == 315) shot = "04-descent";
        if (age == 360) face(level, player, 13, -18);
        if (age == 415) shot = "05-approach";
        if (age < SupplyDrop.TOUCHDOWN) {
            require(level.m_8055_(site).m_60795_(), "early barrel");
            return;
        }
        require(current.m_128471_("landed") && id.equals(current.m_128342_("id"))
            && level.m_7702_(site) instanceof BarrelBlockEntity, "landing");
        BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(site);
        require(SupplyDrop.current(level, barrel), "wrong identity");
        int landed = (int) (age - SupplyDrop.TOUCHDOWN);
        if (landed == 0) {
            before = count(barrel);
            require(before >= 15 && barrel.m_8020_(2).m_41720_() == Items.f_42415_ && barrel.m_8020_(12).m_41720_() == Items.f_42436_, "valuable items");
            require(synced && team.size() == 10 && totalHeld() == 0, "pre-landing interaction");
            log("OK touchdown at age=" + age + " contents=" + before + " id=" + id);
        }
        if (landed == 60) {
            require(cleared && before == count(barrel) && totalHeld() == 0 && team.stream().noneMatch(n -> n.agenda().lastDrop != null), "mobGriefing or client cleanup");
            require(team.get(8).currentPartySize() == 1, "solo joined");
            level.m_46469_().m_46170_(GameRules.f_46132_).m_46246_(true, level.m_7654_());
            face(level, player, 11, 3);
            log("OK mobGriefing=false, scene cleared, switching to true");
        }
        if (landed == 100) {
            long seen = team.stream().filter(n -> id.equals(n.agenda().lastDrop)).count();
            require(seen == 9 && team.get(9).agenda().lastDrop == null, "visitors " + seen);
            for (int i = 0; i < 9; i++) require(team.get(i).agenda().purpose == Purpose.DROP, "intent " + i);
            log("OK two groups and solo chose same event; distant NPC stayed out");
            shot = "06-groups";
        }
        if (landed >= 100) {
            require(totalHeld() + count(barrel) == before && totalHeld() <= 1, "inventory conservation");
            for (int i = 0; i < 10; i++) {
                SurvivorNpc n = team.get(i);
                require(n.m_6084_() && !n.hostile() && !n.m_213877_(), "participant lost");
                if (i < 8 && i % 4 != 0) require(n.companionOf(team.get(i - i % 4)), "party broken");
            }
        }
        if (landed == 320) {
            require(totalHeld() == 1 && team.stream().noneMatch(n -> n.agenda().purpose == Purpose.DROP), "single transfer and release");
            List<SurvivorNpc> nearby = level.m_45976_(SurvivorNpc.class, new AABB(site).m_82400_(52));
            log("OK actors fixture=" + fixtures + " incidental=" + incidental + " event=" + eventActors + " around=" + nearby.size());
            require(nearby.containsAll(team) && team.size() == 10 && fixtures == 10 && eventActors == 0, "actor origin");
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                if (level.m_7702_(site.m_7918_(dx, 0, dz)) instanceof BarrelBlockEntity) observer++;
            }
            require(observer == 1, "barrels=" + observer);
            CompoundTag save = new CompoundTag();
            save.m_128365_("state", current);
            save.m_128365_("contents", contents(barrel));
            save.m_128365_("block", barrel.m_187482_());
            checkpoint(level, save, LANDED, "one barrel, groups intact, visitors=9 held=1 left=" + count(barrel) + " sceneCleared=true");
        }
    }

    private static void open(ServerLevel level, ServerPlayer player) throws Exception {
        if (t == 1) {
            CompoundTag expected = NbtIo.m_128937_(LANDED);
            require(data(level).equals(expected.m_128469_("state")), "landed state after restart");
            read(data(level));
        }
        if (t == 90) {
            CompoundTag expected = NbtIo.m_128937_(LANDED);
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(site);
            require(barrel != null && barrel.m_187482_().equals(expected.m_128469_("block")), "exact barrel after restart");
            require(!SurvivorSupplies.candidate(level, barrel) && SupplyDrop.current(level, barrel), "reservation after reload");
            barrelImage = expected.m_128469_("contents");
            face(level, player, 2.75, 21);
            log("OK landed identity and complete block NBT, no refill");
        }
        if (t == 120) use = true;
        if (t == 220) {
            require(inspected && player.f_36096_ instanceof ChestMenu, "client container content");
            require(!data(level).m_128403_("id") && !synced, "stale event");
            player.m_6915_();
        }
        if (t == 300) {
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(site);
            int remaining = data(level).m_128451_("remaining");
            require(remaining > 880 && remaining <= 1500 && !barrel.getPersistentData().m_128403_(SupplyDrop.MARK)
                && contents(barrel).equals(barrelImage) && !SurvivorSupplies.candidate(level, barrel), "player ownership");
            log("PASS ticks=" + t + " exact=27 scene=false event=false playerStorage=true remaining=" + remaining);
            done = true;
        }
    }

    /** Open via the real client while the NPC is still walking. A later refill belongs to the player. */
    private static void first(ServerLevel level, ServerPlayer player) {
        if (t == 20) player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        if (t < 160) return;
        if (site == null && level.m_46467_() % 20 == 0) {
            id = UUID.randomUUID();
            site = NpcField.at(0, 13);
            team.add(NpcField.spawn(level, site.m_7918_(12, 0, 0), Faction.SURVIVOR));
            due(level, site, SupplyDrop.TOUCHDOWN, false);
            elapsed = t + 20;
            return;
        }
        if (site == null || t < elapsed) return;
        int age = t - elapsed;
        SurvivorNpc visitor = team.get(0);
        BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(site);
        require(barrel != null && totalHeld() == 0, "unwanted transfer");
        if (age == 0) {
            require(SupplyDrop.current(level, barrel), "first landing");
            barrelImage = contents(barrel);
            before = count(barrel);
        }
        if (age == 25) {
            require(visitor.agenda().purpose == Purpose.DROP && visitor.agenda().target.equals(site), "visitor chose delivery");
            require(id.equals(SurvivorAgenda.read(visitor.agenda().save(), visitor.m_20148_()).lastDrop), "last visit persistence");
            face(level, player, 2.75, 21);
            log("OK genuine incoming NPC and stored event id");
        }
        if (age == 40) use = true;
        if (age == 125) {
            require(inspected && player.f_36096_ instanceof ChestMenu && !data(level).m_128403_("id"), "opening releases event");
            require(visitor.agenda().purpose != Purpose.DROP && count(barrel) == before, "left untouched");
            log("OK unreserved barrel opened first, exact player inventory view, visitor resumed");
            player.m_6915_();
            barrel.m_6836_(0, new ItemStack(Items.f_42406_, 7));
            face(level, player, 13, 0);
        }
        if (age == 575) {
            require(count(barrel) == before + 7 && !SurvivorSupplies.candidate(level, barrel) && visitor.agenda().visits > 0
                && !data(level).m_128403_("id") && eventActors == 0, "private refill or resumption");
            log("PASS ticks=" + t + " contents=" + before + " refill=7 held=0 visits=" + visitor.agenda().visits + " eventSpawns=0");
            done = true;
        }
    }

    private static void inactive(ServerLevel level) {
        if (t == 10) timer(level, 1);
        if (t == 240) {
            require(data(level).m_128451_("remaining") == 1 && !data(level).m_128403_("id"), "inactive countdown");
            log("PASS mode off, scheduler stayed idle ticks=" + t);
            done = true;
        }
    }

    // Move only the test event clock to an exact server boundary. Production placement and opening run normally.
    private static void due(ServerLevel level, BlockPos p, int age, boolean landed) {
        CompoundTag tag = new CompoundTag();
        tag.m_128362_("id", id);
        tag.m_128356_("start", level.m_46467_() + 20 - age);
        tag.m_128356_("site", p.m_121878_());
        tag.m_128379_("landed", landed);
        set(level, tag);
    }

    private static void boundaries(ServerLevel level, ServerPlayer player) {
        BlockPos p = NpcField.at(0, 13);
        if (t == 20) {
            player.m_143403_(GameType.CREATIVE);
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
            timer(level, 1);
        }
        if (t < 160 || level.m_46467_() % 20 != 0) return;
        int step = ++observer;
        if (step == 1) {
            require(data(level).m_128451_("remaining") == 1, "creative scheduler");
            player.m_143403_(GameType.SURVIVAL);
            require(SupplyDrop.safe(level, p), "base ground");
            BlockPos distant = p.m_7918_(4096, 0, 4096);
            require(!SupplyDrop.safe(level, distant) && level.m_7726_().m_7131_(distant.m_123341_() >> 4, distant.m_123343_() >> 4) == null, "forced chunk");
            require(!SupplyDrop.safe(level, player.m_20183_()), "occupied");
            require(!SupplyDrop.safe(level, p.m_6630_(390)), "height");
            require(level.m_46597_(p.m_7495_(), Blocks.f_50705_.m_49966_()) && !SupplyDrop.safe(level, p), "constructed floor");
            level.m_46597_(p.m_7495_(), Blocks.f_50440_.m_49966_());
            level.m_46597_(p, Blocks.f_49990_.m_49966_());
            require(!SupplyDrop.safe(level, p), "water");
            level.m_7471_(p, false);
            level.m_46597_(p, Blocks.f_50016_.m_49966_());
            level.m_46597_(p.m_6630_(8), Blocks.f_50058_.m_49966_());
            require(!SupplyDrop.safe(level, p), "glass roof");
            level.m_7471_(p.m_6630_(8), false);
            require(SupplyDrop.safe(level, p), "restored");
            id = UUID.randomUUID();
            due(level, p, SupplyDrop.TOUCHDOWN, false);
            level.m_46597_(p, Blocks.f_50705_.m_49966_());
            log("OK no schedule in creative, rejected player, unloaded, high, planks, water and glass cover");
        } else if (step == 2) {
            require(level.m_8055_(p).m_60713_(Blocks.f_50705_) && !data(level).m_128403_("id"), "occupied landing");
            level.m_7471_(p, false);
            due(level, p, SupplyDrop.TOUCHDOWN + 20, false);
        } else if (step == 3) {
            require(level.m_8055_(p).m_60795_() && !data(level).m_128403_("id"), "late flight replay");
            log("OK late or obstructed flight cancelled without overwriting");
            due(level, p, SupplyDrop.TOUCHDOWN, false);
        } else if (step == 4) {
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(p);
            require(SupplyDrop.current(level, barrel), "expected active drop");
            barrelImage = contents(barrel);
            // Simulate an old event file alongside a newer chunk. It must never refill the placed barrel.
            barrel.m_6836_(2, ItemStack.f_41583_);
            due(level, p, SupplyDrop.TOUCHDOWN, false);
        } else if (step == 5) {
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(p);
            require(!data(level).m_128403_("id") && barrel.m_8020_(2).m_41619_() && !SurvivorSupplies.candidate(level, barrel), "repeated creation");
            log("OK stale pre-landing snapshot cannot refill a looted slot");
            due(level, p, SupplyDrop.END, true);
        } else if (step == 6) {
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(p);
            require(!data(level).m_128403_("id") && !barrel.getPersistentData().m_128403_(SupplyDrop.MARK)
                && barrel.m_8020_(2).m_41619_() && !barrel.m_8020_(12).m_41619_(), "expiration");
            log("OK expired event removed its own marker, preserved remaining stacks");
            BlockPos b = p.m_7918_(6, 0, 0);
            due(level, b, SupplyDrop.TOUCHDOWN, false);
        } else if (step == 7) {
            BlockPos b = p.m_7918_(6, 0, 0);
            BarrelBlockEntity old = (BarrelBlockEntity) level.m_7702_(b);
            require(SupplyDrop.current(level, old), "second fixture");
            old.m_6211_();
            level.m_7471_(b, false);
            level.m_46597_(b, Blocks.f_50618_.m_49966_());
            BarrelBlockEntity personal = (BarrelBlockEntity) level.m_7702_(b);
            personal.m_6836_(0, new ItemStack(Items.f_42406_, 7));
            require(!SurvivorSupplies.candidate(level, personal), "replacement chest eligible");
        } else if (step == 8) {
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(p.m_7918_(6, 0, 0));
            require(!data(level).m_128403_("id") && count(barrel) == 7, "private replacement");
            log("OK replacement barrel private with 7 units");
            due(level, p.m_7918_(-6, 0, 0), SupplyDrop.TOUCHDOWN, false);
        } else if (step == 9) {
            BarrelBlockEntity barrel = (BarrelBlockEntity) level.m_7702_(p.m_7918_(-6, 0, 0));
            require(SupplyDrop.current(level, barrel), "empty fixture");
            barrel.m_6211_();
        } else if (step == 10) {
            require(!data(level).m_128403_("id"), "empty barrel");
            log("OK empty crate finished");
            due(level, p.m_7918_(0, 0, 6), 40, false);
            player.m_8999_(level, 1536.5, -60, 1536.5, 0, 0);
        } else if (step == 31) {
            require(!SurvivorSupplies.loaded(level, p) && !data(level).m_128403_("id"), "departed player cancellation");
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        } else if (step == 40) {
            require(SurvivorSupplies.loaded(level, p) && level.m_8055_(p.m_7918_(0, 0, 6)).m_60795_() && !data(level).m_128403_("id"), "ghost barrel after return");
            log("PASS ticks=" + t + " absent player and unloaded landing cancelled, no duplicate on return");
            done = true;
        }
    }
}
