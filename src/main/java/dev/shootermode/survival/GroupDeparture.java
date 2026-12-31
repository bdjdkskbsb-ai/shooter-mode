package dev.shootermode.survival;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.StartupPack;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Synchronous same-level departure. No warehouse withdrawal or item writes. */
final class GroupDeparture {
    private static final String ROOT = "PlayerPersisted";
    private static final String PENDING = "shootermode_survival_class_pending";

    record Loadout(ListTag inventory, CompoundTag pack, CompoundTag persisted) {}
    static Loadout capture(ServerPlayer p) {
        if (p == null || p.f_8906_ == null || !p.f_8906_.f_9742_.m_129536_()
                || p.m_20159_() || p.f_36096_ != p.f_36095_ || !p.f_36095_.m_142621_().m_41619_()) return null;
        ListTag items = new ListTag();
        var inv = p.m_150109_();
        for (int i=0; i<inv.m_6643_(); i++)
            items.add(inv.m_8020_(i).m_41739_(new CompoundTag()).m_6426_());
        return new Loadout(items, StartupPack.worn(p).m_41739_(new CompoundTag()).m_6426_(),
            p.getPersistentData().m_128469_(ROOT).m_6426_());
    }

    private record Step(ServerLevel level,long session,ServerPlayer player, BlockPos target, Vec3 origin, Vec3 velocity,
                        float yaw, float pitch, float fall, CompoundTag before, CompoundTag next) implements DepartureBatch.Step {
        public boolean move() {
            player.m_8999_(level,target.m_123341_()+.5,target.m_123342_(),target.m_123343_()+.5,yaw,0);
            player.m_20256_(Vec3.f_82478_);
            player.f_19789_=0;
            return arrived();
        }
        public boolean arrived() {
            return player.m_284548_()==level && target.equals(player.m_20183_());
        }
        public void commit() {
            player.getPersistentData().m_128365_(ROOT,next);
            player.getPersistentData().m_128473_(PENDING);
        }
        public void undo() {
            player.getPersistentData().m_128365_(ROOT,before);
            player.getPersistentData().m_128356_(PENDING,session);
        }
        public void restore() {
            player.m_8999_(level,origin.f_82479_,origin.f_82480_,origin.f_82481_,yaw,pitch);
            player.m_20256_(velocity);
            player.f_19789_=fall;
        }
    }

    static boolean launch(List<ServerPlayer> players, long session, BooleanSupplier current) {
        if (players.size()<2 || players.size()>4 || session<=0 || !current.getAsBoolean()) return false;
        ServerLevel level=players.get(0).m_284548_();
        List<Step> steps=new ArrayList<>();
        Set<BlockPos> reserved=new HashSet<>();
        JsonObject empty=new JsonObject();
        empty.add("take",new JsonObject());
        for (ServerPlayer p:players) {
            if (p.m_284548_()!=level || !Reentry.mayRetry(p)) return false;
            CompoundTag before=p.getPersistentData().m_128469_(ROOT);
            var prepared=StartupWarehouse.plan(p,empty,before);
            var plan=prepared.plan();
            if (prepared.error()!=null || plan==null || !plan.slots().isEmpty()
                    || !plan.before().equals(plan.after()) || !StartupWarehouse.valid(p,plan,before)) return false;
            BlockPos target=steps.isEmpty() ? SurvivalEntry.choose(level,p).orElse(null)
                : SurvivalEntry.nearby(level,p,steps.get(0).target,reserved);
            if (target==null || !reserved.add(target)) return false;
            CompoundTag next=before.m_6426_();
            next.m_128356_("shootermode_survival_class_session",session);
            next.m_128379_("shootermode_survival_starter",true);
            next.m_128379_("shootermode_survival_given_pda",true);
            next.m_128379_("shootermode_survival_given_radio",true);
            steps.add(new Step(level,session,p,target,p.m_20182_(),p.m_20184_(),p.m_146908_(),p.m_146909_(),p.f_19789_,before,next));
        }
        // Chunk and collision checks may invoke other mods. Revalidate before moving and
        // after callbacks. Keep pending and protection until the entire batch has arrived.
        for (Step step:steps) if (!SurvivalEntry.safe(level,step.player,step.target)) return false;
        if (!new DepartureBatch(steps).run(current)) return false;
        for (ServerPlayer p:players) Reentry.clear(p);
        return true;
    }

    static void notifyStarted(List<ServerPlayer> players) {
        for (ServerPlayer p:players) {
            try { Net.toPlayer(p,"survivalCancel","{}"); }
            catch (RuntimeException ex) { com.mojang.logging.LogUtils.getLogger().warn("Lobby notification failed",ex); }
        }
    }
}
