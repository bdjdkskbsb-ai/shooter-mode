package dev.shootermode.survival;

import dev.shootermode.net.Net;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;

/** Separate, spawn-generation-bound ordinary match pose state. */
final class MatchPoseServer {
    private static final long COOLDOWN=16L;
    private static final WeakHashMap<ServerPlayer,State> states=new WeakHashMap<>();
    private static final class State {
        final String token;
        boolean prone;
        long nextAction,nextChange,last;
        State(String token,long now) {this.token=token;last=now;}
    }
    private MatchPoseServer() {}

    private static void reply(ServerPlayer p,State s,String result) {
        Net.toPlayer(p,"matchMantle","posture/"+s.token+"/"+result);
    }
    private static boolean physical(ServerPlayer p,State s) {
        Pose pose=p.m_20089_();
        return !p.m_5833_() && !p.m_7500_() && !p.m_6117_() && !p.m_150110_().f_35935_
            && p.m_20202_()==null && !p.m_20069_() && !p.m_20077_()
            && (pose==Pose.STANDING || pose==Pose.CROUCHING || pose==Pose.SWIMMING)
            && (s.prone ? p.getForcedPose()==Pose.SWIMMING : p.getForcedPose()==null);
    }
    private static void release(ServerPlayer p,State s) {
        if(!s.prone) return;
        s.prone=false;
        // Release only our override. Vanilla still decides a collision-safe pose;
        // never force STANDING when an entitlement is revoked in a low space.
        if(p.getForcedPose()==Pose.SWIMMING) p.setForcedPose(null);
    }
    static void revoke(ServerPlayer p,String token,boolean notify) {
        State s=states.get(p);
        if(s==null || !s.token.equals(token)) return;
        states.remove(p);release(p,s);
        if(notify) reply(p,s,"up");
    }
    static void receive(ServerPlayer p,String token,String action) {
        if(!("up".equals(action)||"down".equals(action)) || !MatchMantlePermit.allowed(p,token)
            || p.f_36095_!=p.f_36096_ || !p.f_36095_.m_142621_().m_41619_()) return;
        long now=p.m_284548_().m_46467_();
        State s=states.get(p);
        if(s!=null && !s.token.equals(token)) return;
        if(s==null) {s=new State(token,now);states.put(p,s);}
        if(!physical(p,s) || now<s.last) return;
        if(now<s.nextAction && s.nextAction-now<=4L) return;
        s.nextAction=now+4L;s.last=now;
        boolean down="down".equals(action);
        if(s.prone==down) {reply(p,s,down?"down":"up");return;}
        if(now<s.nextChange && s.nextChange-now<=COOLDOWN) {reply(p,s,"cooldown");return;}
        if(down) {
            if(!p.m_20096_() || p.m_20089_()==Pose.SWIMMING || MantleServer.active(p)
                || !FieldMovement.room(p,.6)) {reply(p,s,"up");return;}
            p.setForcedPose(Pose.SWIMMING);p.m_20124_(Pose.SWIMMING);p.m_6858_(false);
            s.prone=true;
        } else {
            if(!FieldMovement.room(p,1.8)) {reply(p,s,"blocked");return;}
            release(p,s);
        }
        s.nextChange=now+COOLDOWN;
        reply(p,s,down?"down":"up");
    }
    static void tick(ServerPlayer p) {
        State s=states.get(p);
        if(s==null) return;
        long now=p.m_284548_().m_46467_();
        if(!MatchMantlePermit.allowed(p,s.token)) {revoke(p,s.token,true);return;}
        if(now<s.last || !physical(p,s)) {revoke(p,s.token,true);return;}
        if(s.prone) {
            p.m_6858_(false);
            if(now%30L==0L) reply(p,s,"down");
        } else if(now-s.last>40L) states.remove(p);
    }
}
