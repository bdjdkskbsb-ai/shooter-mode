package dev.shootermode.client;

import net.minecraft.client.gui.GuiGraphics;

/** Visual-only shared team scoreboard: no match state, messages, or visibility decisions. */
final class TeamScoreHud {
    static final int TOP=5, HEIGHT=25, GAP=4;
    private static final int EDGE_TOP=10,EDGE_HEIGHT=14,EDGE_MARGIN=8,RESERVED_EDGE_MARGIN=98;
    private static final float EDGE_SCORE=7.2f, EDGE_PHASE=4.8f, EDGE_CLOCK=6.5f;
    private static final float NAME=6.9f, ALIVE=5.8f, SCORE=9.4f, LABEL=5.7f, CLOCK=9f;
    private TeamScoreHud() {}

    record Layout(int x,int width,int side,int center,int scoreWidth,int nameWidth) {}

    static Layout plan(int screen,int existingMax,int text,int score,int middle) {
        int available=Math.max(1,screen-16);
        // Prefer a compact proportion; actual measured labels win over an arbitrary percentage.
        int max=Math.max(1,Math.min(available,existingMax));
        int scoreWidth=Math.max(19,score+4);
        int middleWidth=Math.max(48,middle+12);
        int sideMinimum=Math.max(57,text+scoreWidth+12);
        int minimum=2*sideMinimum+middleWidth+2*GAP;
        // Never extend beyond the existing board envelope: neighbouring HUD
        // geometry remains untouched, even for unusually long configured names.
        int width=Math.max(1,Math.min(max,Math.max(Math.round(screen*.60f),minimum)));
        int center=minimum<=width?middleWidth:Math.min(middleWidth,Math.max(1,width/3));
        int side=Math.max(1,(width-center-2*GAP)/2);
        center=Math.max(1,width-2*side-2*GAP);
        scoreWidth=Math.max(1,Math.min(scoreWidth,Math.max(1,side-13)));
        int nameWidth=Math.max(1,side-scoreWidth-12);
        return new Layout((screen-width)/2,width,side,center,scoreWidth,nameWidth);
    }

    private static int measured(String value,float cap,boolean bold) {
        return (int)Math.ceil(FieldInk.width(value,cap,bold));
    }

    static void draw(GuiGraphics g,int screen,int existingMax,String leftName,String rightName,
                     int leftScore,int rightScore,int leftAlive,int rightAlive,
                     String label,String clock,int leftColor,int rightColor,boolean compass,boolean reserveLeft) {
        if (compass && edges(g,screen,leftScore,rightScore,label,clock,leftColor,rightColor,reserveLeft)) return;
        String la="В строю  "+leftAlive,ra="В строю  "+rightAlive;
        String ls=Integer.toString(leftScore),rs=Integer.toString(rightScore);
        int text=Math.max(Math.max(measured(leftName,NAME,true),measured(rightName,NAME,true)),
            Math.max(measured(la,ALIVE,false),measured(ra,ALIVE,false)));
        int score=Math.max(measured(ls,SCORE,true),measured(rs,SCORE,true));
        int middle=Math.max(measured(label,LABEL,true),measured(clock,CLOCK,true));
        Layout a=plan(screen,existingMax,text,score,middle);
        int x=a.x(),right=x+a.width()-a.side(),cx=x+a.side()+GAP;
        // Preserve the old lower edge (30) so the separate status and other
        // existing match overlays do not move. Only compress the ordinary top card.
        int top=compass?10:TOP,height=compass?20:HEIGHT;
        team(g,x,a,leftName,la,ls,leftColor,true,compass,top,height);
        team(g,right,a,rightName,ra,rs,rightColor,false,compass,top,height);
        HudInk.card(g,cx,top,a.center(),height);
        float mid=cx+a.center()/2f;
        centered(g,label,mid,top+(compass?2:3),a.center()-8,LABEL,HudInk.SECONDARY,true);
        centered(g,clock,mid,top+(compass?9:12),a.center()-8,CLOCK,HudInk.PAPER,true);
    }

    record EdgeLayout(int left,int right,int width) {}

    /** Keep both score cards equally inset if the existing left-side panel occupies the edge. */
    static EdgeLayout edgePlan(int screen,int scoreWidth,boolean reserveLeft) {
        int inset=reserveLeft?RESERVED_EDGE_MARGIN:EDGE_MARGIN;
        int compassLeft=screen/2-FieldCompass.span(screen)/2;
        int available=compassLeft-inset-5;
        if(available<30) return null;
        int w=Math.min(Math.min(52,available),Math.max(30,scoreWidth+14));
        return new EdgeLayout(inset,screen-inset-w,w);
    }

    private static boolean edges(GuiGraphics g,int screen,int leftScore,int rightScore,String label,String clock,
                                 int leftColor,int rightColor,boolean reserveLeft) {
        String ls=Integer.toString(leftScore),rs=Integer.toString(rightScore);
        int scoreWidth=Math.max(measured(ls,EDGE_SCORE,true),measured(rs,EDGE_SCORE,true));
        EdgeLayout a=edgePlan(screen,scoreWidth,reserveLeft);
        if(a==null) return false;
        edgeTeam(g,a.left(),a.width(),ls,leftColor,true);
        edgeTeam(g,a.right(),a.width(),rs,rightColor,false);
        // Text only: preserve the phase and exact clock, without a third bulky card.
        int mid=screen/2, max=Math.max(1,FieldCompass.span(screen)-8);
        boolean countdown="ДО СТАРТА".equals(label);
        if(countdown) {
            centered(g,label,mid+.4f,10.4f,max,EDGE_PHASE,0xd0101215,true);
            centered(g,label,mid,10,max,EDGE_PHASE,HudInk.SECONDARY,true);
        }
        float clockY=countdown?16:10;
        centered(g,clock,mid+.4f,clockY+.4f,max,EDGE_CLOCK,0xd0101215,true);
        centered(g,clock,mid,clockY,max,EDGE_CLOCK,HudInk.PAPER,true);
        return true;
    }

    private static void edgeTeam(GuiGraphics g,int x,int w,String score,int color,boolean left) {
        HudInk.card(g,x,EDGE_TOP,w,EDGE_HEIGHT);
        HudInk.accent(g,left?x+3:x+w-5,EDGE_TOP+3,EDGE_HEIGHT-6,color);
        int contentX=left?x+8:x+4, contentW=w-12;
        centered(g,score,contentX+contentW/2f,EDGE_TOP+(EDGE_HEIGHT-EDGE_SCORE)/2f,contentW,EDGE_SCORE,color,true);
    }

    private static void team(GuiGraphics g,int x,Layout a,String name,String alive,String score,int color,boolean left,boolean compass,int top,int height) {
        int w=a.side(),nw=a.nameWidth(),sw=a.scoreWidth();
        HudInk.card(g,x,top,w,height);
        HudInk.accent(g,left?x+2:x+w-4,top+4,height-8,color);
        int textX=left?x+7:x+sw+5;
        float scoreX=left?x+w-5-sw/2f:x+5+sw/2f;
        fitted(g,name,textX,top+(compass?2:3),nw,NAME,HudInk.PAPER,true);
        fitted(g,alive,textX,top+(compass?11:13),nw,ALIVE,HudInk.SECONDARY,false);
        centered(g,score,scoreX,top+(compass?5:8),sw,SCORE,color,true);
    }

    static void compact(GuiGraphics g,int x,int y,int w,String value) {
        HudInk.card(g,x,y,w,14);
        centered(g,value,x+w/2f,y+3,w-6,7.4f,HudInk.PAPER,true);
    }

    static void status(GuiGraphics g,int x,int y,int w,String value,boolean warning) {
        HudInk.card(g,x,y,w,12);
        centered(g,value,x+w/2f,y+2.5f,w-6,6.25f,warning?HudInk.WARNING:HudInk.PAPER,false);
    }

    private static float fit(String value,int max,float cap,boolean bold) {
        return Math.max(4.5f,Math.min(cap,cap*Math.max(1,max)/Math.max(1,FieldInk.width(value,cap,bold))));
    }

    private static void fitted(GuiGraphics g,String value,int x,float y,int max,float cap,int color,boolean bold) {
        float size=fit(value,max,cap,bold);
        FieldInk.type(g,value,x,y+(cap-size)/2,Math.max(1,max),size,color,bold);
    }

    private static void centered(GuiGraphics g,String value,float mid,float y,int max,float cap,int color,boolean bold) {
        float size=fit(value,max,cap,bold);
        FieldInk.center(g,value,mid,y+(cap-size)/2,Math.max(1,max),size,color,bold);
    }
}
