package dev.shootermode.client;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import static dev.shootermode.client.FieldAtlas.*;
import static dev.shootermode.client.FieldInk.*;

/** The status panel only consumes live player values. Weapon optics and ammo belong to their mod. */
final class FieldVitals {
    private static final int[] GLYPHS={HEALTH,ARMOUR,RATION};
    private FieldVitals() {}

    private static int scaled(float fraction, int max) {
        return Float.isFinite(fraction)?Math.round(Math.min(1,Math.max(0,fraction))*max):0;
    }

    private static void gauge(GuiGraphics g, int x, int y, int w, int h, float ratio, int color) {
        HudInk.gauge(g,x,y,w,h,scaled(ratio,w),color);
    }

    static boolean replaces(Minecraft mc, int w, int h) {
        return mc.f_91080_==null && !mc.f_91066_.f_92062_ && FieldDisplay.panelWidth(w,h)>0 &&
            (!ClientState.inMatch() || !"ENDING".equals(ClientState.str("st")));
    }

    static void draw(Minecraft mc, GuiGraphics g, FieldDisplay.Layout layout, boolean wheel) {
        LocalPlayer p=mc.f_91074_;
        FieldDisplay.Box box=layout.status();
        int w=g.m_280182_(), h=g.m_280206_();
        if (!wheel && !mc.f_91066_.f_92063_ && mc.f_91066_.m_92176_().m_90612_() &&
            !p.m_20159_() && !p.m_6039_() && !FieldHud.superbWarfareGun(p.m_21205_()) &&
            !FieldHud.superbWarfareGun(p.m_21206_())) {
            int x=w/2, y=h/2;
            rect(g,x-1,y-1,3,3,0x80515947);
            rect(g,x,y,1,1,0xfffcf9dd);
            rect(g,x-5,y,2,1,0xbbebedda);
            rect(g,x+4,y,2,1,0xbbebedda);
        }
        if (box.h()>0 && (!wheel || !box.overlaps(FieldDisplay.wheel(mc,w,h)))) status(g,p,box,layout.stacked());
        effects(g,p,w,h,layout);
    }

    private static void status(GuiGraphics g, LocalPlayer p, FieldDisplay.Box b, boolean stacked) {
        int x=b.x(), y=b.y(), w=b.w(), h=b.h();
        float hp=p.m_21223_(), max=Math.max(1,p.m_21233_()), shield=p.m_6103_();
        int armour=p.m_21230_(), food=p.m_36324_().m_38702_();
        String life=String.valueOf(Math.max(0,(int)Math.ceil(hp)));
        if (shield>0) life+="+"+(int)Math.ceil(shield);
        boolean low=hp/max<=.3f;

        // The layout reservation stays unchanged so the contextual screens and other overlays
        // retain their collision/visibility behaviour. Only this status block is painted smaller.
        int actualWidth=Math.min(Math.max(42,Math.min(88,g.m_280182_()/5)),w);
        if(h>=30 && actualWidth>=42) {
            int lx=x+1, right=lx+actualWidth-2;
            int rowHeight=Math.min(10,(h-3)/3);
            int top=y+h-3-3*rowHeight;
            for(int i=0;i<3;i++) {
                int ly=top+i*rowHeight;
                int ink=i==0?(low?HudInk.WARNING:HudInk.PAPER):i==1?HudInk.PROTECT:food<=6?HudInk.WARNING:HudInk.RATION;
                float pct=i==0?hp/max:i==1?armour/20f:food/20f;
                String number=i==0?life:Integer.toString(i==1?armour:food);
                String label=net.minecraft.network.chat.Component.m_237115_("gui.shootermode.hud.vital."+(i==0?"health":i==1?"armour":"food")).getString();
                // Separate, subdued strips with restrained numbers and very thin square-ended gauges.
                // No silhouette or new metrics are inferred. Critical color and shield stripe remain.
                rect(g,lx,ly,actualWidth-2,rowHeight-2,0xc0101215);
                icon(g,GLYPHS[i],lx+1,ly,7,ink);
                int valueSpace=actualWidth>=65?27:actualWidth-12;
                float cap=Math.min(6.3f,6.3f*valueSpace/Math.max(1f,width(number,6.3f,true)));
                int labelSpace=actualWidth-valueSpace-14;
                if(labelSpace>=18) type(g,label,lx+10,ly+.5f,labelSpace,5.7f,HudInk.SECONDARY,false);
                right(g,number,right-1,ly+.5f,valueSpace,Math.max(4.5f,cap),HudInk.PAPER,true);
                statusGauge(g,lx+1,ly+rowHeight-2,actualWidth-4,1,pct,ink);
                if(i==0 && shield>0) rect(g,lx+1,ly+rowHeight-3,scaled(shield/max,actualWidth-4),1,HudInk.SECONDARY);
            }
            // Preserve the existing experience progress; it is not a stamina gauge.
            statusGauge(g,lx+1,y+h-2,actualWidth-4,1,p.f_36080_,HudInk.SECONDARY);
            return;
        }
        // Previously supported very short collision-fallback region: preserve values and
        // existing compact geometry, but remove the heavy enclosing panel.
        int step=stacked?0:(w-9)/3;
        int column=stacked?w-10:step-4;
        for (int i=0;i<3;i++) {
            int lx=x+6+i*step, ly=y+(stacked?3+15*i:5);
            int ink=i==0?(low?HudInk.WARNING:HudInk.PAPER):i==1?HudInk.PROTECT:food<=6?HudInk.WARNING:HudInk.RATION;
            float pct=i==0?hp/max:i==1?armour/20f:food/20f;
            String number=i==0?life:Integer.toString(i==1?armour:food);
            boolean small=stacked || column<33 || h<32;
            int symbol=small?9:13;
            if (h<18) {
                type(g,number,lx,y+1,column,6,ink,true);
                continue;
            }
            icon(g,GLYPHS[i],lx-1,ly,symbol,ink);
            int space=column-symbol;
            float cap=small?6.6f:9.2f;
            if (width(number,cap,true)>space) cap=Math.max(5.1f,space*cap/width(number,cap,true));
            if (small && !stacked && h>=31 && width(number,6.6f,true)>space) {
                type(g,number,lx,ly+10,column,6.1f,HudInk.PAPER,true);
            } else {
                type(g,number,lx+symbol,ly+(symbol-cap)/2,space,cap,HudInk.PAPER,true);
            }
            int line=stacked?ly+11:y+Math.min(23,h-6);
            statusGauge(g,lx,line,column,2,pct,ink);
            if (i==0 && shield>0) rect(g,lx,line-2,scaled(shield/max,column),1,HudInk.SECONDARY);
        }
        if (h>=24) statusGauge(g,x+6,y+h-4,w-11,1,p.f_36080_,HudInk.SECONDARY);
    }

    private static void statusGauge(GuiGraphics g,int x,int y,int w,int h,float ratio,int ink) {
        rect(g,x,y,w,h,0x90484b51);
        rect(g,x,y,scaled(ratio,w),h,ink);
    }

    private static void effects(GuiGraphics g, LocalPlayer p, int w, int h, FieldDisplay.Layout layout) {
        int right=w-7;
        boolean match=ClientState.inMatch();
        int y=match?("capture".equals(ClientState.str("mode"))?116:77):7;
        int bottom=h-68;
        if (layout.nativePanel().w()>0) bottom=Math.min(bottom,layout.nativePanel().y()-2);
        if (p.m_5842_() || p.m_20146_()<p.m_6062_()) {
            int airY=Math.min(y,Math.max(1,bottom-17));
            float fraction=p.m_20146_()/(float)Math.max(1,p.m_6062_());
            int ink=fraction<.25f?HudInk.WARNING:HudInk.PROTECT;
            HudInk.card(g,right-82,airY,82,16);
            icon(g,AIR,right-80,airY+2,12,ink);
            gauge(g,right-64,airY+6,59,4,fraction,ink);
            y=airY+18;
        }
        if (p.m_21220_().isEmpty()) return;
        var shown=new ArrayList<MobEffectInstance>();
        for (var effect:p.m_21220_()) if (effect.m_19575_()) shown.add(effect);
        shown.sort(Comparator.comparingInt(e->e.m_19544_().m_19483_()==MobEffectCategory.HARMFUL?0:1));
        int rows=Math.max(1,Math.min(5,(bottom-y)/15));
        int width=Math.min(113,w/2-10);
        for (int i=0;i<Math.min(rows,shown.size());i++,y+=15) {
            var effect=shown.get(i);
            boolean bad=effect.m_19544_().m_19483_()==MobEffectCategory.HARMFUL;
            String name=effect.m_19544_().m_19482_().getString();
            if (effect.m_19564_()>0) name+=" "+(effect.m_19564_()+1);
            int ticks=effect.m_19557_(), seconds=Math.max(0,(ticks+19)/20);
            String duration=ticks<0?"—":seconds>=60?seconds/60+" м":seconds+" с";
            if (i==rows-1 && shown.size()>rows) duration="+"+(shown.size()-rows);
            int color=bad?HudInk.WARNING:HudInk.SUCCESS;
            HudInk.card(g,right-width,y,width,13);
            HudInk.accent(g,right-4,y+3,7,color);
            type(g,name,right-width+4,y+3,width-33,6.4f,HudInk.PAPER,false);
            right(g,duration,right-5,y+3,26,6.4f,color,true);
        }
    }
}
