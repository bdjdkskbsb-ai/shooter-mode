package dev.shootermode.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

final class SurvivalSetupScreen extends Screen {
    private static final long PREVIEW_WAIT_MS = 8500L;
    private static final String[] PHASES = new String[]{"Предупреждение", "В укрытие", "Волна прошла"};
    private static final String[] NOTES = new String[]{
        "Предупреждение появится на экране.", "Зомби появляются в отмеченном районе.", "Отметка в КПК покажет, что волна прошла."
    };
    private final Screen back;
    private boolean breach;
    private boolean waves;
    private String error = "";
    private String token;
    private long askedAt;
    private int tab;
    private int scene;
    private long sceneSince = System.nanoTime();
    private int frameX;
    private int frameY;
    private int frameW;
    private int frameH;
    private int bodyY;
    private int bodyH;
    private int navW;
    private int mainX;
    private int mainW;
    private int demoX;
    private int demoW;
    private int footY;
    private Button previewButton;

    SurvivalSetupScreen(Screen screen, boolean bl, boolean bl1) {
        super(Component.m_237113_("Полевой терминал Shooter Mode"));
        this.back = screen;
        this.breach = bl;
        this.waves = bl1;
    }

    SurvivalSetupScreen startOnControls() {
        this.tab = 1;
        return this;
    }

    private Button button(int i, int j, int k, int l, String string, boolean bl, boolean bl1, Runnable runnable) {
        return this.m_142416_(MenuInk.button(i, j, k, l, string, bl, bl1, runnable));
    }

    @Override
    protected void m_7856_() {
        this.frameW = Math.min(776, this.f_96543_ - 12);
        this.frameH = Math.min(355, this.f_96544_ - 12);
        this.frameX = (this.f_96543_ - this.frameW) / 2;
        this.frameY = (this.f_96544_ - this.frameH) / 2;
        boolean bl = this.frameW >= 570;
        this.navW = bl ? 130 : 0;
        this.bodyY = this.frameY + (bl ? 43 : 53);
        this.footY = this.frameY + this.frameH - 25;
        this.bodyH = this.footY - this.bodyY - 5;
        int i = this.frameW - 20 - (bl ? this.navW + 6 : 0);
        this.demoW = bl ? Math.min(290, i * 44 / 100) : 0;
        this.mainX = this.frameX + 10 + (bl ? this.navW + 6 : 0);
        this.mainW = i - (bl ? this.demoW + 6 : 0);
        this.demoX = this.mainX + this.mainW + 6;
        this.previewButton = null;
        if (bl) {
            this.button(this.frameX + 14, this.bodyY + 26, this.navW - 8, 20, "01  Выживание", this.tab == 0, false, () -> this.switchTab(0));
            this.button(this.frameX + 14, this.bodyY + 49, this.navW - 8, 20, "02  Закупка", false, false, this::requestPreview);
            this.button(this.frameX + 14, this.bodyY + 72, this.navW - 8, 20, "03  Управление", this.tab == 1, false, () -> this.switchTab(1));
            this.button(this.frameX + 14, this.bodyY + 95, this.navW - 8, 20, "04  Справочник", this.tab == 2, false, () -> this.switchTab(2));
        } else {
            int j = (this.frameW - 26) / 3;
            this.button(this.frameX + 10, this.frameY + 28, j, 20, "Выживание", this.tab == 0, false, () -> this.switchTab(0));
            this.button(this.frameX + 13 + j, this.frameY + 28, j, 20, "Управление", this.tab == 1, false, () -> this.switchTab(1));
            this.button(this.frameX + 16 + 2 * j, this.frameY + 28, j, 20, "Справочник", this.tab == 2, false, () -> this.switchTab(2));
        }

        if (this.tab == 0) {
            Button button1 = this.button(this.mainX + 7, this.bodyY + 28, this.mainW - 14, 22, this.waveLabel(), this.waves, false, () -> {
                this.waves = !this.waves;
                this.m_232761_();
            });
            button1.m_257544_(Tooltip.m_257550_(Component.m_237113_("Случайные волны ближе к ночи. Перед появлением зомби придёт предупреждение.")));
            Button button = this.button(this.mainX + 7, this.bodyY + 54, this.mainW - 14, 22, this.breachLabel(), this.breach, false, () -> {
                this.breach = !this.breach;
                this.m_232761_();
            });
            button.m_257544_(Tooltip.m_257550_(Component.m_237113_("Разрешает зомби волны ломать деревянные двери и обычное стекло при mobGriefing=true.")));
            this.previewButton = this.button(
                this.mainX + 7,
                this.footY - 30,
                this.mainW - 14,
                22,
                this.token == null ? "Закупка  »" : "Запрашиваю каталог…",
                false,
                true,
                this::requestPreview
            );
            this.previewButton.f_93623_ = this.token == null;
        } else if (this.tab == 2 && !bl) {
            this.button(this.mainX + 8, this.footY - 28, 26, 19, "‹", false, false, () -> this.step(-1));
            this.button(this.mainX + 37, this.footY - 28, 26, 19, "›", false, false, () -> this.step(1));
        }

        if (bl && this.tab != 1) {
            this.button(this.demoX + 7, this.footY - 28, 25, 18, "‹", false, false, () -> this.step(-1));
            this.button(this.demoX + 35, this.footY - 28, 25, 18, "›", false, false, () -> this.step(1));
        }

        this.button(this.frameX + 10, this.footY, 105, 19, "Esc  Назад", false, false, this::m_7379_);
        if (this.tab == 1 && this.frameW >= 248) {
            this.button(this.frameX + 119, this.footY, 122, 19, "Настроить клавиши", false, true, () -> {
                Minecraft minecraft = Minecraft.m_91087_();
                minecraft.m_91152_(new KeyBindsScreen(this, minecraft.f_91066_));
            });
        }
    }

    private String waveLabel() {
        return "Волны зомби  /  " + (this.waves ? "ВКЛ" : "ВЫКЛ");
    }

    private String breachLabel() {
        return "Двери и стекло  /  " + (this.breach ? "ВКЛ" : "ВЫКЛ");
    }

    private void switchTab(int i) {
        this.tab = i;
        this.m_232761_();
    }

    private void step(int i) {
        this.scene = Math.floorMod(this.scene + i, PHASES.length);
        this.sceneSince = System.nanoTime();
    }

    private void requestPreview() {
        if (this.token == null) {
            this.error = "";
            this.token = UUID.randomUUID().toString();
            this.askedAt = System.nanoTime();
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("a", "survivalPreview");
            jsonObject.addProperty("token", this.token);
            Net.toServer("admin", jsonObject.toString());
            this.m_232761_();
        }
    }

    void receivePreview(JsonObject jsonObject) {
        if (this.token != null && jsonObject.has("token") && this.token.equals(jsonObject.get("token").getAsString())) {
            this.token = null;
            this.error = jsonObject.get("error").getAsString();
            if (!this.error.isEmpty()) {
                this.tab = 0;
                this.m_232761_();
            } else {
                this.tab = 0;
                Minecraft.m_91087_().m_91152_(new SurvivalShopScreen(jsonObject, this, this.waves, this.breach));
            }
        }
    }

    void confirmClass(SelectScreen selectScreen, String string) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("a", "survivalStart");
        jsonObject.addProperty("waves", this.waves);
        jsonObject.addProperty("breach", this.breach);
        jsonObject.addProperty("id", string);
        Minecraft.m_91087_().m_91152_(new SurvivalSetupScreen.Transition(selectScreen, "class", "admin", jsonObject));
    }

    @Override
    public void m_86600_() {
        if (this.token != null && (System.nanoTime() - this.askedAt) / 1000000L > 8500L) {
            this.token = null;
            this.error = "Сервер не предоставил каталог закупки.";
            this.tab = 0;
            this.m_232761_();
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        MenuInk.dim(guiGraphics);
        MenuInk.column(guiGraphics,this.frameX,this.frameY,this.frameW,this.frameH,true);
        int titleY=this.frameY+(this.navW>0?17:12);
        FieldInk.icon(guiGraphics,FieldAtlas.MARK,this.frameX+10,titleY-4,16,MenuInk.PAPER);
        FieldInk.head(guiGraphics,"SHOOTER MODE",this.frameX+30,titleY,85,MenuInk.PAPER);
        FieldInk.right(guiGraphics,"ПОДГОТОВКА",this.frameX+this.frameW-11,titleY,this.frameW-125,7,MenuInk.QUIET,true);
        if (this.navW > 0) {
            MenuInk.panel(guiGraphics, this.frameX + 10, this.bodyY, this.navW, this.bodyH, MenuInk.PANEL, MenuInk.LINE);
            MenuInk.label(guiGraphics, this.f_96547_, "НАВИГАЦИЯ", this.frameX + 16, this.bodyY + 10, this.navW - 12, MenuInk.QUIET);
        }

        MenuInk.panel(guiGraphics,this.mainX,this.bodyY,this.mainW,this.bodyH,MenuInk.PANEL,MenuInk.LINE);

        String string = switch (this.tab) {
            case 1 -> "УПРАВЛЕНИЕ";
            case 2 -> "СПРАВОЧНИК";
            default -> "НАСТРОЙКА ВЫЖИВАНИЯ";
        };
        MenuInk.label(guiGraphics, this.f_96547_, string, this.mainX + 8, this.bodyY + 10, this.mainW - 16, MenuInk.PAPER);
        if (this.tab == 0) {
            if (this.footY - this.bodyY >= 128) {
                int x=this.mainX+10, y=this.bodyY+85, width=this.mainW-20;
                FieldInk.type(guiGraphics,"Свободное исследование мира",x,y,width,7,MenuInk.QUIET,true);
                if (this.bodyH>=151)
                    FieldInk.text(guiGraphics,"Можно начать одному или вместе с друзьями.",x,y+14,width,MenuInk.QUIET);
                if (this.bodyH>=166) {
                    FieldInk.icon(guiGraphics,FieldAtlas.CHEST,x,y+28,13,MenuInk.PAPER);
                    FieldInk.text(guiGraphics,"Покупки остаются на складе. Выберите, что взять с собой.",x+18,y+31,width-18,MenuInk.PAPER);
                }
                if (this.bodyH>=196) {
                    MenuInk.hint(guiGraphics,x,y+51,width,PhysicalKeys.label(SurvivalControls.BAG),"Снаряжение в игре");
                }
            }
        } else if (this.tab == 1) {
            this.drawControls(guiGraphics);
        } else if (this.tab == 2) {
            MenuInk.label(guiGraphics, this.f_96547_, PHASES[this.scene], this.mainX + 8, this.bodyY + 32, this.mainW - 16, MenuInk.PAPER);
            if (this.bodyH > 78) {
                MenuInk.wrap(guiGraphics,NOTES[this.scene],this.mainX+8,this.bodyY+50,this.mainW-16,this.bodyH-83);
            }
        }

        if (this.demoW > 0) {
            this.drawDemo(guiGraphics);
        }

        if (!this.error.isEmpty()) {
            MenuInk.label(guiGraphics, this.f_96547_, this.error, this.frameX + 125, this.footY + 6, this.frameW - 137, MenuInk.ALERT);
        }

        super.m_88315_(guiGraphics, i, j, f);
    }

    private void drawControls(GuiGraphics guiGraphics) {
        ControlGuide.draw(this, this.mainX, this.bodyY, this.mainW, this.bodyH, guiGraphics, this.f_96547_);
    }

    private void drawDemo(GuiGraphics guiGraphics) {
        MenuInk.panel(guiGraphics,this.demoX,this.bodyY,this.demoW,this.bodyH,MenuInk.PANEL,MenuInk.LINE);
        MenuInk.label(
            guiGraphics,
            this.f_96547_,
            this.tab == 1 ? "УЧЕБНЫЙ СТЕНД / КПК" : "УЧЕБНЫЙ СТЕНД / ВОЛНА",
            this.demoX + 8,
            this.bodyY + 10,
            this.demoW - 16,
            MenuInk.PAPER
        );
        if (this.footY - this.bodyY >= 128) {
            int i = this.demoX + 10;
            int j = this.bodyY + 27;
            int k = this.demoW - 20;
            int l = this.footY - j - 52;
            guiGraphics.m_280509_(i, j, i + k, j + l, -14535639);

            for (int m = i + 8; m < i + k; m += 12) {
                guiGraphics.m_280315_(m, j, j + l - 1, -13612998);
            }

            for (int v = j + 8; v < j + l; v += 12) {
                guiGraphics.m_280656_(i, i + k - 1, v, -13612998);
            }

            if (this.tab == 1) {
                int x = k / 6;
                TerminalUi.panel(guiGraphics, i + x, j + 4, k - 2 * x, l - 8, -13616589, -4274505);
                int y = i + x + 6;
                int ba = j + 9;
                int bb = k - 2 * x - 12;
                int p = l - 18;
                guiGraphics.m_280509_(y, ba, y + bb, ba + p, -14535639);
                street(guiGraphics, y, ba, bb, p, -4742544);
                int bc = y + bb / 2;
                int bd = ba + p / 2;
                guiGraphics.m_280637_(bc - 10, bd - 8, 20, 16, -614066);
                guiGraphics.m_280509_(bc - 2, bd - 2, bc + 3, bd + 3, -614066);
                MenuInk.label(guiGraphics, this.f_96547_, "КАРТА / НАВОДКИ", y + 4, ba + 3, bb - 8, MenuInk.QUIET);
                MenuInk.label(guiGraphics, this.f_96547_, "Колёсико меняет масштаб карты.", i, this.footY - 20, k, MenuInk.PAPER);
            } else {
                street(guiGraphics, i, j, k, l, -8947862);
                int w = i + k / 2;
                int n = j + l / 2;
                guiGraphics.m_280509_(w - 10, n - 8, w + 10, n + 7, this.scene == 1 ? -7183042 : -9143198);

                for (int o = 0; o < 6; o++) {
                    guiGraphics.m_280509_(w - 5 - o, n - 12 + o, w + 6 + o, n - 11 + o, this.scene == 1 ? -614066 : -5394291);
                }

                guiGraphics.m_280509_(i + k / 5, j + l / 5, i + k / 5 + 12, j + l / 5 + 9, -9864865);
                guiGraphics.m_280509_(i + 3 * k / 4, j + 2 * l / 3, i + 3 * k / 4 + 13, j + 2 * l / 3 + 9, -9864865);
                int z = this.scene == 0 ? -5334923 : (this.scene == 1 ? -614066 : -8285312);
                guiGraphics.m_280637_(w - k / 8, n - l / 4, k / 4, l / 2, z);
                if (this.scene == 1) {
                    double d = Math.min(1.0, (System.nanoTime() - this.sceneSince) / 1.7E9);

                    for (int q = 0; q < 5; q++) {
                        int r = (q % 2 == 0 ? 1 : -1) * (k / 6 + q * 3);
                        int s = (q - 2) * Math.max(3, l / 13);
                        int t = w + (int)(r * (1.0 - d * 0.55));
                        int u = n + s;
                        guiGraphics.m_280509_(t - 1, u - 1, t + 2, u + 2, -1604764);
                    }
                }

                MenuInk.label(guiGraphics, this.f_96547_, PHASES[this.scene], i, this.footY - 43, k, MenuInk.PAPER);
                MenuInk.label(guiGraphics, this.f_96547_, this.scene + 1 + " / 3", this.demoX + 70, this.footY - 22, this.demoW - 78, MenuInk.PAPER);
            }
        }
    }

    private static void street(GuiGraphics guiGraphics, int i, int j, int k, int l, int m) {
        if (l >= 8) {
            for (int n = 0; n < k; n++) {
                int o = j + l - 4 - n * (l - 7) / Math.max(1, k - 1);
                guiGraphics.m_280509_(i + n, o, i + n + 1, o + 3, m);
            }
        }
    }

    @Override
    public boolean m_7043_() {
        return false;
    }

    @Override
    public void m_7379_() {
        this.token = null;
        Minecraft.m_91087_().m_91152_(this.back);
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        return this.tab == 1 && ControlGuide.key(this, this.mainX, this.bodyY, this.mainW, this.bodyH, i, j, k) ? true : super.m_7933_(i, j, k);
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        return this.tab == 1 && ControlGuide.wheel(this, this.mainX, this.bodyY, this.mainW, this.bodyH, d, e, f) ? true : super.m_6050_(d, e, f);
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        return this.tab == 1 && ControlGuide.mouse(this, this.mainX, this.bodyY, this.mainW, this.bodyH, d, e, i) ? true : super.m_6375_(d, e, i);
    }

    static final class Transition extends Screen {
        private final LaunchCurtain curtain = new LaunchCurtain();
        private final Screen previous;
        private final String stage;
        private final String packet;
        private final JsonObject payload;
        private final long begin = System.nanoTime();

        Transition(Screen screen, String string, String string1, JsonObject jsonObject) {
            super(Component.m_237113_("Вход в выживание"));
            this.previous = screen;
            this.stage = string;
            this.packet = string1;
            this.payload = jsonObject;
        }

        private long elapsed() {
            return (System.nanoTime() - this.begin) / 1000000L;
        }

        @Override
        public void m_86600_() {
            long l = this.elapsed();
            if (this.curtain.takeSend(l)) {
                Net.toServer(this.packet, this.payload.toString());
            }

            this.curtain.tick(l);
            if (this.curtain.finished(l)) {
                Minecraft.m_91087_().m_91152_(null);
            } else if (this.curtain.timedOut(l)) {
                this.fail("Сервер не подтвердил запуск. Проверьте состояние через меню мода.");
            }
        }

        void result(JsonObject jsonObject) {
            if (this.curtain.acceptsResult() && this.stage.equals(jsonObject.get("stage").getAsString())) {
                String string = jsonObject.get("error").getAsString();
                if (!string.isEmpty()) {
                    this.fail(string);
                } else {
                    this.curtain.acknowledge();
                }
            }
        }

        private void fail(String string) {
            if (this.previous instanceof SelectScreen selectScreen) {
                selectScreen.launchError(string);
            }

            Minecraft.m_91087_().m_91152_(this.previous);
        }

        @Override
        public void m_88315_(GuiGraphics guiGraphics, int j, int k, float f) {
            long elapsed=this.elapsed();
            int alpha=this.curtain.opacity(elapsed);
            int mid=this.f_96543_/2, cy=this.f_96544_/2;
            int w=Math.min(210,this.f_96543_-26);
            FieldInk.rect(guiGraphics,0,0,this.f_96543_,this.f_96544_,alpha<<24 | 0x101711);
            FieldInk.contours(guiGraphics,0,cy-84,this.f_96543_,168,(alpha/4)<<24 | 0x899f7c);
            if (alpha>10 && w>110) {
                int gold=alpha<<24 | 0xffbc60, white=alpha<<24 | 0xf1f2df;
                FieldInk.icon(guiGraphics,FieldAtlas.MARK,mid-16,cy-47,32,gold);
                FieldInk.center(guiGraphics,"SHOOTER MODE",mid,cy-8,w,14,white,true);
                FieldInk.center(guiGraphics,elapsed<3000?"Подготовка снаряжения":"Вход в мир",mid,cy+19,w,7.5f,white,false);
                FieldInk.rect(guiGraphics,mid-w/2,cy+38,w,1,alpha<<24 | 0x455240);
                int sweep=(int)((w-38)*(.5-.5*Math.cos(elapsed*.0029)));
                FieldInk.rect(guiGraphics,mid-w/2+sweep,cy+38,38,1,gold);
            }
            guiGraphics.m_280262_();
            this.curtain.rendered(alpha);
}

        @Override
        public boolean m_7043_() {
            return false;
        }

        @Override
        public boolean m_6913_() {
            return false;
        }
    }
}
