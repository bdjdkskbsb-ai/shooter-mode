package dev.shootermode.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Graphite chrome for ordinary pause, guide, setup and conversation screens only. */
final class MenuInk {
    static final int PAPER=AdminInk.PAPER, QUIET=0xffb7bac0, INK=AdminInk.INK;
    static final int PANEL=AdminInk.PANEL, CONTROL=AdminInk.CONTROL, LINE=AdminInk.LINE;
    static final int SELECTED=AdminInk.SELECTED, STRONG=AdminInk.STRONG;
    static final int ALERT=0xfff0998b;
    private MenuInk() {}

    static void dim(GuiGraphics g) {
        // Preserve the existing translucent world backdrop rather than replace it with a new screen.
        g.m_280024_(0,0,g.m_280182_(),g.m_280206_(),0x92101113,0xc10b0c0e);
    }

    static void panel(GuiGraphics g,int x,int y,int w,int h,int fill,int edge) {
        AdminInk.panel(g,x,y,w,h,fill,edge);
    }

    static void rect(GuiGraphics g,int x,int y,int w,int h,int color) {
        AdminInk.rect(g,x,y,w,h,color);
    }

    static void column(GuiGraphics g,int x,int y,int w,int h,boolean lead) {
        panel(g,x,y,w,h,PANEL,LINE);
    }

    static void label(GuiGraphics g,Font font,String s,int x,int y,int max,int color) {
        FieldInk.text(g,s,x,y+.45f,max,color);
    }

    static void action(GuiGraphics g,int x,int y,int w,int h,String title,
                       boolean active,boolean hot,boolean selected,boolean primary) {
        int bg=!active?PANEL:primary?(hot?0xffd0d2d5:PAPER):hot?AdminInk.HOVER:selected?SELECTED:CONTROL;
        int fg=!active?AdminInk.MUTED:primary?INK:selected||hot?PAPER:QUIET;
        int edge=!active?LINE:primary?PAPER:hot||selected?STRONG:LINE;
        panel(g,x,y,w,h,bg,edge);
        if(active && selected && !primary)rect(g,x+2,y+3,1,h-6,PAPER);
        float cap=Math.min(7.5f,h-5),max=w-(w<28?3:8);
        if(FieldInk.width(title,cap,true)>max)
            cap=Math.max(5.9f,Math.min(cap,cap*max/FieldInk.width(title,cap,true)));
        FieldInk.center(g,title,x+w/2f,y+(h-cap)/2f-.35f,max,cap,fg,true);
    }

    static Button button(int x,int y,int w,int h,String title,boolean selected,boolean primary,Runnable action) {
        return new Button(x,y,w,h,Component.m_237113_(title),button->action.run(),supplier->supplier.get()) {
            @Override public void m_87963_(GuiGraphics g,int mx,int my,float delta) {
                MenuInk.action(g,this.m_252754_(),this.m_252907_(),this.m_5711_(),this.m_93694_(),
                    this.m_6035_().getString(),this.f_93623_,this.m_198029_(),selected,primary);
            }
        };
    }

    static void wrap(GuiGraphics g,String s,int x,int y,int max,int h) {
        // Setup notes are the existing fixed plain text. Keep the prior wrapping/line spacing.
        int used=0;
        String line="";
        for(String word:s.split(" ")){
            String next=line.isEmpty()?word:line+" "+word;
            if(FieldInk.width(next,6.75f,false)>max && !line.isEmpty()){
                if(used+8>h)return;
                FieldInk.text(g,line,x,y+used,max,QUIET);
                line=word;
                used+=11;
            }else line=next;
        }
        if(used+8<=h)FieldInk.text(g,line,x,y+used,max,QUIET);
    }

    static void hint(GuiGraphics g,int x,int y,int w,String key,String text) {
        int kw=Math.min(w,(int)Math.ceil(FieldInk.width(key,6,true))+9);
        panel(g,x,y,kw,12,CONTROL,LINE);
        FieldInk.center(g,key,x+kw/2f,y+3,kw-3,6,PAPER,true);
        FieldInk.type(g,text,x+kw+5,y+2.5f,w-kw-5,6.5f,QUIET,false);
    }
}
