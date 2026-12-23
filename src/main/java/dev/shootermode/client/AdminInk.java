package dev.shootermode.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Isolated admin design system; other field interfaces keep their existing palette. */
final class AdminInk {
    static final int BACK=0xff0e0f10, PANEL=0xff151618, CONTROL=0xff1d1e20, HOVER=0xff292b2e,
        SELECTED=0xff26282b, LINE=0xff35373b, STRONG=0xff66696f,
        PAPER=0xffeeeeef, MUTED=0xffa4a7ac, QUIET=0xff757a83, INK=0xff101113, SOFT=0xff63666b;
    private static final int R=5;
    private AdminInk() { }

    static void rect(GuiGraphics g,int x,int y,int w,int h,int color) {
        if(w>0 && h>0)g.m_280509_(x,y,x+w,y+h,color);
    }

    /** Radius is in logical GUI pixels; crisp scanlines are shared by all cards/controls. */
    static void round(GuiGraphics g,int x,int y,int w,int h,int radius,int color) {
        if(w<1||h<1)return;
        int r=Math.max(0,Math.min(radius,Math.min(w,h)/2));
        if(r==0){rect(g,x,y,w,h,color);return;}
        rect(g,x,y+r,w,h-2*r,color);
        for(int i=0;i<r;i++){
            int inset=(int)Math.ceil(r-Math.sqrt(Math.max(0d,r*(double)r-(r-i-.5)*(r-i-.5))));
            rect(g,x+inset,y+i,w-2*inset,1,color);
            rect(g,x+inset,y+h-1-i,w-2*inset,1,color);
        }
    }

    static void panel(GuiGraphics g,int x,int y,int w,int h,int fill,int edge) {
        round(g,x,y,w,h,R,edge);
        if(w>2&&h>2)round(g,x+1,y+1,w-2,h-2,R-1,fill);
    }

    static void background(GuiGraphics g,int w,int h) {
        rect(g,0,0,w,h,BACK);
        // Faint technical grid, not a distracting texture.
        int step=Math.max(20,Math.min(64,w/24));
        for(int yy=8;yy<h;yy+=step)for(int xx=8;xx<w;xx+=step)rect(g,xx,yy,1,1,0xff1e2022);
        for(int xx=9;xx<w-9;xx+=8)rect(g,xx,5,1,xx%4==1?3:2,LINE);
        for(int[] c:new int[][]{{5,5},{w-6,5},{5,h-6},{w-6,h-6}}){
            rect(g,c[0]-3,c[1],7,1,STRONG);
            rect(g,c[0],c[1]-3,1,7,STRONG);
        }
    }

    static void mark(GuiGraphics g,int x,int y,int color) {
        for(int i=0;i<10;i++)for(int k=0;k<3;k++)rect(g,x+k*5+(9-i)/3,y+i,3,1,color);
    }

    static void label(GuiGraphics g,String text,int x,float y,int max,int color) {
        FieldInk.type(g,text,x,y,Math.max(1,max),6.8f,color,false);
    }

    static void head(GuiGraphics g,String text,int x,float y,int max,float cap,int color) {
        FieldInk.type(g,text,x,y,Math.max(1,max),cap,color,true);
    }

    static void fitted(GuiGraphics g,String text,int x,float y,int max,float cap,int color,boolean bold) {
        if(max<1)return;
        float fit=Math.min(cap,cap*max/Math.max(1,FieldInk.width(text,cap,bold)));
        FieldInk.type(g,text,x,y+(cap-Math.max(5.2f,fit))/2,max,Math.max(5.2f,fit),color,bold);
    }

    static void right(GuiGraphics g,String text,int x,float y,int max,int color) {
        FieldInk.right(g,text,x,y,Math.max(1,max),6.4f,color,false);
    }

    static Button button(int x,int y,int w,int h,String label,boolean selected,boolean primary,Runnable action) {
        return button(x,y,w,h,label,label,selected,primary,-1,action);
    }

    static Button cardButton(String accessible,String displayed,int width,boolean primary,Runnable action) {
        return button(0,0,width,18,accessible,displayed,false,primary,-1,action);
    }

    static Button nav(int x,int y,int w,int h,String label,boolean selected,int icon,Runnable action) {
        return button(x,y,w,h,label,label,selected,false,icon,action);
    }

    private static Button button(int x,int y,int w,int h,String label,String displayed,boolean selected,boolean primary,int icon,Runnable action) {
        return new Button(x,y,w,h,Component.m_237113_(label),ignored->action.run(),supplier->supplier.get()) {
            @Override public void m_87963_(GuiGraphics g,int mx,int my,float delta) {
                int px=this.m_252754_(),py=this.m_252907_(),pw=this.m_5711_(),ph=this.m_93694_();
                boolean hot=this.m_198029_()||this.m_93696_();
                int bg=!this.f_93623_?PANEL:primary?(hot?0xffd0d2d5:PAPER):hot?HOVER:selected?SELECTED:CONTROL;
                int fg=!this.f_93623_?SOFT:primary?INK:selected||hot?PAPER:MUTED;
                int border=!this.f_93623_?LINE:hot||selected?STRONG:primary?PAPER:LINE;
                if(icon>=0){
                    if(selected||hot) panel(g,px,py,pw,ph,bg,border);
                    if(selected)rect(g,px,py+3,1,ph-6,PAPER);
                    tinyIcon(g,icon,px+5,py+(ph-8)/2,fg);
                    fitted(g,displayed,px+17,py+(ph-7f)/2,pw-20,7f,fg,selected);
                }else{
                    panel(g,px,py,pw,ph,bg,border);
                    float max=Math.max(1,pw-(pw<26?3:7));
                    float cap=Math.min(7.5f,Math.max(5.2f,ph-5));
                    cap=Math.max(5.2f,Math.min(cap,cap*max/Math.max(1,FieldInk.width(displayed,cap,true))));
                    FieldInk.center(g,displayed,px+pw/2f,py+(ph-cap)/2f,max,cap,fg,true);
                }
            }
        };
    }

    private static void tinyIcon(GuiGraphics g,int i,int x,int y,int color) {
        if(i==1||i==5){
            panel(g,x,y,8,8,BACK,color);rect(g,x+3,y+1,1,6,color);rect(g,x+1,y+3,6,1,color);
        }else if(i==2||i==6){
            for(int j=0;j<4;j++){rect(g,x+3-j,y+j,2,1,color);rect(g,x+3-j,y+7-j,2,1,color);}
            rect(g,x+7,y+3,1,2,color);
        }else{
            panel(g,x,y,8,8,BACK,color);
            rect(g,x+2,y+2,4,1,color);rect(g,x+2,y+5,4,1,color);
        }
    }
}
