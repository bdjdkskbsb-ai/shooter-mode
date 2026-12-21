package dev.shootermode.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import static dev.shootermode.client.FieldAtlas.*;

/** GUI-space instruments. One atlas, no AWT, no global font replacement. */
final class FieldInk {
    static final int PAPER = 0xfff0f1e5, QUIET = 0xffb7c1b4, OLIVE = 0xffbdcc94, GOLD = 0xffffbd62;
    static final int INK = 0xff101612, LINE = 0xff495447, ALERT = 0xffff937a, SOFT = 0xff819184;
    static final int TILE = 0xdd101612, PANEL = 0xee18201c, OVER = 0xff36443a;
    private static final RenderType INSTRUMENTS = RenderType.m_110497_(
        ResourceLocation.m_135820_("shootermode:textures/gui/field76.png"));
    private static final short[] GLYPH = new short[65536];
    private static WeakReference<Screen> current = new WeakReference<>(null);
    private static long entered;
    static {
        Arrays.fill(GLYPH, (short)-1);
        for (int i=0; i<CHARS.length(); i++) GLYPH[CHARS.charAt(i)] = (short)i;
    }
    private FieldInk() {}

    static void rect(GuiGraphics g, int x, int y, int w, int h, int c) {
        if (w>0 && h>0) g.m_280509_(x, y, x+w, y+h, c);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h, int c) {
        rect(g,x,y,w,1,c);
        rect(g,x,y+h-1,w,1,c);
        rect(g,x,y+1,1,h-2,c);
        rect(g,x+w-1,y+1,1,h-2,c);
    }

    static void panel(GuiGraphics g, int x, int y, int w, int h, int c, int edge) {
        if (w<3 || h<3) return;
        rect(g,x+1,y+1,w-2,h-2,c);
        frame(g,x,y,w,h,edge);
    }

    static void column(GuiGraphics g, int x, int y, int w, int h, boolean lead) {
        g.m_280024_(x,y,x+w,y+h,lead?0xf0232d25:0xf01e2822,0xef101814);
        contours(g,x+1,y+1,w-2,Math.min(66,h-2),0x40809778);
        frame(g,x,y,w,h,0x98515f50);
        rect(g,x+1,y,Math.round((lead?52:32)*enter()),1,lead?GOLD:OLIVE);
    }

    static void dim(GuiGraphics g) {
        g.m_280024_(0,0,g.m_280182_(),g.m_280206_(),0x92101512,0xc1070e0b);
    }

    static float enter() {
        Screen s=Minecraft.m_91087_().f_91080_;
        long now=System.nanoTime();
        if (current.get()!=s) { current=new WeakReference<>(s); entered=now; }
        float t=Math.max(0,1-(now-entered)/190000000f);
        return 1-t*t*t;
    }

    private static void vertex(VertexConsumer v, Matrix4f m, float x, float y, float u, float w, int c) {
        v.m_252986_(m,x,y,0).m_193479_(c).m_7421_(u/2048f,w/2048f).m_85969_(0xf000f0).m_5752_();
    }

    private static void image(GuiGraphics g, float x, float y, float w, float h,
                              float u, float v, float a, float b, int color) {
        if (w<=0 || h<=0 || (color>>>24)==0) return;
        Matrix4f m=g.m_280168_().m_85850_().m_252922_();
        VertexConsumer out=g.m_280091_().m_6299_(INSTRUMENTS);
        vertex(out,m,x,y,u,v,color);
        vertex(out,m,x,y+h,u,v+b,color);
        vertex(out,m,x+w,y+h,u+a,v+b,color);
        vertex(out,m,x+w,y,u+a,v,color);
    }

    static void contours(GuiGraphics g, int x, int y, int w, int h, int color) {
        image(g,x,y,w,h,0,1616,1536,384,color);
    }

    static void icon(GuiGraphics g, int icon, float x, float y, float size, int color) {
        image(g,x,y,size,size,icon*64,1536,64,64,color);
    }

    private static String plain(String s) {
        if (s==null) return "";
        if (s.indexOf('§')>=0) s=ChatFormatting.m_126649_(s);
        return s.replace('\u00a0',' ').replace('\n',' ').replace('\t',' ');
    }

    private static float advance(int id, float scale) { return ADVANCE[id]*scale/64f; }

    static float width(String raw, float cap, boolean bold) {
        String s=plain(raw);
        float scale=cap/34f, sum=0;
        int base=bold?CHARS.length():0;
        for (int i=0;i<s.length();i++) {
            int id=GLYPH[s.charAt(i)];
            if (id<0) return Minecraft.m_91087_().f_91062_.m_92895_(s);
            sum+=advance(base+id,scale);
        }
        return sum;
    }

    static void text(GuiGraphics g, String s, float x, float y, float max, int color) {
        type(g,s,x,y,max,6.75f,color,false);
    }
    static void head(GuiGraphics g, String s, float x, float y, float max, int color) {
        type(g,s,x,y,max,7.5f,color,true);
    }
    static void right(GuiGraphics g, String s, float right, float y, float max, float cap, int c, boolean bold) {
        type(g,s,right-Math.min(max,width(s,cap,bold)),y,max,cap,c,bold);
    }
    static void center(GuiGraphics g, String s, float mid, float y, float max, float cap, int c, boolean bold) {
        type(g,s,mid-Math.min(max,width(s,cap,bold))/2,y,max,cap,c,bold);
    }

    static void type(GuiGraphics g, String raw, float x, float y, float max, float cap, int color, boolean bold) {
        String s=plain(raw);
        if (max<1 || s.isEmpty()) return;
        float scale=cap/34f, remaining=max;
        int base=bold?CHARS.length():0;
        // A modded name in another script falls back as a whole to the user's language font.
        for (int i=0;i<s.length();i++) {
            if (GLYPH[s.charAt(i)]<0) {
                Font f=Minecraft.m_91087_().f_91062_;
                g.m_280056_(f,f.m_92834_(s,(int)max),Math.round(x),Math.round(y),color,false);
                return;
            }
        }
        int ell=base+GLYPH['…'];
        boolean clip=width(s,cap,bold)>max+.05f;
        for (int i=0;i<s.length();i++) {
            int id=base+GLYPH[s.charAt(i)];
            float adv=advance(id,scale);
            boolean last=clip && adv+advance(ell,scale)>remaining;
            if (last) {
                id=ell;
                if (advance(id,scale)>remaining+.05f) return;
            }
            if (s.charAt(i)!=' ' || last)
                image(g,x-6*scale,y-12*scale,64*scale,64*scale,(id%32)*64,(id/32)*64,64,64,color);
            if (last) break;
            x+=adv;
            remaining-=adv;
        }
    }

    static void wrap(GuiGraphics g, String s, int x, int y, int max, int h) {
        int used=0;
        String line="";
        for (String word:plain(s).split(" ")) {
            String next=line.isEmpty()?word:line+" "+word;
            if (width(next,6.75f,false)>max && !line.isEmpty()) {
                if (used+8>h) return;
                text(g,line,x,y+used,max,QUIET);
                line=word;
                used+=11;
            } else line=next;
        }
        if (used+8<=h) text(g,line,x,y+used,max,QUIET);
    }

    static void action(GuiGraphics g, int x, int y, int w, int h, String title,
                       boolean active, boolean hot, boolean selected, boolean primary) {
        int bg=!active?0xdf161d19:primary?(hot?0xffffd08b:GOLD):hot?0xff414f40:selected?0xff344334:0xf3242e27;
        int fg=!active?SOFT:primary?INK:selected?GOLD:PAPER;
        panel(g,x,y,w,h,bg,!active?0xff364137:hot||primary?GOLD:selected?OLIVE:LINE);
        if (active && selected && !primary) rect(g,x,y+1,2,h-2,GOLD);
        float cap=Math.min(7.5f,h-5);
        float max=w-(w<28?3:8);
        if (width(title,cap,true)>max) cap=Math.max(5.9f,Math.min(cap,cap*max/width(title,cap,true)));
        center(g,title,x+w/2f,y+(h-cap)/2f-.35f,max,cap,fg,true);
    }

    static void hint(GuiGraphics g, int x, int y, int w, String key, String label) {
        int kw=Math.min(w,(int)Math.ceil(width(key,6,true))+9);
        panel(g,x,y,kw,12,0xe22b362c,0xff4b594b);
        center(g,key,x+kw/2f,y+3,kw-3,6,OLIVE,true);
        type(g,label,x+kw+5,y+2.5f,w-kw-5,6.5f,QUIET,false);
    }
}
