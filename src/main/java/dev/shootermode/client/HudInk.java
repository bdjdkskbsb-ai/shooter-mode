package dev.shootermode.client;

import net.minecraft.client.gui.GuiGraphics;

/** Graphite chrome for live status and notice cards only; no global or addon HUD changes. */
final class HudInk {
    static final int PAPER=AdminInk.PAPER;
    static final int PROTECT=0xffc7c9cd, RATION=0xffb7bac0, SECONDARY=0xffa4a7ac;
    static final int WARNING=0xfff0998b, SUCCESS=0xffa4d5b2;
    static final int TRACK=0xff484b51;
    private static final int CARD=0xe5191a1c, EDGE=0xe04b4d51;

    private HudInk() {}

    static void card(GuiGraphics g,int x,int y,int w,int h) {
        if(w<1 || h<1) return;
        int radius=Math.min(5,Math.min(w,h)/3);
        AdminInk.round(g,x,y,w,h,radius,EDGE);
        if(w>2 && h>2) AdminInk.round(g,x+1,y+1,w-2,h-2,Math.max(0,radius-1),CARD);
    }

    /** Thin, square-ended gauges retain their exact prior footprint and fill amount. */
    static void gauge(GuiGraphics g,int x,int y,int w,int h,int filled,int ink) {
        AdminInk.rect(g,x,y,w,h,TRACK);
        AdminInk.rect(g,x,y,Math.max(0,Math.min(filled,w)),h,ink);
    }

    static void accent(GuiGraphics g,int x,int y,int h,int color) {
        AdminInk.rect(g,x,y,2,h,color);
    }

    static int noticeTone(String tone) {
        return switch(tone) {
            case "success" -> SUCCESS;
            case "warning" -> WARNING;
            default -> PAPER;
        };
    }
}
