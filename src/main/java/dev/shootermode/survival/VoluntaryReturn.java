package dev.shootermode.survival;

import com.google.gson.JsonObject;
import dev.shootermode.game.MapRestore;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.SurvivalDevices;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** Voluntary return is an ordinary game preparation transition, not an item
 * transaction. WAIT owns no persistent state and grants no protection. */
public final class VoluntaryReturn {
    private static final int DURATION = 160;
    private static final int LEASE = 15;
    private static final int RETRY = 8;
    private static final WeakHashMap<ServerPlayer,Attempt> attempts = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> nextBegin = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> nextDenial = new WeakHashMap<>();

    private VoluntaryReturn() {}

    public static void register() {
        var bus=MinecraftForge.EVENT_BUS;
        // Observe accepted physical damage; do not cancel or alter the damage.
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::attack);
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::hurt);
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::damage);
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::death);
        bus.addListener(VoluntaryReturn::container);
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::interact);
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::hit);
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::travel);
        bus.addListener(VoluntaryReturn::dimension);
        bus.addListener(VoluntaryReturn::logout);
        bus.addListener(VoluntaryReturn::clonePlayer);
        // As with MantleServer, inspect authoritative coordinates after the
        // connection has restored them, rather than a speculative player tick.
        bus.addListener(EventPriority.LOWEST,VoluntaryReturn::tick);
    }

    private static void attack(LivingAttackEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && e.getAmount()>0) reset(p,"damage",true);
    }
    private static void hurt(LivingHurtEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && e.getAmount()>0) reset(p,"damage",true);
    }
    private static void damage(LivingDamageEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && e.getAmount()>0) reset(p,"damage",true);
    }
    private static void death(LivingDeathEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) reset(p,"damage",true);
    }
    private static void container(PlayerContainerEvent.Open e) {
        if(e.getEntity() instanceof ServerPlayer p) reset(p,"busy",true);
    }
    private static void interact(PlayerInteractEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) reset(p,"busy",true);
    }
    private static void hit(AttackEntityEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) reset(p,"busy",true);
    }
    private static void travel(EntityTravelToDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) reset(p,"session",true);
    }
    private static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) reset(p,"session",true);
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            reset(p,"session",false);
            nextBegin.remove(p);
            nextDenial.remove(p);
        }
    }
    private static void clonePlayer(PlayerEvent.Clone e) {
        if(e.getOriginal() instanceof ServerPlayer p) {
            reset(p,"session",false);
            nextBegin.remove(p);
            nextDenial.remove(p);
        }
    }

    private static boolean uuid(String value) {
        return value != null && value.length()==36 && value.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    public static boolean receive(ServerPlayer p,String type,String payload) {
        if(!"survivalReturn".equals(type)) return false;
        if(p==null || payload==null || payload.length()>43 || Reentry.guarded(p)) return true;
        int split=payload.indexOf(':');
        if(split<0) return true;
        String action=payload.substring(0,split), value=payload.substring(split+1);
        if(!uuid(value)) return true;
        long now=p.m_284548_().m_46467_();
        Attempt a=attempts.get(p);
        switch(action) {
            case "begin" -> begin(p,value,now,a);
            case "beat" -> {
                if(a==null || !a.token.equals(value)) return true;
                String problem=validate(p,a,now,false);
                if(problem!=null) reset(p,problem,true);
                else {
                    a.leaseUntil=now+LEASE;
                    waiting(p,a,now);
                }
            }
            case "cancel" -> {
                // A close before the first acknowledgement can carry the exact
                // client nonce, but it can never affect another attempt/player.
                if(a!=null && (a.token.equals(value) || a.nonce.equals(value))) reset(p,"closed",true);
            }
            default -> { }
        }
        return true;
    }

    private static void begin(ServerPlayer p,String nonce,long now,Attempt current) {
        if(current!=null) {
            String problem=validate(p,current,now,false);
            if(problem==null) {
                if(current.nonce.equals(nonce)) waiting(p,current,now);
                else deny(p,nonce,"busy",now);
                return;
            }
            reset(p,problem,true);
            deny(p,nonce,"cooldown",now);
            return;
        }
        Long until=nextBegin.get(p);
        if(until!=null && now<until && until-now<=RETRY) {
            deny(p,nonce,"cooldown",now);
            return;
        }
        nextBegin.put(p,now+RETRY);
        String problem=eligible(p);
        if(problem!=null) {
            deny(p,nonce,problem,now);
            return;
        }
        if(!still(p)) {
            deny(p,nonce,"moved",now);
            return;
        }
        InteractionHand hand=SurvivalDevices.isAtlas(p.m_21205_()) ? InteractionHand.MAIN_HAND :
            SurvivalDevices.isAtlas(p.m_21206_()) ? InteractionHand.OFF_HAND : null;
        CompoundTag device=hand==null?null:device(p.m_21120_(hand));
        if(device==null) {
            deny(p,nonce,"device",now);
            return;
        }
        Attempt a=new Attempt(p,nonce,now,hand,device);
        attempts.put(p,a);
        waiting(p,a,now);
    }

    static String eligible(ServerPlayer p) {
        if(!Reentry.inScope(p) || MapRestore.restoring() || !p.m_6084_() || p.m_213877_()
                || p.m_284548_().m_7654_().m_6846_().m_11259_(p.m_20148_()) != p) return "scope";
        if(!SurvivalLaunch.enteredCurrentSession(p) || SurvivalLaunch.pending(p) || Reentry.guarded(p)) return "not_entered";
        if(p.f_36096_!=p.f_36095_ || !p.f_36095_.m_142621_().m_41619_() || p.m_6117_()
                || !FieldMovement.eligible(p) || p.getForcedPose()!=null || p.m_20089_()!=Pose.STANDING
                || p.m_150110_().f_35935_ || p.m_6147_() || FieldMovement.climbing(p)) return "busy";
        if(!grounded(p)) return "ground";
        return null;
    }

    /** Require actual loaded block collision support at the feet, not only a
     * reported on-ground bit. Fractional shapes (slabs etc.) work unchanged. */
    private static boolean grounded(ServerPlayer p) {
        ServerLevel level=p.m_284548_();
        double x=p.m_20185_(), y=p.m_20186_(), z=p.m_20189_();
        if(!p.m_20096_() || !Double.isFinite(x+y+z) || !FieldMovement.loaded(level,x,y,z)) return false;
        AABB foot=new AABB(x-.275,y-.075,z-.275,x+.275,y+.01,z+.275);
        for(var shape:level.m_186434_(p,foot)) for(AABB box:shape.m_83299_()) {
            double ox=Math.min(foot.f_82291_,box.f_82291_)-Math.max(foot.f_82288_,box.f_82288_);
            double oz=Math.min(foot.f_82293_,box.f_82293_)-Math.max(foot.f_82290_,box.f_82290_);
            if(Math.abs(box.f_82292_-y)<=.055 && ox*oz>.001 && ox>0 && oz>0) return true;
        }
        return false;
    }

    private static boolean still(ServerPlayer p) {
        var v=p.m_20184_();
        return Double.isFinite(v.f_82479_+v.f_82480_+v.f_82481_)
            && Math.hypot(v.f_82479_,v.f_82481_)<=.06 && v.f_82480_>=-.20 && v.f_82480_<=.075;
    }

    private static CompoundTag device(ItemStack stack) {
        if(!SurvivalDevices.isAtlas(stack) || stack.m_41613_()!=1) return null;
        try { return stack.m_41739_(new CompoundTag()); }
        catch(RuntimeException invalid) { return null; }
    }

    private static String validate(ServerPlayer p,Attempt a,long now,boolean step) {
        if(p.m_284548_()!=a.level || !p.m_20148_().equals(a.player)
                || SurvivalWorldData.get(a.level).session!=a.session || now<a.start) return "session";
        String problem=eligible(p);
        if(problem!=null) return problem;
        if(a.hand==InteractionHand.MAIN_HAND && p.m_150109_().f_35977_!=a.selected
                || !a.device.equals(device(p.m_21120_(a.hand)))) return "device";
        double x=p.m_20185_(),y=p.m_20186_(),z=p.m_20189_();
        double delta=Math.hypot(x-a.lastX,z-a.lastZ);
        if(!still(p) || Math.hypot(x-a.x,z-a.z)>.30 || Math.abs(y-a.y)>.10
                || delta>.08 || a.walked+delta>.30 || Math.abs(y-a.lastY)>.08) return "moved";
        if(now>a.leaseUntil) return "lease";
        if(step) {
            a.walked+=delta;
            a.lastX=x;a.lastY=y;a.lastZ=z;
        }
        return null;
    }

    private static void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || attempts.isEmpty()) return;
        for(ServerPlayer p:attempts.keySet().toArray(ServerPlayer[]::new)) {
            Attempt a=attempts.get(p);
            if(a==null || a.level.m_7654_()!=e.getServer()) continue;
            long now=p.m_284548_().m_46467_();
            String problem=validate(p,a,now,true);
            if(problem!=null) {
                reset(p,problem,true);
                continue;
            }
            if(now-a.start<DURATION) continue;
            attempts.remove(p);
            if(!Reentry.beginVoluntaryPreparation(p,a.level,a.session)) {
                reply(p,"cancelled",a.nonce,a.token,0,"commit");
                nextBegin.put(p,now+RETRY);
                continue;
            }
            // One authoritative transition. The client closes only its exact
            // matching window before the normal protected preparation packet.
            reply(p,"success",a.nonce,a.token,0,"");
            try { Reentry.resume(p); }
            catch(RuntimeException disconnected) {
                // Commit has already persisted the ordinary protected resume
                // record. The existing recovery prompt/relogin restores it.
            }
        }
    }

    static void reset(ServerPlayer p,String reason,boolean notify) {
        if(p==null) return;
        Attempt a=attempts.remove(p);
        if(a==null) return;
        nextBegin.put(p,p.m_284548_().m_46467_()+RETRY);
        if(notify) reply(p,"cancelled",a.nonce,a.token,0,reason);
    }

    private static void waiting(ServerPlayer p,Attempt a,long now) {
        if(now<a.lastReply || now-a.lastReply>=3) {
            a.lastReply=now;
            reply(p,"waiting",a.nonce,a.token,(int)Math.max(0,Math.min(DURATION,a.start+DURATION-now)),"");
        }
    }
    private static void deny(ServerPlayer p,String nonce,String reason,long now) {
        Long until=nextDenial.get(p);
        if(until!=null && now<until && until-now<=3) return;
        nextDenial.put(p,now+3);
        reply(p,"denied",nonce,"",0,reason);
    }
    private static void reply(ServerPlayer p,String state,String nonce,String token,int remaining,String reason) {
        JsonObject out=new JsonObject();
        out.addProperty("state",state);
        out.addProperty("nonce",nonce);
        out.addProperty("token",token);
        out.addProperty("remaining",remaining);
        out.addProperty("reason",reason);
        try { Net.toPlayer(p,"survivalReturn",out.toString()); }
        catch(RuntimeException disconnected) {
            // No client acknowledgement can confer permission. If the commit
            // happened already, existing protected-reentry resume handles it.
        }
    }

    private static final class Attempt {
        final ServerLevel level;
        final UUID player;
        final long session,start;
        final String nonce,token;
        final double x,y,z;
        final InteractionHand hand;
        final CompoundTag device;
        final int selected;
        long leaseUntil,lastReply;
        double lastX,lastY,lastZ,walked;

        Attempt(ServerPlayer p,String nonce,long now,InteractionHand hand,CompoundTag device) {
            this.level=p.m_284548_();this.player=p.m_20148_();
            this.session=SurvivalWorldData.get(level).session;this.start=now;
            this.nonce=nonce;this.token=UUID.randomUUID().toString();
            this.x=this.lastX=p.m_20185_();this.y=this.lastY=p.m_20186_();this.z=this.lastZ=p.m_20189_();
            this.hand=hand;this.device=device.m_6426_();this.selected=p.m_150109_().f_35977_;
            this.leaseUntil=now+LEASE;this.lastReply=now-3;
        }
    }
}
