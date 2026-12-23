package dev.shootermode.survival.device.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.network.chat.Component;
/** Shared screen-only device chrome; existing native controls retain their bounds and state. */
final class DeviceSkin {
    static final int INK=0xffeeeeef;
    static final int MUTED=0xffb6b9bf;
    static final int AMBER=INK;
    static final int ICE=0xffd0d2d6;
    static final int EDGE=0xff4b4d51;
    static final int WELL=0xff151618;
    static final int CONTROL=0xff232528;
    static final int SELECTED=0xff393c40;
    static final int TRACK=0xff505359;

    private DeviceSkin() {}

    private static void rect(GuiGraphics g,int x,int y,int w,int h,int color) {
        if(w>0 && h>0)g.m_280509_(x,y,x+w,y+h,color);
    }

    // Same crisp, small logical-radius geometry as the graphite admin and inventory cards.
    private static void round(GuiGraphics g,int x,int y,int w,int h,int radius,int color) {
        if(w<1 || h<1)return;
        int r=Math.max(0,Math.min(radius,Math.min(w,h)/2));
        if(r==0){rect(g,x,y,w,h,color);return;}
        rect(g,x,y+r,w,h-2*r,color);
        for(int i=0;i<r;i++){
            int inset=(int)Math.ceil(r-Math.sqrt(Math.max(0d,r*(double)r-(r-i-.5)*(r-i-.5))));
            rect(g,x+inset,y+i,w-2*inset,1,color);
            rect(g,x+inset,y+h-1-i,w-2*inset,1,color);
        }
    }

    static void card(GuiGraphics g,int x,int y,int w,int h,int fill,int edge,int radius) {
        round(g,x,y,w,h,radius,edge);
        if(w>2 && h>2)round(g,x+1,y+1,w-2,h-2,Math.max(0,radius-1),fill);
    }

    static void panel(GuiGraphics g,int i,int j,int k,int l,boolean radio) {
        if(k<=0 || l<=0)return;
        round(g,i-3,j-1,k+6,l+4,7,0xa0000000);
        card(g,i,j,k,l,0xff101113,EDGE,6);
        if(k>=20 && l>=20){
            rect(g,i+6,j+5,4,1,0xff777b81);
            rect(g,i+k-10,j+5,4,1,0xff777b81);
            rect(g,i+6,j+l-6,4,1,0xff777b81);
            rect(g,i+k-10,j+l-6,4,1,0xff777b81);
        }
    }

    static void well(GuiGraphics g,int i,int j,int k,int l,boolean radio) {
        if(k<=0 || l<=0)return;
        card(g,i-1,j-1,k+2,l+2,WELL,EDGE,3);
    }

    static void topRail(GuiGraphics g,int i,int j,int k,boolean radio) {
        if(k<=0)return;
        card(g,i,j,k,15,CONTROL,EDGE,4);
        rect(g,i+2,j+4,1,7,0xffd0d2d6);
    }

    static Button tab(Component component, OnPress onPress, int i, int j, int k, int l) {
        return new DeviceSkin.Key(component, onPress, i, j, k, l, true);
    }

    static Button key(Component component, OnPress onPress, int i, int j, int k, int l) {
        return new DeviceSkin.Key(component, onPress, i, j, k, l, false);
    }

    private static final class Key extends Button {
        private final boolean tab;

        private Key(Component component, OnPress onPress, int i, int j, int k, int l, boolean bl) {
            super(i, j, k, l, component, onPress, f_252438_);
            this.tab = bl;
        }

        @Override
        protected void m_87963_(GuiGraphics guiGraphics, int n, int o, float f) {
            int i = this.m_252754_();
            int j = this.m_252907_();
            int k = this.m_5711_();
            int l = this.m_93694_();
            boolean bl = this.tab && !this.f_93623_;
            boolean bl1 = this.f_93623_ && this.m_198029_();
            int fill=bl?INK:bl1?SELECTED:CONTROL;
            int edge=bl?INK:bl1?0xff84888f:EDGE;
            int text=bl?0xff101113:this.f_93623_?INK:0xff85888d;
            card(guiGraphics,i,j,k,l,fill,edge,Math.min(4,l/3));
            if(this.tab){
                rect(guiGraphics,i+3,j+(l-4)/2,2,4,bl?0xff101113:0xff8b8e94);
            }

            Font font = Minecraft.m_91087_().f_91062_;
            String string = font.m_92834_(this.m_6035_().getString(), Math.max(0, k - (this.tab ? 12 : 5)));
            int m = this.tab ? i + 8 : i + (k - font.m_92895_(string)) / 2;
            guiGraphics.m_280056_(font, string, m, j + (l - 9) / 2 + 1, text, false);
        }
    }
}
