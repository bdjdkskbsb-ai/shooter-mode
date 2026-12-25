package dev.shootermode.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;

/** Owning-client grant handshake for ordinary match climbing only. */
final class MatchMantleClient {
    private static ClientPacketListener connection;
    private static ClientLevel level;
    private static LocalPlayer owner;
    private static String token,highestToken;
    private static long highestSerial=-1,rebindSerial=-1,tick,nextAck,nextSync;
    private static JsonObject hudAtGrant;
    private static boolean fresh, confirmed, wasReady;

    private MatchMantleClient() {}

    static void disconnect() {
        MatchPoseClient.clear();
        connection=null;level=null;owner=null;token=highestToken=null;highestSerial=rebindSerial=-1;
        hudAtGrant=null;fresh=confirmed=wasReady=false;nextAck=nextSync=0;
    }

    private static void clearGrant(Minecraft mc) {
        boolean hadGrant=token!=null;
        MatchPoseClient.clear();
        token=null;hudAtGrant=null;fresh=confirmed=wasReady=false;nextAck=0;
        if(hadGrant) MantleClient.resetOwner(mc);
    }

    private static void track(Minecraft mc) {
        if(connection!=mc.m_91403_()) {
            clearGrant(mc);highestSerial=rebindSerial=-1;highestToken=null;nextSync=0;connection=mc.m_91403_();
        }
        if(owner!=mc.f_91074_ || level!=mc.f_91073_) {
            // A grant can precede local world/player replacement. Only an unconfirmed
            // grant may rebind from a same-token resend; server still proves it current.
            if(token!=null) rebindSerial=!confirmed?highestSerial:-1;
            clearGrant(mc);owner=mc.f_91074_;level=mc.f_91073_;
        }
    }

    private static boolean status() {
        return ClientState.inMatch() && "RUNNING".equals(ClientState.str("st")) && "ALIVE".equals(ClientState.status());
    }

    private static boolean snapshot(Minecraft mc) {
        long age=FieldHudClock.matchAgeMillis(mc);
        return status() && age>=0L && age<=8000L;
    }

    static boolean hasGrant(Minecraft mc) {
        return token!=null && connection!=null && owner!=null && level!=null
            && owner==mc.f_91074_ && level==mc.f_91073_ && connection==mc.m_91403_();
    }

    static void tick(Minecraft mc) {
        tick++;track(mc);
        if(!hasGrant(mc)) {
            if(connection!=null && owner!=null && level!=null && snapshot(mc) && tick>=nextSync) {
                // A query cannot create a grant; it only asks the server to resend its
                // existing own grant if a legitimate local identity replacement lost it.
                Net.toServer("matchMantle","sync");nextSync=tick+40;
            }
            return;
        }
        if(fresh && !status()) {rebindSerial=-1;clearGrant(mc);return;}
        if(!fresh && ClientState.hud!=hudAtGrant && snapshot(mc)) fresh=true;
        if(fresh && !confirmed && snapshot(mc) && tick>=nextAck) {
            Net.toServer("matchMantle","ack/"+token);nextAck=tick+20;
        }
        boolean readyNow=ready(mc);
        if(wasReady && !readyNow) edge(mc,"cancel");
        wasReady=readyNow;
    }

    static boolean poseConfirmed(Minecraft mc) {
        return hasGrant(mc) && fresh && confirmed && snapshot(mc);
    }

    static boolean poseReady(Minecraft mc) {
        if(!poseConfirmed(mc)) return false;
        LocalPlayer p=owner;
        Pose pose=p.m_20089_();
        return mc.f_91072_!=null && mc.f_91072_.m_105295_()==GameType.SURVIVAL
            && mc.m_91302_() && mc.f_91080_==null && mc.m_91288_()==p
            && p.m_6084_() && !p.m_5833_() && !p.m_7500_() && !p.m_6117_()
            && p.f_36096_==p.f_36095_ && p.f_36095_.m_142621_().m_41619_()
            && p.m_20202_()==null && !p.m_20069_() && !p.m_20077_() && !p.m_150110_().f_35935_
            && ((p.getForcedPose()==null && (pose==Pose.STANDING || pose==Pose.CROUCHING))
                || MatchPoseClient.owned(p));
    }

    static void pose(Minecraft mc,String action) {
        if(poseReady(mc)) Net.toServer("matchMantle","pose/"+token+"/"+action);
    }

    static boolean ready(Minecraft mc) {
        if(!hasGrant(mc) || !fresh || !confirmed || !snapshot(mc)) return false;
        LocalPlayer p=owner;
        return mc.f_91072_!=null && mc.f_91072_.m_105295_()==GameType.SURVIVAL
            && mc.m_91302_() && mc.f_91080_==null && mc.m_91288_()==p
            && p.m_6084_() && !p.m_5833_() && !p.m_7500_() && !p.m_6117_()
            && p.f_36096_==p.f_36095_ && p.f_36095_.m_142621_().m_41619_()
            && p.getForcedPose()==null && p.m_20089_()==Pose.STANDING
            && p.m_20202_()==null && !p.m_20069_() && !p.m_20077_() && !p.m_150110_().f_35935_;
    }

    static void edge(Minecraft mc,String action) {
        if(hasGrant(mc) && confirmed && ("cancel".equals(action) || ready(mc))) {
            if(!"cancel".equals(action)) wasReady=true;
            Net.toServer("matchMantle","edge/"+token+"/"+action);
        }
    }

    static boolean receive(Minecraft mc,String type,String message) {
        if(!"matchMantle".equals(type)) return false;
        track(mc);
        if(message==null || message.length()>512 || connection==null || owner==null || level==null) return true;
        String[] parts=message.split("/",4);
        if(parts.length==4 && "grant".equals(parts[0])) {
            long serial;
            try {
                if(!UUID.fromString(parts[1]).toString().equals(parts[1])) return true;
                serial=Long.parseLong(parts[2]);
            } catch(IllegalArgumentException ex) {return true;}
            if(serial<1 || !parts[3].equals(level.m_46472_().m_135782_().toString())) return true;
            if(serial<highestSerial || serial==highestSerial && !(token==null && rebindSerial==serial && parts[1].equals(highestToken))) return true;
            clearGrant(mc);MantleClient.resetOwner(mc);
            highestSerial=serial;highestToken=parts[1];rebindSerial=-1;token=parts[1];hudAtGrant=ClientState.hud;
        } else if(parts.length==2 && "revoke".equals(parts[0]) && parts[1].equals(highestToken)) {
            // Revoke also retires a locally interrupted pre-ack grant which has not
            // yet rebound; an old resend cannot revive it.
            rebindSerial=-1;clearGrant(mc);
        } else if(hasGrant(mc) && parts.length>=2 && token.equals(parts[1])) {
            if(parts.length==2 && "ready".equals(parts[0]) && fresh) confirmed=true;
            else if(parts.length==3 && "posture".equals(parts[0]) && confirmed)
                MatchPoseClient.receive(mc,parts[2]);
            else if(parts.length==4 && "phase".equals(parts[0]) && confirmed
                    && ("0".equals(parts[3]) || "1".equals(parts[3]))) {
                if("end".equals(parts[2]) || ready(mc)) MantleClient.ownMatchPhase(owner,parts[2],"1".equals(parts[3]));
            }
        }
        return true;
    }
}
