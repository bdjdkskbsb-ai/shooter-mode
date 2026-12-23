package dev.shootermode.survival.device.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.journal.PdaChatRoom;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class PdaChatPanel {
    private final PdaMapScreen screen;
    private final String token = UUID.randomUUID().toString();
    private List<PdaChatPanel.Line> lines = List.of();
    private List<PdaChatPanel.Draw> drawn = List.of();
    private String draft = "";
    private String problem = "";
    private EditBox edit;
    private Button submit;
    private boolean chat = true;
    private boolean ready;
    private boolean dirty = true;
    private boolean shown;
    private long revision = -1L;
    private int frames;
    private int nextPoll;
    private int req;
    private int pending = -1;
    private int pendingUntil;
    private int offset;
    private int oldWidth = -1;
    private int lastScrollMax;
    private PdaSwitch smSections;

    PdaChatPanel(PdaMapScreen pdaMapScreen) {
        this.screen = pdaMapScreen;
    }

    static Component tr(String string) {
        return Component.m_237115_("gui.shootermode.pda." + string);
    }

    private static String text(JsonObject jsonObject, String string) {
        JsonElement jsonElement = jsonObject.get(string);
        return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString() ? jsonElement.getAsString() : "";
    }

    private static long number(JsonObject jsonObject, String string) {
        JsonElement jsonElement = jsonObject.get(string);
        return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber() ? jsonElement.getAsLong() : -1L;
    }

    void setup() {
        int i = this.screen.viewY + this.screen.viewH + 8;
        PdaChatAccess.Widths widths = PdaChatAccess.footer(this.screen.viewW);
        int j = this.screen.viewW - widths.chat() - 2;
        int k = Math.max(15, Math.min(53, j / 3));
        int l = Math.max(1, j - k - 2);
        EditBox editBox = new EditBox(this.screen.pdaFont(), this.screen.viewX, i, l, 18, tr("chat_message"));
        editBox.m_94199_(160);
        editBox.m_257771_(tr("chat_message"));
        editBox.m_94202_(DeviceSkin.INK);
        editBox.m_94205_(DeviceSkin.MUTED);
        editBox.m_94144_(this.draft);
        editBox.m_94186_(this.pending < 0);
        editBox.m_94151_(string -> {
            this.draft = string;
            this.refresh();
        });
        this.edit = editBox;
        this.submit = DeviceSkin.key(tr("chat_send"), button -> this.send(), this.screen.viewX + l + 2, i, k, 18);
        this.screen.pdaAddWidget(this.edit);
        this.screen.pdaAddWidget(this.submit);
        this.dirty = true;
        this.smSections = PdaSwitch.install(this.screen);
    }

    private boolean allowed() {
        return PdaPlayerChat.allowed(Minecraft.m_91087_());
    }

    boolean showChat() {
        return this.chat && this.screen.pdaComms();
    }

    void refresh() {
        if (this.edit != null && this.submit != null && this.screen.playerChat != null) {
            boolean bl = this.screen.pdaComms();
            boolean bl1 = this.showChat();
            boolean bl2 = bl1 && this.allowed() && this.ready;
            if (bl1 != this.shown) {
                this.shown = bl1;
                this.nextPoll = this.frames;
            }

            this.edit.m_94194_(bl1);
            this.edit.f_93623_ = bl2;
            this.submit.f_93624_ = bl1;
            this.submit.f_93623_ = bl2 && this.pending < 0 && !this.draft.isBlank();
            if (!bl2 && this.screen.m_7222_() == this.edit) {
                this.screen.m_7522_(null);
            }

            this.screen.playerChat.f_93623_ = bl;
            this.screen.playerChat.m_93666_(tr(this.chat ? "chat_intercepts" : "player_chat"));
            if (bl && this.chat) {
                this.screen.commPrev.f_93624_ = this.screen.commNext.f_93624_ = this.screen.commReplay.f_93624_ = false;
            }

            PdaSwitch.refresh(this.smSections);
        } else {
            PdaSwitch.refresh(this.smSections);
        }
    }

    static void toggle(PdaMapScreen pdaMapScreen, Minecraft minecraft) {
        pdaMapScreen.pdaChat.chat = !pdaMapScreen.pdaChat.chat;
        pdaMapScreen.playerChat.m_257544_(Tooltip.m_257550_(tr(pdaMapScreen.pdaChat.chat ? "chat_intercepts_hint" : "chat_channel_hint")));
        pdaMapScreen.refreshControls();
    }

    void tick() {
        this.frames++;
        if (this.pending >= 0 && this.frames >= this.pendingUntil) {
            this.pending = -1;
            this.problem = "timeout";
            if (this.edit != null) {
                this.edit.m_94186_(true);
            }

            this.refresh();
        }

        if (this.showChat() && this.allowed()) {
            this.edit.m_94120_();
            if (this.frames >= this.nextPoll) {
                this.nextPoll = this.frames + 30;
                this.transmit("pdaChatRead", ++this.req, null);
            }
        } else {
            if (this.showChat() && (!this.lines.isEmpty() || this.ready)) {
                this.lines = List.of();
                this.ready = false;
                this.dirty = true;
                this.revision = -1L;
            }
        }
    }

    private void transmit(String string, int i, String string1) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("a", string);
        jsonObject.addProperty("req", i);
        jsonObject.addProperty("token", this.token);
        jsonObject.addProperty("seen", this.revision);
        if (string1 != null) {
            jsonObject.addProperty("text", string1);
        }

        Net.toServer("journal", jsonObject.toString());
    }

    void send() {
        if (this.showChat() && this.allowed() && this.ready && this.pending < 0) {
            String string = PdaChatRoom.scrub(this.draft);
            if (string.isEmpty()) {
                this.problem = "invalid";
            } else {
                if (!this.draft.equals(string)) {
                    this.edit.m_94144_(string);
                }

                this.pending = ++this.req;
                this.pendingUntil = this.frames + 180;
                this.problem = "";
                this.edit.m_94186_(false);
                this.transmit("pdaChatSend", this.pending, string);
                this.refresh();
            }
        }
    }

    boolean key(int i) {
        if (!this.showChat() || this.edit == null || this.screen.m_7222_() != this.edit || i != 257 && i != 335) {
            return false;
        } else {
            this.send();
            return true;
        }
    }

    static boolean receiveJournal(JsonObject jsonObject) {
        if (!jsonObject.has("pdaChat")) {
            return false;
        } else {
            if (Minecraft.m_91087_().f_91080_ instanceof PdaMapScreen pdaMapScreen) {
                pdaMapScreen.pdaChat.receive(jsonObject);
            }

            return true;
        }
    }

    private void receive(JsonObject jsonObject) {
        if (this.token.equals(text(jsonObject, "pdaChat")) && this.allowed()) {
            try {
                String string = text(jsonObject, "kind");
                String string1 = text(jsonObject, "problem");
                long l = number(jsonObject, "revision");
                if (l < 0L) {
                    this.ready = false;
                    this.revision = -1L;
                    this.lines = List.of();
                    this.dirty = true;
                    this.problem = string1;
                } else if (l >= this.revision) {
                    this.ready = true;
                    if (jsonObject.has("messages") && jsonObject.get("messages").isJsonArray()) {
                        JsonArray jsonArray = jsonObject.getAsJsonArray("messages");
                        ArrayList arrayList = new ArrayList(Math.min(32, jsonArray.size()));

                        for (int i = Math.max(0, jsonArray.size() - 32); i < jsonArray.size(); i++) {
                            JsonElement jsonElement = jsonArray.get(i);
                            if (jsonElement.isJsonObject()) {
                                JsonObject jsonObject1 = jsonElement.getAsJsonObject();

                                UUID uUID;
                                try {
                                    uUID = UUID.fromString(text(jsonObject1, "uuid"));
                                } catch (IllegalArgumentException illegalArgumentException) {
                                    continue;
                                }

                                String string2 = text(jsonObject1, "name");
                                String string3 = PdaChatRoom.scrub(text(jsonObject1, "text"));
                                if (!string2.isEmpty() && string2.length() <= 32 && !string3.isEmpty()) {
                                    arrayList.add(new PdaChatPanel.Line(uUID, string2, string3));
                                }
                            }
                        }

                        this.lines = List.copyOf(arrayList);
                        this.dirty = true;
                    }

                    this.revision = l;
                    if (this.problem.equals("scope")) {
                        this.problem = "";
                    }
                }

                long m = number(jsonObject, "req");
                if (m == this.pending && ("sent".equals(string) || "error".equals(string))) {
                    this.pending = -1;
                    this.problem = string1;
                    this.edit.m_94186_(true);
                    if (string.equals("sent")) {
                        this.edit.m_94144_("");
                    }
                }

                this.refresh();
            } catch (RuntimeException runtimeException) {
            }
        }
    }

    boolean scroll(double d, double e, double f) {
        if (this.showChat()
            && f != 0.0
            && !(d < this.screen.viewX)
            && !(e < this.screen.viewY)
            && !(d >= this.screen.viewX + this.screen.viewW)
            && !(e >= this.screen.viewY + this.screen.viewH)) {
            this.offset = Math.max(0, Math.min(this.lastScrollMax, this.offset + (f > 0.0 ? 3 : -3)));
            return true;
        } else {
            return false;
        }
    }

    void draw(GuiGraphics guiGraphics) {
        Font font = this.screen.pdaFont();
        int i = this.screen.viewX;
        int j = this.screen.viewY;
        int k = this.screen.viewW;
        int l = this.screen.viewH;
        boolean bl = this.allowed();
        if (this.dirty || this.oldWidth != k || this.frames % 30 == 0) {
            this.refreshLines(font, k);
        }

        DeviceSkin.topRail(guiGraphics, i + 3, j + 3, k - 6, false);
        guiGraphics.m_280056_(font, font.m_92834_(tr("chat_title").getString(), k - 18), i + 8, j + 7, DeviceSkin.AMBER, false);
        String string = !bl
            ? "disabled"
            : (this.pending >= 0 ? "sending" : (!this.problem.isEmpty() ? this.problem : (!this.ready ? "loading" : (this.drawn.isEmpty() ? "empty" : ""))));
        int m = j + 21;
        int n = j + l - 4;
        if (m < n) {
            guiGraphics.m_280588_(i + 1, m, i + k - 1, n);

            try {
                if (!string.isEmpty()) {
                    guiGraphics.m_280554_(font, tr("chat_" + string), i + 7, m, Math.max(1, k - 14), DeviceSkin.MUTED);
                    m += 20;
                }

                if (bl && m < n) {
                    int o = (n - m) / 10;
                    this.lastScrollMax = Math.max(0, this.drawn.size() - o);
                    this.offset = Math.min(this.lastScrollMax, this.offset);
                    int p = this.drawn.size() - this.offset;
                    int q = Math.max(0, p - o);
                    int r = n - (p - q) * 10;

                    for (int s = q; s < p; r += 10) {
                        PdaChatPanel.Draw draw = this.drawn.get(s);
                        guiGraphics.m_280649_(font, draw.text(), i + 7, r, draw.color(), false);
                        s++;
                    }

                    if (this.lastScrollMax > 0) {
                        int t = m + (n - m - 4) * (this.lastScrollMax - this.offset) / this.lastScrollMax;
                        guiGraphics.m_280509_(i + k - 4, t, i + k - 2, t + 4, DeviceSkin.AMBER);
                    }

                    return;
                }
            } finally {
                guiGraphics.m_280618_();
            }
        }
    }

    private void refreshLines(Font font, int i) {
        ArrayList arrayList = new ArrayList();

        for (PdaChatPanel.Line line : this.lines) {
            if (!Minecraft.m_91087_().m_91266_().m_100684_(line.sender())) {
                for (FormattedCharSequence formattedCharSequence : font.m_92923_(Component.m_237113_(line.name() + ": " + line.text()), Math.max(1, i - 16))) {
                    arrayList.add(new PdaChatPanel.Draw(formattedCharSequence, DeviceSkin.INK));
                }
            }
        }

        this.drawn = List.copyOf(arrayList);
        this.oldWidth = i;
        this.dirty = false;
    }

    private record Draw(FormattedCharSequence text, int color) {
    }

    private record Line(UUID sender, String name, String text) {
    }
}
