package dev.shootermode.survival;

import dev.shootermode.game.GameManager;
import dev.shootermode.game.PlayerData;
import dev.shootermode.net.Net;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Server-owned grant for ordinary movement only, bound to an existing approved match spawn. */
public final class MatchMantlePermit {
    private static final Map<ServerPlayer, Permit> permits=new IdentityHashMap<>();
    private static MinecraftServer roundServer;
    private static UUID epoch;
    private static long serial;

    private MatchMantlePermit() {}

    private static final class Permit {
        final UUID epoch;
        final ServerLevel level;
        final PlayerData data;
        final String token=UUID.randomUUID().toString();
        final long serial=++MatchMantlePermit.serial;
        boolean sent, acknowledged;
        long lastSent=Long.MIN_VALUE;
        Permit(UUID epoch,ServerLevel level,PlayerData data) {
            this.epoch=epoch;this.level=level;this.data=data;
        }
    }

    public static void beginRound(MinecraftServer server) {
        endRound();
        if(server!=null && server==GameManager.server && GameManager.state==GameManager.State.COUNTDOWN) {
            roundServer=server;epoch=UUID.randomUUID();
        }
    }

    public static void beforeSpawn(ServerPlayer player) {
        revoke(player,true);
        if(GameManager.state==GameManager.State.COUNTDOWN || GameManager.state==GameManager.State.RUNNING)
            MantleServer.reset(player,true);
    }

    /** Called only by the existing spawn path after its actual nonfallback landing. */
    public static void approvedSpawn(ServerPlayer player,PlayerData data,ServerLevel expected,double x,double y,double z) {
        if(epoch==null || expected==null || player==null || player.m_284548_()!=expected
                || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || Math.abs(player.m_20185_()-x)>1e-4 || Math.abs(player.m_20186_()-y)>1e-4 || Math.abs(player.m_20189_()-z)>1e-4) return;
        Permit permit=new Permit(epoch,expected,data);
        if(!valid(player,permit)) return;
        permits.put(player,permit);
        if(GameManager.state==GameManager.State.RUNNING) sendGrant(player,permit);
    }

    public static void running() {
        if(roundServer!=null) tick(roundServer);
    }

    public static void endRound() {
        for(ServerPlayer player:permits.keySet().toArray(ServerPlayer[]::new)) revoke(player,true);
        permits.clear();roundServer=null;epoch=null;
    }

    private static boolean currentPlayer(ServerPlayer player,Permit permit) {
        return player!=null && roundServer!=null && GameManager.server==roundServer
            && player.m_284548_().m_7654_()==roundServer && GameManager.player(player.m_20148_())==player
            && GameManager.data(player)==permit.data;
    }

    private static boolean valid(ServerPlayer player,Permit permit) {
        return epoch!=null && epoch.equals(permit.epoch) && currentPlayer(player,permit)
            && (GameManager.state==GameManager.State.COUNTDOWN || GameManager.state==GameManager.State.RUNNING)
            && permit.data.status==PlayerData.Status.ALIVE && player.m_284548_()==permit.level
            && player.m_6084_() && !player.m_213877_() && player.f_8941_.m_9290_()==GameType.SURVIVAL;
    }

    private static void sendGrant(ServerPlayer player,Permit permit) {
        if(!valid(player,permit) || GameManager.state!=GameManager.State.RUNNING) return;
        permit.sent=true;
        permit.lastSent=player.m_284548_().m_46467_();
        Net.toPlayer(player,"matchMantle","grant/"+permit.token+"/"+permit.serial+"/"+permit.level.m_46472_().m_135782_());
    }

    static void revoke(ServerPlayer player,boolean notify) {
        Permit permit=permits.remove(player);
        if(permit==null) return;
        boolean send=notify && currentPlayer(player,permit) && !player.m_213877_();
        MantleServer.resetMatch(player,permit.token,send);
        MatchPoseServer.revoke(player,permit.token,send);
        if(send && permit.sent) Net.toPlayer(player,"matchMantle","revoke/"+permit.token);
    }

    static void tick(MinecraftServer server) {
        if(roundServer!=server) {
            if(roundServer!=null) endRound();
            return;
        }
        for(ServerPlayer player:permits.keySet().toArray(ServerPlayer[]::new)) {
            Permit permit=permits.get(player);
            if(permit==null) continue;
            if(!valid(player,permit)) {revoke(player,true);continue;}
            if(GameManager.state==GameManager.State.RUNNING && !permit.acknowledged) {
                long now=player.m_284548_().m_46467_();
                if(!permit.sent || now<permit.lastSent || now-permit.lastSent>=20) sendGrant(player,permit);
            }
        }
    }

    static boolean participant(ServerPlayer player) {
        return player!=null && GameManager.active() && GameManager.data(player)!=null;
    }

    static boolean allowed(ServerPlayer player,String token) {
        Permit permit=permits.get(player);
        if(permit==null) return false;
        if(!valid(player,permit)) {revoke(player,true);return false;}
        return GameManager.state==GameManager.State.RUNNING && permit.acknowledged && permit.token.equals(token);
    }

    static boolean receive(ServerPlayer player,String type,String message) {
        if(!"matchMantle".equals(type)) return false;
        if(player==null || message==null || message.length()>80) return true;
        Permit permit=permits.get(player);
        if(permit==null) return true;
        if(!valid(player,permit)) {revoke(player,true);return true;}
        if(GameManager.state!=GameManager.State.RUNNING) return true;
        if("sync".equals(message)) {
            long now=player.m_284548_().m_46467_();
            if(!permit.sent || now<permit.lastSent || now-permit.lastSent>=20) sendGrant(player,permit);
            return true;
        }
        if(!permit.sent) return true;
        String[] parts=message.split("/",-1);
        if(parts.length==2 && parts[0].equals("ack") && permit.token.equals(parts[1])) {
            permit.acknowledged=true;
            Net.toPlayer(player,"matchMantle","ready/"+permit.token);
        } else if(parts.length==3 && parts[0].equals("pose") && allowed(player,parts[1])) {
            MatchPoseServer.receive(player,permit.token,parts[2]);
        } else if(parts.length==3 && parts[0].equals("edge") && allowed(player,parts[1])) {
            switch(parts[2]) {
                case "jump", "release", "ledge", "cancel" -> MantleServer.receiveMatch(player,parts[2],permit.token);
                default -> { }
            }
        }
        return true;
    }
}
