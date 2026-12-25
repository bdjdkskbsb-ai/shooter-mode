package dev.shootermode.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Owning-client presentation of acknowledged ordinary match pose only. */
final class MatchPoseClient {
    private static LocalPlayer owner;
    private static boolean forced,chord,wasReady;
    private static int standRetry,wait;
    private MatchPoseClient() {}

    static boolean owned(LocalPlayer player) {
        return forced && player!=null && owner==player && player.getForcedPose()==Pose.SWIMMING;
    }
    private static void release() {
        if(owned(owner)) owner.setForcedPose(null);
        forced=false;standRetry=0;wait=0;
    }
    static void clear() {release();owner=null;chord=false;wasReady=false;}

    static void receive(Minecraft mc,String result) {
        if(!MatchMantleClient.hasGrant(mc) || mc.f_91074_==null) return;
        if(owner!=mc.f_91074_) {clear();owner=mc.f_91074_;}
        switch(result) {
            case "up" -> release();
            case "cooldown" -> standRetry=0;
            case "blocked" -> {
                standRetry=0;owner.m_5661_(Component.m_237115_("gui.shootermode.cannot_stand"),true);
            }
            case "down" -> {
                if(MatchMantleClient.poseConfirmed(mc) && owner.m_6084_() && owner.m_20202_()==null && !owner.m_20069_() && !owner.m_20077_()
                    && (owner.getForcedPose()==null || owned(owner))) {
                    forced=true;wait=65;owner.setForcedPose(Pose.SWIMMING);owner.m_20124_(Pose.SWIMMING);
                }
            }
            default -> { }
        }
    }
    private static boolean unambiguousProneMapping(Minecraft mc) {
        KeyMapping prone=FieldMovementKeys.PRONE;
        if(!prone.isConflictContextAndModifierActive()) return false;
        for(KeyMapping mapping:mc.f_91066_.f_92059_) {
            if(mapping!=prone && mapping.isConflictContextAndModifierActive()
                && SurvivalControls.same(prone,mapping)) return false;
        }
        return true;
    }

    static void tick(Minecraft mc,boolean pressed) {
        if(owner!=mc.f_91074_) {clear();owner=mc.f_91074_;}
        if(forced && (!owned(owner) || --wait<=0)) release();
        boolean ready=MatchMantleClient.poseReady(mc);
        boolean nowChord=mc.f_91066_.f_92085_.m_90857_() && mc.f_91066_.f_92091_.m_90857_();
        boolean fresh=nowChord && !chord && wasReady;
        chord=nowChord;
        if(!ready) {wasReady=false;standRetry=0;return;}
        boolean acceptPress=wasReady && pressed;
        wasReady=true;
        if(!nowChord || !owned(owner)) standRetry=0;
        if(acceptPress && unambiguousProneMapping(mc)) {
            standRetry=0;
            MatchMantleClient.pose(mc,owned(owner)?"up":"down");
        } else if(owned(owner) && nowChord) {
            if(fresh) {standRetry=7;MatchMantleClient.pose(mc,"up");}
            else if(standRetry>0 && --standRetry==0) MatchMantleClient.pose(mc,"up");
        }
    }
    static void adjust(LocalPlayer p,Input input) {
        if(!owned(p) || p.m_20202_()!=null || p.m_20069_() || p.m_20077_()) return;
        float nativeScale=Math.max(.3F,Math.min(1F,.3F+EnchantmentHelper.m_220302_(p)));
        float scale=.23F/(p.m_108635_()?nativeScale:1F);
        input.f_108566_*=scale;input.f_108567_*=scale;
        input.f_108572_=false;p.m_6858_(false);
    }
}
