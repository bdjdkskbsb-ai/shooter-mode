package dev.shootermode.client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
/** Inventory-only graphite presentation. Never changes the global HUD, PDA or K palette. */
final class InventoryInk {
 static final int PAPER=AdminInk.PAPER,QUIET=AdminInk.MUTED,OLIVE=0xffc7c9cd,GOLD=PAPER;
 static final int INK=AdminInk.INK,LINE=AdminInk.LINE,SOFT=AdminInk.QUIET;
 static final int TILE=0xff131416,FILLED=0xff222426,SELECTED=0xff303337,LOCKED=0xff191b1d;
 static final int CELL_EDGE=0xff565a60;
 static final int PANEL=AdminInk.PANEL,OVER=AdminInk.HOVER;
 static final int ALERT=0xffee8d80,VALID=0xffa4d5b2,VALID_FILL=0x6650a46d,ALERT_FILL=0x70ba5855,SELECT_FILL=0x703e4146;
 private InventoryInk(){}
 static int tone(int c){
   if(c==ALERT||c==VALID||c==VALID_FILL||c==ALERT_FILL||c==SELECT_FILL)return c;
   return switch(c){
      case -19887,-614066 -> PAPER;
      case -1447206,-987416,0xfff0f1e5 -> PAPER;
      case -5918561,-4274505,0xffb7c1b4 -> QUIET;
      case -7549294,-10912441 -> VALID;
      case -31629,-7387837,0xffff937a -> ALERT;
      case -2007972484,0x614d9948 -> VALID_FILL;
      case -1997578416,0x709a3e34 -> ALERT_FILL;
      case -1725160424 -> SELECT_FILL;
      case -12036541,-10984878,-11511221,0xff495447 -> LINE;
      case -15459562,-15327976 -> TILE;
      case -10194344,-10128797,-9931417 -> AdminInk.STRONG;
      case -14274013,-14406106,-13217724 -> FILLED;
      case -11901619 -> SELECTED;
      case -10335690 -> 0xff443031;
      case -233497833 -> TILE;
      case -232773857 -> PANEL;
      case -5597078,-7698320,-10918307,-10456199,-8416641 -> LINE;
      // Near-neutral legacy olive card literals must be graphite too; preserve their alpha.
      case 0x840c120e -> 0x84131315;
      case 0xb0111813 -> 0xb01a1b1d;
      case 0xffbdcc94 -> OLIVE;
      case 0xffffbd62 -> PAPER;
      case 0xff819184 -> SOFT;
      case 0xdd101612 -> TILE;
      case 0xee18201c -> PANEL;
      case 0xff36443a -> OVER;
      default -> { int r=c>>>16&255,g=c>>>8&255,b=c&255; if(Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<=7)yield c; int v=(r*54+g*183+b*19+128)>>8;yield(c&0xff000000)|(v<<16)|(v<<8)|v; }
   };
 }
 static void dim(GuiGraphics g){AdminInk.background(g,g.m_280182_(),g.m_280206_());g.m_280262_();}
 static void rect(GuiGraphics g,int x,int y,int w,int h,int color){AdminInk.rect(g,x,y,w,h,tone(color));}
 static void fill(GuiGraphics g,int x1,int y1,int x2,int y2,int color){rect(g,x1,y1,x2-x1,y2-y1,color);}
 static void panel(GuiGraphics g,int x,int y,int w,int h,int color,int edge){AdminInk.panel(g,x,y,w,h,tone(color),tone(edge));}
 static void column(GuiGraphics g,int x,int y,int w,int h,boolean lead){panel(g,x,y,w,h,PANEL,LINE);}
 static void cell(GuiGraphics g,int x,int y,int w,int h,int edge,int color){int stroke=tone(edge);rect(g,x,y,w,h,stroke==LINE?CELL_EDGE:stroke);rect(g,x+1,y+1,w-2,h-2,color);}
 static void frame(GuiGraphics g,int x,int y,int w,int h,int color){if(w<2||h<2)return;rect(g,x,y,w,1,color);rect(g,x,y+h-1,w,1,color);rect(g,x,y+1,1,h-2,color);rect(g,x+w-1,y+1,1,h-2,color);}
 static void contours(GuiGraphics g,int x,int y,int w,int h,int ignored){for(int yy=y+5;yy<y+h-2;yy+=12)for(int xx=x+5;xx<x+w-2;xx+=12)rect(g,xx,yy,1,1,0xff242629);}
 static float width(String s,float cap,boolean bold){return FieldInk.width(s,cap,bold);}
 static void text(GuiGraphics g,String s,float x,float y,float max,int color){FieldInk.text(g,s,x,y,max,tone(color));}
 static void head(GuiGraphics g,String s,float x,float y,float max,int color){FieldInk.type(g,s,x,y,max,8f,tone(color),true);}
 static void type(GuiGraphics g,String s,float x,float y,float max,float cap,int color,boolean bold){FieldInk.type(g,s,x,y,max,cap,tone(color),bold);}
 static void right(GuiGraphics g,String s,float x,float y,float max,float cap,int color,boolean bold){FieldInk.right(g,s,x,y,max,cap,tone(color),bold);}
 static void center(GuiGraphics g,String s,float x,float y,float max,float cap,int color,boolean bold){FieldInk.center(g,s,x,y,max,cap,tone(color),bold);}
 static void icon(GuiGraphics g,int glyph,float x,float y,float size,int color){FieldInk.icon(g,glyph,x,y,size,tone(color));}
 static void label(GuiGraphics g,Font font,String s,int x,int y,int max,int color){text(g,s,x,y+.45f,max,color);}
 static void action(GuiGraphics g,int x,int y,int w,int h,String title,boolean enabled,boolean hot,boolean selected,boolean primary){
 int bg=!enabled?LOCKED:primary?(hot?0xffd0d2d5:PAPER):selected?SELECTED:hot?OVER:AdminInk.CONTROL;
 int fg=!enabled?SOFT:primary?INK:selected||hot?PAPER:QUIET;
 panel(g,x,y,w,h,bg,!enabled?LINE:primary?PAPER:selected||hot?AdminInk.STRONG:LINE);
 float max=Math.max(1,w-(w<28?3:8)),cap=Math.min(7.5f,h-5);
 cap=Math.max(5.2f,Math.min(cap,cap*max/Math.max(1,width(title,cap,true))));
 center(g,title,x+w/2f,y+(h-cap)/2f-.2f,max,cap,fg,true);
 }
 static void tab(GuiGraphics g,int x,int y,int w,int h,String text,boolean selected){action(g,x,y,w,h,text,true,false,selected,selected);}
 static void hint(GuiGraphics g,int x,int y,int w,String key,String text){
  int kw=Math.min(w,(int)Math.ceil(width(key,6,true))+9);
  panel(g,x,y,kw,12,AdminInk.CONTROL,LINE);center(g,key,x+kw/2f,y+3,kw-3,6,PAPER,true);
  type(g,text,x+kw+5,y+2.5f,w-kw-5,6.5f,QUIET,false);
 }
 static void draw(GuiGraphics g,Font font,ItemStack stack,int x,int y,int w,int h,boolean turn){g.m_280262_();FieldItemPreview.draw(g,font,stack,x,y,w,h,turn);g.m_280262_();}
 static void cursor(GuiGraphics g,Font font,ItemStack stack,int x,int y,boolean turn){g.m_280262_();FieldItemPreview.cursor(g,font,stack,x,y,turn);g.m_280262_();}
}
