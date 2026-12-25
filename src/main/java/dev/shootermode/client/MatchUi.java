package dev.shootermode.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.shootermode.data.Settings;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;

final class MatchUi {
    static final int PAPER = -987416;
    static final int MUTED = -4274505;
    static final int AMBER = -614066;
    static final int ALERT = -30590;
    static final int FRAME = -10984878;
    static final int PANEL = -283105505;
    static final int DARK = -317449706;
    static final int TRACK = -12892870;
    static final int GREEN = -7285077;

    static String mode(String string) {
        return switch (string) {
            case "tdm" -> "СТЕНКА НА СТЕНКУ";
            case "capture" -> "ЗАХВАТ ТОЧЕК";
            case "br" -> "КОРОЛЕВСКАЯ БИТВА";
            default -> "МАТЧ";
        };
    }

    static void chrome(GuiGraphics guiGraphics, int i, int j, int k, int l, int m, int n) {
        if (k>=4 && l>=4) FieldInk.panel(guiGraphics,i,j,k,l,m,n);
}

    static void panelFill(GuiGraphics guiGraphics, int i, int j, int k, int l, int m) {
        int n = m == -15323110 ? -614066 : (m == -14277082 ? -4274505 : -10984878);
        chrome(guiGraphics, i, j, k - i, l - j, m == -15323110 ? -12374756 : (m == -14277082 ? -13616592 : -283105505), n);
    }

    static void ignoreBorder(GuiGraphics guiGraphics, int i, int j, int k, int l, int m) {
    }

    static void classFrame(GuiGraphics guiGraphics, int i, int j, int k, int l, int m) {
        chrome(guiGraphics, i, j, k, l, -317449706, -10984878);
    }

    static void header(GuiGraphics guiGraphics, Font font, int i, int j, JsonObject jsonObject, boolean bl, boolean bl1) {
        FieldInk.rect(guiGraphics,4,3,i-8,17,0xeb171f19);
        FieldInk.icon(guiGraphics,FieldAtlas.MARK,8,5,13,FieldInk.GOLD);
        int k = jsonObject.get("left").getAsInt();
        String string = k > 0 ? (bl ? "До выхода " : "До старта ") + k + " с" : "";
        int l = string.isEmpty() ? 0 : font.m_92895_(string) + 8;
        String string1 = bl ? "Смена класса" : (bl1 ? "Команда и класс" : "Выбор класса");
        TerminalUi.label(guiGraphics, font, mode(jsonObject.get("mode").getAsString()) + "  /  " + string1, 26, 8, i - 37 - l, -987416);
        if (!string.isEmpty()) {
            TerminalUi.label(guiGraphics, font, string, i - l - 7, 8, l, -614066);
        }

        if (j >= 80) {
            FieldInk.rect(guiGraphics,4,j-46,i-8,43,0xec131d17);
        }
    }

    static void ignoreCentered(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k) {
    }

    static int ignoreLeft(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k, boolean bl) {
        return 0;
    }

    static void mapChrome(GuiGraphics guiGraphics, int i, int j, int k, int l, int m) {
        chrome(guiGraphics, i, j, k - i, l - j, -317449706, -614066);
    }

    static void mapText(GuiGraphics guiGraphics, Font font, String string, int i, int j, int m) {
        int k = 2 * i;
        if (j == 6) {
            chrome(guiGraphics, 4, 2, k - 8, 17, -283105505, -10984878);
            TerminalUi.label(
                guiGraphics, font, string.replace("Карта — масштаб", "КАРТА МАТЧА  /  масштаб").replace("1 пиксель = ", "1 px = "), 12, j, k - 24, -987416
            );
        } else {
            chrome(guiGraphics, 4, j - 2, k - 8, 13, -317449706, -10984878);
            if (font.m_92895_(string) > k - 24) {
                int l = string.indexOf("ЛКМ-");
                String string1 = l < 0 ? "" : string.substring(0, l);
                string = string1 + "ЛКМ: двигать · Колесо: масштаб · Пробел: центр · Esc: выход";
            }

            TerminalUi.label(guiGraphics, font, string, 12, j, k - 24, -4274505);
        }
    }

    static MatchUi.Builder button(Component component, OnPress onPress) {
        return new MatchUi.Builder(component, onPress);
    }

    static void centered(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k, int l) {
        FieldInk.center(guiGraphics,string,i,j+.45f,k,6.85f,l,true);
}

    private static void pointText(GuiGraphics g,String value,float mid,float y,int max,float nominal,int ink) {
        float cap=Math.min(nominal,nominal*max/Math.max(1,FieldInk.width(value,nominal,true)));
        FieldInk.center(g,value,mid,y+(nominal-cap)/2,max,cap,ink,true);
    }

    static String clock(int i) {
        int j = Math.max(0, i);
        return String.format(Locale.ROOT, "%02d:%02d", j / 60, j % 60);
    }

    static int cols(int i) {
        return Math.max(1, i / 56);
    }

    static int progress(double d, int i) {
        return Double.isFinite(d) ? (int)Math.round(Math.min(100.0, Math.abs(d)) * i / 100.0) : 0;
    }

    static void render(ForgeGui forgeGui, GuiGraphics guiGraphics, float bu, int i, int j) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (minecraft.f_91074_ != null && minecraft.f_91080_ == null && !minecraft.f_91066_.f_92062_ && ClientState.inMatch()) {
            Font font = minecraft.f_91062_;
            LocalPlayer localPlayer = minecraft.f_91074_;
            JsonObject jsonObject = ClientState.hud;
            String string = ClientState.str("mode");
            String string1 = ClientState.str("st");
            String string2 = ClientState.status();
            if (string.equals("tdm") || string.equals("capture") || string.equals("br")) {
                boolean bl = string.equals("br");
                boolean bl1 = string.equals("capture");
                int k = i / 2;
                int l = Math.min(bl1 ? 340 : bl ? 286 : 244, i - 16);
                int m = k - l / 2;
                int n = m + l;
                if (l >= 100 && j >= 90) {
                    String string3 = clock(ClientState.num("t"));

                    if (bl || l<184) {
                        if(bl) {
                            chrome(guiGraphics,m,4,l,15,0xdc101812,FieldInk.LINE);
                            centered(guiGraphics,font,mode(string),k,8,l-18,FieldInk.GOLD);
                        } else {
                            HudInk.card(guiGraphics,m,4,l,15);
                            centered(guiGraphics,font,mode(string),k,8,l-18,HudInk.PAPER);
                        }
                    }
                    boolean bl4 = "ENDING".equals(string1);
                    boolean bl2 = "RUNNING".equals(string1);
                    boolean sharedField=FieldCompass.matchVisible(minecraft,i,j);
                    boolean occupiedLeft=bl2 && m>=98 && 95<j-45 && ClientState.num("team")>=0
                        && Settings.bool("radarEnabled");
                    int o;
                    if (bl) {
                        int p = l - l / 2;
                        int q = l - p;
                        chrome(guiGraphics, m, 20, q - 2, 32, -317449706, -10984878);
                        chrome(guiGraphics, m + q + 1, 20, p - 1, 32, -317449706, -10984878);
                        TerminalUi.label(guiGraphics, font, string3, m + 7, 24, q - 13, -987416);
                        String string5 = bl4 ? "ФИНАЛ" : ("JOINING".equals(string1) ? "ВЫБОР" : ("COUNTDOWN".equals(string1) ? "СТАРТ" : "РАУНД"));
                        int r = Math.round(FieldInk.width(string3,6.75f,false)) + 7;
                        TerminalUi.label(guiGraphics, font, string5, m + 7 + r, 24, q - 13 - r, -4274505);
                        TerminalUi.label(
                            guiGraphics, font, "В живых: " + ClientState.num("alt") + "  /  Фраги: " + ClientState.num("k"), m + 7, 37, q - 13, -987416
                        );
                        String string6 = "ЗОНА";
                        String string7 = "Граница ещё не показана";
                        int s = -614066;
                        if (jsonObject.has("zone")) {
                            JsonObject jsonObject1 = jsonObject.getAsJsonObject("zone");
                            double d = jsonObject1.get("r").getAsDouble();
                            double e = Math.hypot(
                                jsonObject1.get("x").getAsDouble() - localPlayer.m_20185_(), jsonObject1.get("z").getAsDouble() - localPlayer.m_20189_()
                            );
                            string6 = e > d ? "ВНЕ ЗОНЫ" : "В ЗОНЕ";
                            string7 = e > d ? "До границы: " + (int)Math.ceil(e - d) + " м" : "Радиус: " + (int)d + " м";
                            if (e > d) {
                                s = -30590;
                            }
                        }

                        TerminalUi.label(guiGraphics, font, string6, m + q + 8, 24, p - 14, s);
                        TerminalUi.label(guiGraphics, font, string7, m + q + 8, 37, p - 14, -987416);
                        o = 56;
                    } else {
                        JsonArray jsonArray = jsonObject.getAsJsonArray("names");
                        JsonArray jsonArray2 = jsonObject.getAsJsonArray("sc");
                        JsonArray jsonArray3 = jsonObject.getAsJsonArray("al");
                        if (l>=184) {
                            String label=bl2?(bl1?"ЗАХВАТ":"КОМАНДНЫЙ"):bl4?"ФИНАЛ":"ДО СТАРТА";
                            TeamScoreHud.draw(guiGraphics,i,l,
                                jsonArray.get(0).getAsString(),jsonArray.get(1).getAsString(),
                                jsonArray2.get(0).getAsInt(),jsonArray2.get(1).getAsInt(),
                                jsonArray3.get(0).getAsInt(),jsonArray3.get(1).getAsInt(),
                                label,string3,HudOverlay.teamColor(0),HudOverlay.teamColor(1),
                                sharedField,occupiedLeft);
                        } else {
                            String scores=jsonArray2.get(0).getAsInt()+"    "+string3+"    "+jsonArray2.get(1).getAsInt();
                            TeamScoreHud.compact(guiGraphics,m,20,l,scores);
                        }
                        o=l>=184?32:36;
                    }

                    MatchNotice.Snapshot snapshot = MatchNotice.snapshot();
                    if (bl4) {
                        String string8 = snapshot != null && snapshot.ending() ? snapshot.title() : "Матч завершён";
                        if (string8.isBlank()) {
                            string8 = "Матч завершён";
                        }

                        chrome(guiGraphics, m, o, l, 31, -317449706, -614066);
                        centered(guiGraphics, font, string8, k, o + 5, l - 18, -614066);
                        centered(guiGraphics, font, "До возврата: " + string3, k, o + 18, l - 18, -4274505);
                    } else {
                        int ba = ClientState.num("rl");
                        String string9="";
                        if (!bl && bl2 && "ALIVE".equals(string2) && (bl1 || jsonObject.has("rl") && ba >= 0)) {
                            string9 = bl1 ? "Цель: " + ClientState.num("cap") + " очк." : "";
                            if (jsonObject.has("rl") && ba >= 0 && ("ALIVE".equals(string2) || "DOWNED".equals(string2))) {
                                if (!string9.isEmpty()) {
                                    string9 = string9 + "   /   ";
                                }

                                string9 = string9 + "Возрождений: " + ba;
                            }

                        }
                        int line=string9.isEmpty()?0:Math.min(l,Math.round(FieldInk.width(string9,6.25f,false))+18);
                        JsonArray jsonArray1=bl1 && jsonObject.has("caps") && "ALIVE".equals(string2)
                            ?jsonObject.getAsJsonArray("caps"):null;
                        int bd=cols(l),be=l/bd,bh=j>=270?3:(j>=185?2:1);
                        int bm=jsonArray1==null?0:Math.min(jsonArray1.size(),bd*bh);
                        int oldGridBottom=o+(line>0?14:0)+(bm+bd-1)/bd*31;
                        String more=jsonArray1!=null && jsonArray1.size()>bm && oldGridBottom+9<j
                            ?"Ещё "+(jsonArray1.size()-bm)+" · карта M":"";
                        int moreWidth=more.isEmpty()?0:Math.min(l,Math.round(FieldInk.width(more,6.85f,true))+8);
                        boolean effects=!localPlayer.m_21220_().isEmpty() || localPlayer.m_5842_()
                            || localPlayer.m_20146_()<localPlayer.m_6062_();
                        MatchBottomHud.Layout bottom=sharedField?MatchBottomHud.plan(i,j,line,bm,bd,moreWidth,
                            FieldDisplay.plan(minecraft,i,j),occupiedLeft,effects):null;
                        if(line>0) {
                            TeamScoreHud.status(guiGraphics,k-line/2,bottom==null?o:bottom.statusY(),line,string9,ba==0);
                            o+=14;
                        }

                        if (jsonArray1!=null) {

                            for (int bp = 0; bp < bm; bp++) {
                                JsonObject jsonObject2 = jsonArray1.get(bp).getAsJsonObject();
                                int t = bottom==null?o+bp/bd*31:bottom.cardY(bp);
                                int bt = bottom==null?m+bp%bd*be:bottom.cardX(bp);
                                int u = bottom==null?be-3:bottom.cardWidth();
                                int v = jsonObject2.get("o").getAsInt();
                                boolean bl3 = jsonObject2.get("c").getAsBoolean();
                                int w = v < 0 ? HudOverlay.pointColor(jsonObject2, -614066) : HudOverlay.teamColor(v);
                                double f = jsonObject2.get("p").getAsDouble();
                                int x = progress(f, u - 12);
                                if(bottom==null) {
                                    chrome(guiGraphics,bt,t,u,29,-317449706,bl3?-614066:-10984878);
                                    centered(guiGraphics,font,jsonObject2.get("n").getAsString(),bt+u/2,t+4,u-9,-987416);
                                } else {
                                    HudInk.card(guiGraphics,bt,t,u,MatchBottomHud.CARD_HEIGHT);
                                    HudInk.accent(guiGraphics,bt+3,t+3,MatchBottomHud.CARD_HEIGHT-6,bl3?-614066:w);
                                    pointText(guiGraphics,jsonObject2.get("n").getAsString(),bt+u/2f+1,t+2,u-12,5.5f,-987416);
                                }
                                int gaugeY=t+(bottom==null?14:9),gaugeH=bottom==null?3:2;
                                guiGraphics.m_280509_(bt+6,gaugeY,bt+u-6,gaugeY+gaugeH,-12892870);
                                if(x>0) guiGraphics.m_280509_(bt+6,gaugeY,bt+6+x,gaugeY+gaugeH,HudOverlay.teamColor(f<0.0?1:0));

                                double g = Math.hypot(
                                    jsonObject2.get("x").getAsDouble() - localPlayer.m_20185_(), jsonObject2.get("z").getAsDouble() - localPlayer.m_20189_()
                                );
                                String distance=(bl3?"! ":"")+(int)g+" м";
                                if(bottom==null) centered(guiGraphics,font,distance,bt+u/2,t+19,u-9,bl3?-614066:w);
                                else pointText(guiGraphics,distance,bt+u/2f+1,t+13,u-12,5.3f,bl3?-614066:w);
                            }

                            o += (bm + bd - 1) / bd * 31;
                            if(!more.isEmpty()) {
                                centered(guiGraphics,font,more,k,bottom==null?o:bottom.overflowY(),l-12,-4274505);
                                o+=12;
                            }
                        }

                        if (bl2 && "ALIVE".equals(string2) && snapshot != null && !snapshot.ending() && !snapshot.title().isBlank() && !"В БОЙ!".equalsIgnoreCase(snapshot.title().trim())) {
                            int bb = Math.min(l, 210);
                            if (o + 27 < j / 2 + 14) {
                                chrome(guiGraphics, k - bb / 2, o, bb, 25, -317449706, -614066);
                                centered(guiGraphics, font, snapshot.title(), k, o + 4, bb - 14, -614066);
                                centered(guiGraphics, font, snapshot.subtitle(), k, o + 14, bb - 14, -4274505);
                                o += 28;
                            }
                        }

                        if ("ALIVE".equals(string2) && ClientState.flag("rev") && bl2) {
                            ClientState.Mate mate = null;
                            double h = Double.POSITIVE_INFINITY;

                            for (ClientState.Mate mate1 : ClientState.downedMates) {
                                double bq = Math.hypot(mate1.x() - localPlayer.m_20185_(), mate1.z() - localPlayer.m_20189_());
                                if (bq < h) {
                                    mate = mate1;
                                    h = bq;
                                }
                            }

                            if (mate != null && o + (h < 3.5 ? 27 : 16) <= j - 3) {
                                int bi = Math.min(l, 244);
                                chrome(guiGraphics, k - bi / 2, o, bi, h < 3.5 ? 27 : 16, -317449706, -614066);
                                centered(
                                    guiGraphics,
                                    font,
                                    "Ранен: "
                                        + mate.name()
                                        + " · "
                                        + (int)h
                                        + " м "
                                        + HudOverlay.arrow(localPlayer, mate.x() - localPlayer.m_20185_(), mate.z() - localPlayer.m_20189_()),
                                    k,
                                    o + 4,
                                    bi - 12,
                                    -614066
                                );
                                if (h < 3.5) {
                                    centered(guiGraphics, font, "Удерживайте ПКМ, чтобы поднять", k, o + 15, bi - 12, -7285077);
                                }

                                o += h < 3.5 ? 29 : 18;
                            }
                        }

                        if (bl2 && "ALIVE".equals(string2) && !bl && ClientState.num("team") >= 0 && Settings.bool("radarEnabled")) {
                            int bc = m >= 98 ? 8 : o;
                            if (bc + 87 < j - 45) {
                                chrome(guiGraphics, 3, bc - 3, 90, 90, -317449706, -10984878);
                                HudOverlay.drawRadar(guiGraphics, font, localPlayer, jsonObject, bc);
                            } else if (m < 98 && o + 11 < j - 35) {
                                TerminalUi.label(guiGraphics, font, "Радар: карта M", m + 3, o + 1, l - 8, -4274505);
                            }
                        }

                        boolean bl5 = "DOWNED".equals(string2);
                        boolean bl6 = ClientState.reviveProgress >= 0.0F && System.currentTimeMillis() - ClientState.reviveTime < 500L;
                        int bf = 0;
                        if (bl5 || "DEAD".equals(string2) || "OUT".equals(string2)) {
                            int bj = Math.min(l, 266);
                            int bn = Math.max(54, Math.min(j / 2 - 9, j - 34));
                            chrome(guiGraphics, k - bj / 2, bn, bj, 31, -317449706, bl5 ? -30590 : -10984878);
                            String string11 = bl5
                                ? "ВЫ БЕЗ СОЗНАНИЯ"
                                : (string2.equals("OUT") ? "ВЫ ВЫБЫЛИ" : "ВОЗРОЖДЕНИЕ: " + Math.max(0, ClientState.num("self")) + " с");
                            String string12 = bl5
                                ? "До смерти: " + ClientState.num("self") + " с · ждите помощи"
                                : (
                                    string2.equals("OUT")
                                        ? "Режим наблюдателя"
                                        : (ba >= 0 && jsonObject.has("rl") ? "После этого останется: " + ba : "Ожидайте возвращения")
                                );
                            centered(guiGraphics, font, string11, k, bn + 5, bj - 16, bl5 ? -30590 : -614066);
                            centered(guiGraphics, font, string12, k, bn + 18, bj - 16, -987416);
                            bf = bn + 31;
                        }

                        if (bl6) {
                            int bk = Math.min(l, 188);
                            int bo = k - bk / 2;
                            int br = bf > 0 ? bf + 3 : Math.max(63, j / 2 + 21);
                            if (br + 23 <= j - 2) {
                                chrome(guiGraphics, bo, br, bk, 23, -317449706, -7285077);
                                centered(
                                    guiGraphics,
                                    font,
                                    ClientState.reviveName.isEmpty() ? "ВАС ПОДНИМАЮТ" : "ПОДЪЁМ: " + ClientState.reviveName,
                                    k,
                                    br + 4,
                                    bk - 12,
                                    -987416
                                );
                                guiGraphics.m_280509_(bo + 5, br + 15, bo + bk - 5, br + 19, -12892870);
                                int bs = progress(100.0 * ClientState.reviveProgress, bk - 10);
                                if (bs > 0) {
                                    guiGraphics.m_280509_(bo + 5, br + 15, bo + 5 + bs, br + 19, -7285077);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    static final class Builder {
        final Component text;
        final OnPress press;
        int x;
        int y;
        int w;
        int h;

        Builder(Component component, OnPress onPress) {
            this.text = component;
            this.press = onPress;
        }

        MatchUi.Builder bounds(int i, int j, int k, int l) {
            this.x = i;
            this.y = j;
            this.w = k;
            this.h = l;
            return this;
        }

        Button build() {
            String string = this.text.getString();
            boolean bl = string.startsWith("▶ ");
            boolean bl1 = string.equals("Готов") || string.equals("Изменить выбор");
            Button[] buttons = new Button[1];
            buttons[0] = TerminalUi.button(this.x, this.y, this.w, this.h, bl ? string.substring(2) : string, bl, bl1, () -> this.press.m_93750_(buttons[0]));
            return buttons[0];
        }
    }
}
