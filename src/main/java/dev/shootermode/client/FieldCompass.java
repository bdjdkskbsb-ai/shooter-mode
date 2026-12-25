package dev.shootermode.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/** A purely local heading scale. No world objects, markers, or additional game state. */
final class FieldCompass {
    private static final String[] CARDINAL={"N","NE","E","SE","S","SW","W","NW"};
    private static final int PAPER=0xfff0f0f0, DIM=0xffc2c2c2, SHADOW=0xd0101215, TICK_SHADOW=0x9c101215;
    private static final int WINDOW_DEGREES=90;
    private FieldCompass() {}

    /** Minecraft zero yaw faces south; positive yaw turns west. North is azimuth zero. */
    static double heading(float yaw) {
        double result=(yaw+180.0)%360.0;
        return result<0?result+360.0:result;
    }

    static String label(int degree) {
        int wrapped=Math.floorMod(degree,360);
        return wrapped%45==0?CARDINAL[wrapped/45]:Integer.toString(wrapped);
    }

    static int span(int width) { return Math.min(196,Math.max(66,(int)Math.round(width*.30))); }

    static void draw(Minecraft mc, GuiGraphics g, LocalPlayer p) {
        double bearing=heading(p.m_5675_(mc.m_91296_()));
        if(!Double.isFinite(bearing)) return;
        int width=g.m_280182_(),mid=width/2,range=span(width),left=mid-range/2,right=left+range;
        // If a side notice or status card reaches the central band at small GUI widths,
        // keep the compass above those existing overlays instead of moving either of them.
        boolean leftBusy=FieldNotices.compassMayOverlap(mc,left);
        boolean rightBusy=(p.m_5842_() || p.m_20146_()<p.m_6062_() || !p.m_21220_().isEmpty()) && right>width-120;
        boolean tight=leftBusy || rightBusy;
        drawScale(g,bearing,mid,range,left,right,tight);
    }

    /** Only the ordinary live team-board layout has an agreed free compact strip. */
    static boolean matchPhase(String mode,String phase,String status) {
        return ("tdm".equals(mode)||"capture".equals(mode)) && ("COUNTDOWN".equals(phase)||"RUNNING".equals(phase))
            && "ALIVE".equals(status);
    }

    static boolean matchVisible(Minecraft mc,int width,int height) {
        var p=mc.f_91074_;
        return p!=null && mc.f_91080_==null && !mc.f_91066_.f_92062_
            && mc.m_91288_()==p && ClientState.inMatch()
            && matchPhase(ClientState.str("mode"),ClientState.str("st"),ClientState.status())
            && FieldUiState.enabled(mc) && FieldDisplay.panelWidth(width,height)>0
            && !QuickField.visible(mc) && width-16>=184 && height>=90;
    }

    /** Same local heading scale, in the existing tight layout so the team board fits below. */
    static void drawMatch(Minecraft mc,GuiGraphics g,LocalPlayer p) {
        double bearing=heading(p.m_5675_(mc.m_91296_()));
        if(!Double.isFinite(bearing)) return;
        int width=g.m_280182_(),mid=width/2,range=span(width),left=mid-range/2,right=left+range;
        drawScale(g,bearing,mid,range,left,right,true);
    }

    private static void drawScale(GuiGraphics g,double bearing,int mid,int range,int left,int right,boolean tight) {
        float cap=tight?4f:5.2f, labelY=tight?1.2f:5f;
        int tickY=tight?6:13, baseline=tight?7:17;
        double scale=range/(double)WINDOW_DEGREES;
        int low=(int)Math.floor((bearing-45)/7.5), high=(int)Math.ceil((bearing+45)/7.5);
        for(int tick=low;tick<=high;tick++) {
            double degree=tick*7.5;
            double px=mid+(degree-bearing)*scale;
            if(px<left || px>right) continue;
            int x=(int)Math.round(px);
            boolean cardinal=Math.floorMod(tick,6)==0;
            boolean major=cardinal || Math.floorMod(tick,4)==0;
            // High-contrast fine markings, with a dark one-pixel underlay for bright skies.
            int top=major?tickY:tickY+(tight?0:2);
            FieldInk.rect(g,x+1,top,1,baseline-top,TICK_SHADOW);
            FieldInk.rect(g,x,top,1,baseline-top,major?PAPER:DIM);
            if(major) {
                // Cardinal/intercardinal directions and 30° numeric labels.
                String s=label((int)degree);
                float max=Math.min(23f,(float)(15*scale-1));
                float textCap=Math.min(cap,cap*max/Math.max(1f,FieldInk.width(s,cap,false)));
                if(textCap>=4f) {
                    FieldInk.center(g,s,(float)px+.4f,labelY+.4f,max,textCap,SHADOW,false);
                    FieldInk.center(g,s,(float)px,labelY,max,textCap,PAPER,false);
                }
            }
        }
        if(tight) {
            FieldInk.rect(g,mid-1,6,3,1,PAPER);
        } else {
            // Fixed central down-chevron; only the heading scale moves beneath it.
            for(int i=0;i<3;i++) {
                FieldInk.rect(g,mid-3+i,baseline+2+i,7-2*i,1,SHADOW);
                FieldInk.rect(g,mid-2+i,baseline+2+i,5-2*i,1,PAPER);
            }
        }
    }
}
