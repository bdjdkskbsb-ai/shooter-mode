package dev.shootermode.client;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.client.event.ScreenEvent;
import static dev.shootermode.client.FieldInk.*;
import static dev.shootermode.client.FieldAtlas.*;

/** Draw the existing pause controls at their actual hit rectangles. Preserve all callbacks. */
final class FieldPause {
    private FieldPause() {}

    private static String key(AbstractWidget b) {
        return b.m_6035_().m_214077_() instanceof TranslatableContents t ? t.m_237508_() : "";
    }

    private static String title(AbstractWidget b) {
        return switch (key(b)) {
            case "menu.returnToGame" -> "Вернуться к игре";
            case "gui.advancements" -> "Достижения";
            case "gui.stats" -> "Статистика";
            case "menu.sendFeedback" -> "Обратная связь";
            case "menu.reportBugs" -> "Сообщить об ошибке";
            case "menu.options" -> "Настройки";
            case "menu.shareToLan" -> "Открыть для сети";
            case "menu.playerReporting" -> "Жалобы";
            case "menu.returnToMenu" -> "Сохранить и выйти";
            case "menu.disconnect" -> "Отключиться";
            case "fml.menu.mods" -> "Модификации";
            default -> b.m_6035_().getString();
        };
    }

    static void render(ScreenEvent.Render.Pre event) {
        var mc=Minecraft.m_91087_();
        var s=event.getScreen();
        if (s.getClass()!=PauseScreen.class || !FieldUiState.enabled(mc)) return;
        int top=s.f_96544_, bottom=0, left=s.f_96543_, right=0;
        var widgets=new ArrayList<AbstractWidget>();
        for (var child:s.m_6702_()) {
            if (!(child instanceof AbstractWidget b) || !b.f_93624_) continue;
            widgets.add(b);
            if (b instanceof Button && b.m_5711_()>=80) {
                top=Math.min(top,b.m_252907_());
                bottom=Math.max(bottom,b.m_252907_()+b.m_93694_());
                left=Math.min(left,b.m_252754_());
                right=Math.max(right,b.m_252754_()+b.m_5711_());
            }
        }
        // Shifted / buttonless pause variants keep their own rendering.
        if (top>=bottom || left>=right || top<20) return;
        var g=event.getGuiGraphics();
        MenuInk.dim(g);
        int w=right-left, header=Math.min(top-2,45);
        MenuInk.column(g,left-9,top-header,w+18,bottom-top+header+9,true);
        boolean paused=mc.m_91104_();
        int y=top-header;
        int mark=Math.min(24,header-8);
        icon(g,MARK,left,y+5,mark,MenuInk.PAPER);
        type(g,"SHOOTER MODE",left+mark+5,y+(header>33?8:5),w-mark-10,header>33?11:8,MenuInk.PAPER,true);
        if (header>33) {
            type(g,ClientState.inMatch()?"СЕТЕВОЙ МАТЧ":"ВЫЖИВАНИЕ",left+mark+5,y+24,w/2,6.4f,MenuInk.QUIET,true);
            right(g,paused?"Пауза":"Игра продолжается",right,y+24,w/2,6.5f,paused?MenuInk.PAPER:MenuInk.ALERT,true);
        }
        int mx=event.getMouseX(), my=event.getMouseY();
        for (AbstractWidget b: widgets) {
            int bx=b.m_252754_(), by=b.m_252907_(), bw=b.m_5711_(), bh=b.m_93694_();
            if (b instanceof StringWidget && by<top && ("menu.game".equals(key(b)) || bw==s.f_96543_)) continue;
            if (b.getClass()!=Button.class || bw<50) {
                b.m_88315_(g,mx,my,event.getPartialTick());
                continue;
            }
            boolean resume="menu.returnToGame".equals(key(b));
            boolean hot=b.m_5953_(mx,my) || b.m_93696_();
            MenuInk.action(g,bx,by,bw,bh,title(b),b.f_93623_,hot,false,resume);
            if (resume && bw>=170) icon(g,PLAY,bx+7,by+(bh-11)/2f,11,MenuInk.INK);
        }
        g.m_280262_();
        event.setCanceled(true);
    }
}
