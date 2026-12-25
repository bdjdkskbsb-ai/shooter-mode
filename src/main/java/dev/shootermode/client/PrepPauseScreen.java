package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.GameType;

/** Contained preparation pause: only fresh preparation resume and native quit. */
final class PrepPauseScreen extends PauseScreen {
    private static final long WAIT_NS=8_500_000_000L;
    private final LocalPlayer owner;
    private final ClientLevel level;
    private final ClientPacketListener connection;
    private final String priorQuote;
    private Button resume,quit,nativeQuit;
    private boolean valid=true,waiting,expired,nativeReady,quitting;
    private long started;
    private int controlsY;

    private PrepPauseScreen(Minecraft mc,String priorQuote) {
        super(true);
        owner=mc.f_91074_;level=mc.f_91073_;connection=mc.m_91403_();this.priorQuote=priorQuote;
    }

    static void open(Minecraft mc,SurvivalShopScreen shop) {
        if(mc.f_91080_!=shop || !shop.protectedPrep || mc.f_91074_==null || mc.f_91073_==null
            || mc.m_91403_()==null || !mc.f_91074_.m_6084_() || ClientState.inMatch()
            || mc.f_91072_==null || mc.f_91072_.m_105295_()!=GameType.SURVIVAL) return;
        mc.m_91152_(new PrepPauseScreen(mc,shop.quote));
    }

    private boolean currentOwner(Minecraft mc) {
        return mc.f_91080_==this && owner==mc.f_91074_ && level==mc.f_91073_ && connection==mc.m_91403_();
    }
    private boolean resumeEligible(Minecraft mc) {
        return valid && nativeReady && currentOwner(mc) && owner.m_6084_() && !ClientState.inMatch()
            && mc.f_91072_!=null && mc.f_91072_.m_105295_()==GameType.SURVIVAL;
    }
    private static boolean noReportDraft(Minecraft mc) {
        return mc.m_239211_()!=null && !mc.m_239211_().m_253142_();
    }
    private static String key(Button button) {
        return button.m_6035_().m_214077_() instanceof TranslatableContents t?t.m_237508_():"";
    }
    private static Component caption(String key) {
        return Component.m_237115_("gui.shootermode.prep_pause."+key);
    }

    @Override protected void m_7856_() {
        super.m_7856_();
        List<Button> returns=new ArrayList<>(),quits=new ArrayList<>();
        for(var child:m_6702_()) if(child instanceof Button b) {
            String key=key(b);
            if("menu.returnToGame".equals(key)) returns.add(b);
            if("menu.returnToMenu".equals(key) || "menu.disconnect".equals(key)) quits.add(b);
        }
        // Preserve only the exact vanilla/Forge quit action, not any other
        // callback which could open arbitrary nested screens or expose the world.
        resume=quit=null;
        nativeQuit=quits.size()==1?quits.get(0):null;
        nativeReady=returns.size()==1 && nativeQuit!=null;
        m_7522_(null);m_169413_();
        if(!nativeReady) invalidate();
        int width=Math.min(204,Math.max(1,f_96543_-12));
        int x=(f_96543_-width)/2;
        controlsY=Math.max(30,(f_96544_-64)/2);
        resume=m_142416_(Button.m_253074_(caption("resume"),b->request())
            .m_252987_(x,controlsY,width,20).m_253136_());
        quit=null;
        if(nativeQuit!=null) {
            // PauseScreen itself draws the draft indicator at this original
            // button's location. Keep it aligned with the guarded replacement.
            nativeQuit.m_252865_(x);nativeQuit.m_253211_(controlsY+24);
            quit=m_142416_(Button.m_253074_(nativeQuit.m_6035_(),b->quitNative())
                .m_252987_(x,controlsY+24,width,20).m_253136_());
        }
        updateButtons(Minecraft.m_91087_());
    }
    private void updateButtons(Minecraft mc) {
        if(resume!=null) {
            resume.f_93623_=resumeEligible(mc) && !waiting && !quitting;
            resume.m_93666_(caption(!valid || !nativeReady?"unavailable":waiting?"waiting":expired?"retry":"resume"));
        }
        if(quit!=null) quit.f_93623_=currentOwner(mc) && !quitting && nativeQuit!=null
            && nativeQuit.f_93623_ && noReportDraft(mc);
    }
    private void request() {
        Minecraft mc=Minecraft.m_91087_();
        if(!resumeEligible(mc) || waiting || quitting) return;
        waiting=true;expired=false;started=System.nanoTime();updateButtons(mc);
        Net.toServer("recovery","resume");
    }
    private void quitNative() {
        Minecraft mc=Minecraft.m_91087_();
        // The native quit callback would otherwise enter a report-draft flow.
        // Do not discard/submit a draft or acquire that unparented continuation.
        if(!currentOwner(mc) || quitting || nativeQuit==null || !nativeQuit.f_93623_ || !noReportDraft(mc)) return;
        quitting=true;valid=false;waiting=false;updateButtons(mc);
        nativeQuit.m_5691_();
    }
    void invalidate() {
        valid=false;waiting=false;expired=false;
        updateButtons(Minecraft.m_91087_());
    }
    @Override public void m_7379_() {request();}
    @Override public boolean m_7043_() {return !waiting;}
    @Override public void m_86600_() {
        super.m_86600_();
        Minecraft mc=Minecraft.m_91087_();
        if(!resumeEligible(mc)) invalidate();
        else if(waiting && System.nanoTime()-started>WAIT_NS) {
            waiting=false;expired=true;
        }
        updateButtons(mc);
    }
    @Override public void m_7861_() {invalidate();super.m_7861_();}

    private void line(GuiGraphics g,Component message,int y,int color) {
        for(var text:f_96547_.m_92923_(message,Math.max(1,f_96543_-12))) {
            if(y+9>f_96544_) return;
            g.m_280648_(f_96547_,text,(f_96543_-f_96547_.m_92724_(text))/2,y,color);
            y+=11;
        }
    }
    @Override public void m_88315_(GuiGraphics g,int x,int y,float partial) {
        super.m_88315_(g,x,y,partial);
        g.m_280653_(f_96547_,m_96636_(),f_96543_/2,controlsY-20,0xffffffff);
        line(g,caption("settings"),controlsY+50,0xffbbbbbb);
        if(!noReportDraft(Minecraft.m_91087_())) line(g,caption("draft"),controlsY+73,0xffffaa55);
    }

    private static String text(JsonObject obj,String key) {
        JsonElement element=obj.get(key);
        return element!=null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()?element.getAsString():"";
    }
    void receive(Minecraft mc,JsonObject obj) {
        if(!resumeEligible(mc) || !waiting || quitting || System.nanoTime()-started>WAIT_NS) return;
        JsonElement protectedPrep=obj.get("protectedPrep");String quote=text(obj,"quote");
        if(!"survival".equals(text(obj,"phase")) || protectedPrep==null || !protectedPrep.isJsonPrimitive()
            || !protectedPrep.getAsJsonPrimitive().isBoolean() || !protectedPrep.getAsBoolean()
            || quote.isEmpty() || quote.length()>64 || quote.equals(priorQuote)) return;
        // The existing guarded server response is ordered, but has no request
        // nonce. Never reuse the previous shop or its old quote on resume.
        SurvivalShopScreen fresh=new SurvivalShopScreen(obj);
        invalidate();
        mc.m_91152_(fresh);
    }
}
