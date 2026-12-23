package dev.shootermode.survival.device.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.OutpostRadioDial;
import dev.shootermode.survival.device.RadioTuning;
import dev.shootermode.survival.device.SurvivalDevices;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

abstract class DeviceScreen extends Screen {
    private static final int BORDER = DeviceSkin.TRACK;
    private static final int INK = DeviceSkin.INK;
    private static final int DIM = DeviceSkin.MUTED;
    private static final int ACCENT = DeviceSkin.ICE;
    protected int left;
    protected int top;
    protected int panelWidth;
    protected int panelHeight;
    protected int scroll;
    protected int maxScroll;

    DeviceScreen(String string) {
        super(tr(string));
    }

    static Component tr(String string, Object... objects) {
        return Component.m_237110_("gui.shootermode.device." + string, objects);
    }

    @Override
    public boolean m_7043_() {
        return false;
    }

    @Override
    protected void m_7856_() {
        this.panelWidth = Math.min(318, this.f_96543_ - 12);
        this.panelHeight = Math.min(200, this.f_96544_ - 12);
        this.left = (this.f_96543_ - this.panelWidth) / 2;
        this.top = (this.f_96544_ - this.panelHeight) / 2;
    }

    @Override
    public final void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.m_280273_(guiGraphics);
        DeviceSkin.panel(guiGraphics, this.left, this.top, this.panelWidth, this.panelHeight, true);
        DeviceSkin.topRail(guiGraphics, this.left + 10, this.top + 8, this.panelWidth - 20, true);
        DeviceSkin.well(guiGraphics, this.left + 7, this.top + 26, this.panelWidth - 14, this.panelHeight - this.footerHeight() - 26, true);
        guiGraphics.m_280614_(this.f_96547_, this.f_96539_, this.left + 16, this.top + 12, DeviceSkin.INK, false);
        DeviceSkin.card(guiGraphics,this.left+this.panelWidth-34,this.top+10,22,11,DeviceSkin.SELECTED,DeviceSkin.EDGE,3);
        guiGraphics.m_280056_(this.f_96547_, "RX", this.left + this.panelWidth - 28, this.top + 12, DeviceSkin.ICE, false);
        this.drawDisplay(guiGraphics);
        super.m_88315_(guiGraphics, i, j, f);
    }

    protected abstract void drawDisplay(GuiGraphics guiGraphics);

    protected int footerHeight() {
        return 34;
    }

    protected void print(GuiGraphics guiGraphics, Component component, int i, int j) {
        List list = this.f_96547_.m_92923_(component, Math.max(1, this.panelWidth - 24));
        if (!list.isEmpty()) {
            guiGraphics.m_280649_(this.f_96547_, (FormattedCharSequence)list.get(0), this.left + 12, i, j, false);
        }
    }

    protected void paragraph(GuiGraphics guiGraphics, Component component, int i) {
        List list = this.f_96547_.m_92923_(component, Math.max(1, this.panelWidth - 27));
        int j = Math.max(0, (this.top + this.panelHeight - this.footerHeight() - 2 - i) / 10);
        this.maxScroll = Math.max(0, list.size() - j);
        this.scroll = Math.min(this.scroll, this.maxScroll);

        for (int k = 0; k < j && this.scroll + k < list.size(); k++) {
            guiGraphics.m_280649_(this.f_96547_, (FormattedCharSequence)list.get(this.scroll + k), this.left + 12, i + k * 10, DeviceSkin.INK, false);
        }

        if (this.maxScroll > 0) {
            int l = this.top + this.panelHeight - this.footerHeight() - 4;
            if (l > i + 6) {
                int m = this.left + this.panelWidth - 12;
                guiGraphics.m_280509_(m, i, m + 1, l, DeviceSkin.TRACK);
                int n = i + (l - i - 5) * this.scroll / this.maxScroll;
                guiGraphics.m_280509_(m, n, m + 2, n + 5, DeviceSkin.ICE);
            }
        }
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        if (this.maxScroll > 0
            && d >= this.left
            && d <= this.left + this.panelWidth
            && e >= this.top + 26
            && e <= this.top + this.panelHeight - this.footerHeight()
            && f != 0.0) {
            this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll + (f > 0.0 ? -1 : 1)));
            return true;
        } else {
            return super.m_6050_(d, e, f);
        }
    }

    protected Button button(Component component, int i, int j, OnPress onPress) {
        return this.bottomButton(component, i, j, 26, onPress);
    }

    protected Button bottomButton(Component component, int i, int j, int k, OnPress onPress) {
        return this.m_142416_(DeviceSkin.key(component, onPress, i, this.top + this.panelHeight - k, j, 18));
    }

    static final class Pda extends DeviceScreen {
        private final List<SurvivalDevices.Clue> messages;
        private int index;
        private Button prev;
        private Button next;

        Pda(List<SurvivalDevices.Clue> list) {
            super("pda_title");
            this.messages = list;
        }

        @Override
        protected void m_7856_() {
            super.m_7856_();
            int i = (this.panelWidth - 24) / 2;
            this.prev = this.button(tr("previous"), this.left + 9, i, button -> this.move(-1));
            this.next = this.button(tr("next"), this.left + this.panelWidth - 9 - i, i, button -> this.move(1));
            this.update();
        }

        private void move(int i) {
            int j = this.index + i;
            if (j >= 0 && j < this.messages.size()) {
                this.index = j;
                this.scroll = 0;
                this.update();
            }
        }

        private void update() {
            this.prev.f_93623_ = this.index > 0;
            this.next.f_93623_ = this.index + 1 < this.messages.size();
        }

        @Override
        protected void drawDisplay(GuiGraphics guiGraphics) {
            if (this.messages.isEmpty()) {
                this.paragraph(guiGraphics, tr("empty_pda"), this.top + 34);
            } else {
                SurvivalDevices.Clue clue = this.messages.get(this.index);
                this.print(guiGraphics, tr("message_index", this.index + 1, this.messages.size()), this.top + 34, DeviceSkin.MUTED);
                this.print(guiGraphics, Component.m_237113_(clue.title()).m_130940_(ChatFormatting.BOLD), this.top + 47, DeviceSkin.ICE);
                this.paragraph(guiGraphics, Component.m_237113_(clue.body()), this.top + 61);
            }
        }
    }

    static final class Radio extends DeviceScreen {
        private int channel = 1;
        private int tune = 400;
        private int strength;
        private int outstanding = -1;
        private int waitingTicks;
        private int ticks;
        private boolean locked;
        private boolean listenPending;
        private boolean sentListen;
        private String id = "";
        private String transcript = "";
        private String status = "radio_waiting";
        private String listenStatus = "";
        private String quality = "none";
        private Button replay;
        private String clip = "";

        Radio() {
            super("radio_title");
        }

        @Override
        protected int footerHeight() {
            return 53;
        }

        @Override
        protected void m_7856_() {
            super.m_7856_();
            int i = (this.panelWidth - 22) / 4;
            this.bottomButton(Component.m_237113_("-1.0"), this.left + 8, i, 46, button -> this.step(-10));
            this.bottomButton(Component.m_237113_("-0.1"), this.left + 10 + i, i, 46, button -> this.step(-1));
            this.bottomButton(Component.m_237113_("+0.1"), this.left + 12 + i * 2, i, 46, button -> this.step(1));
            this.bottomButton(Component.m_237113_("+1.0"), this.left + 14 + i * 3, i, 46, button -> this.step(10));
            int j = Math.max(25, Math.min(78, (this.panelWidth - 30) / 4));
            this.button(tr("channel_back"), this.left + 8, j, button -> this.changeChannel(-1));
            this.button(tr("channel_next"), this.left + 10 + j, j, button -> this.changeChannel(1));
            int k = 12 + 2 * j;
            this.replay = this.button(tr("listen"), this.left + k, this.panelWidth - k - 8, button -> this.listen());
            this.updateReplay();
        }

        private void step(int i) {
            this.tune = RadioTuning.wrap(this.tune + i);
            this.adjust();
        }

        private void changeChannel(int i) {
            this.channel = OutpostRadioDial.wrapDeviceChannel(this.channel + i);
            this.adjust();
        }

        private void adjust() {
            this.outstanding = -1;
            this.waitingTicks = 0;
            this.listenPending = false;
            this.sentListen = false;
            this.status = "radio_waiting";
            this.listenStatus = "";
            this.locked = false;
            this.strength = 0;
            this.quality = "none";
            this.transcript = "";
            this.clip = "";
            this.id = "";
            this.scroll = 0;
            this.stopAudio();
            this.updateReplay();
        }

        @Override
        public void m_86600_() {
            this.ticks++;
            if (this.outstanding >= 0 && ++this.waitingTicks >= 24) {
                this.outstanding = -1;
                if (this.sentListen) {
                    this.listenStatus = "radio_timeout";
                    this.sentListen = false;
                    this.updateReplay();
                } else if (!this.listenPending && this.transcript.isEmpty()) {
                    this.status = "radio_timeout";
                }
            }

            if (this.ticks % 5 == 0 && this.outstanding < 0) {
                this.request();
            }
        }

        private void request() {
            JsonObject jsonObject = new JsonObject();
            this.outstanding = DeviceClient.nextRadioToken();
            this.waitingTicks = 0;
            this.sentListen = this.listenPending;
            this.listenPending = false;
            jsonObject.addProperty("seq", this.outstanding);
            jsonObject.addProperty("channel", this.channel);
            jsonObject.addProperty("tune", this.tune);
            jsonObject.addProperty("listen", this.sentListen);
            Net.toServer("survivalRadio", jsonObject.toString());
        }

        void receive(JsonObject jsonObject) {
            try {
                if (this.outstanding < 0 || this.outstanding != jsonObject.get("seq").getAsInt()) {
                    return;
                }

                int i = jsonObject.get("channel").getAsInt();
                if (i != this.channel) {
                    return;
                }

                int j = jsonObject.get("tune").getAsInt();
                if (j != this.tune) {
                    return;
                }

                boolean bl = jsonObject.get("locked").getAsBoolean();
                String string = bl ? jsonObject.get("id").getAsString() : "";
                String string1 = this.sentListen && bl && jsonObject.has("transcript") ? jsonObject.get("transcript").getAsString() : "";
                if (string1.length() > 1024 || string.length() > 36) {
                    return;
                }

                String string2 = safeStatus(jsonObject.get("status").getAsString());
                String string4 = jsonObject.get("quality").getAsString();

                String string3 = switch (string4) {
                    case "weak" -> "weak";
                    case "good" -> "good";
                    case "excellent" -> "excellent";
                    default -> "none";
                };
                if (bl != (string3.equals("good") || string3.equals("excellent"))) {
                    return;
                }

                int k = Math.max(0, Math.min(100, jsonObject.get("strength").getAsInt()));
                if ((!string.equals(this.id) || bl != this.locked) && !saved(this.listenStatus)) {
                    this.scroll = 0;
                    this.stopAudio();
                    this.transcript = "";
                    if (!this.sentListen && !this.listenPending) {
                        this.listenStatus = "";
                    }
                }

                this.outstanding = -1;
                this.locked = bl;
                this.strength = k;
                this.quality = string3;
                this.id = string;
                if (this.sentListen) {
                    this.listenStatus = string2;
                    this.transcript = string1;
                    this.scroll = 0;
                    this.clip = jsonObject.has("clip") ? jsonObject.get("clip").getAsString() : "";
                    if (FieldRadioAudio.known(this.clip) && !this.transcript.isEmpty() && saved(this.listenStatus)) {
                        FieldRadioAudio.playRadio(this.clip, true);
                        if (this.f_96541_.f_91074_ != null) {
                            this.f_96541_.f_91074_.m_5661_(Component.m_237115_("gui.shootermode.device.intercept_received"), true);
                        }
                    } else if (this.transcript.isEmpty() && (this.listenStatus.equals("radio_weak") || this.listenStatus.equals("radio_no_signal"))) {
                        FieldRadioAudio.playRadio("", false);
                    }

                    this.sentListen = false;
                } else {
                    this.status = string2;
                    if ((this.listenStatus.equals("radio_weak") || this.listenStatus.equals("radio_no_signal") || this.listenStatus.equals("radio_unavailable"))
                        && !this.listenStatus.equals(this.status)) {
                        this.listenStatus = "";
                    }
                }

                this.updateReplay();
            } catch (RuntimeException runtimeException) {
            }
        }

        private static String safeStatus(String string) {
            return switch (string) {
                case "radio_unavailable", "radio_good", "radio_excellent", "radio_weak", "radio_no_signal", "radio_saved_wide", "radio_saved_near", "radio_saved_exact", "radio_not_saved", "radio_already_saved", "radio_post_ready", "radio_post_reply" -> string;
                default -> "radio_unavailable";
            };
        }

        private static boolean saved(String string) {
            return string.equals("radio_saved_wide")
                || string.equals("radio_saved_near")
                || string.equals("radio_saved_exact")
                || string.equals("radio_post_reply");
        }

        private void listen() {
            if (this.f_96541_ != null && !this.listenPending && !this.sentListen) {
                if (saved(this.listenStatus) && !this.transcript.isEmpty() && FieldRadioAudio.known(this.clip)) {
                    FieldRadioAudio.replay(this.clip);
                } else {
                    this.stopAudio();
                    this.listenPending = true;
                    this.listenStatus = "radio_decoding";
                    this.transcript = "";
                    this.scroll = 0;
                    this.updateReplay();
                }
            }
        }

        private void updateReplay() {
            if (this.replay != null) {
                this.replay.f_93623_ = !this.listenPending && !this.sentListen;
                this.replay.m_93666_(tr(saved(this.listenStatus) && FieldRadioAudio.known(this.clip) ? "replay" : "listen"));
            }
        }

        private void stopAudio() {
            FieldRadioAudio.stop(this);
        }

        @Override
        public void m_7861_() {
            this.stopAudio();
            super.m_7861_();
        }

        @Override
        protected void drawDisplay(GuiGraphics guiGraphics) {
            this.print(guiGraphics, tr("channel_frequency", this.channel, this.tune / 10 + "." + this.tune % 10), this.top + 33, DeviceSkin.ICE);
            int i = this.left + 12;
            int j = this.panelWidth - 24;
            int k = this.top + 45;
            guiGraphics.m_280509_(i, k, i + j, k + 3, DeviceSkin.TRACK);
            guiGraphics.m_280509_(i, k, i + j * this.strength / 100, k + 3, DeviceSkin.ICE);
            String string = this.quality;

            this.print(guiGraphics, tr(switch (string) {
                case "excellent" -> "excellent";
                case "good" -> "good";
                case "weak" -> "weak";
                default -> "static";
            }), this.top + 52, DeviceSkin.MUTED);
            MutableComponent mutableComponent = tr(this.listenStatus.isEmpty() ? this.status : this.listenStatus).m_6881_();
            if (!this.transcript.isEmpty()) {
                mutableComponent.m_130946_("\n\n").m_7220_(Component.m_237113_(this.transcript));
            }

            this.paragraph(guiGraphics, mutableComponent, this.top + 65);
        }
    }
}
