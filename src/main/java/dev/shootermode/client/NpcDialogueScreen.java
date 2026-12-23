package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.client.FieldRadioAudio;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

final class NpcDialogueScreen extends Screen {
    private String ticket;
    private String speaker;
    private String faction;
    private String line;
    private String detail;
    private int entity;
    private int boxX;
    private int boxY;
    private int boxW;
    private int boxH;
    private int speechW;
    private int noteX;
    private int noteW;
    private int lineOffset;
    private boolean waiting;
    private final long openedAt = System.nanoTime();
    private List<NpcDialogueScreen.Choice> choices = List.of();
    private final List<Button> actions = new ArrayList<>();

    private NpcDialogueScreen(JsonObject jsonObject) {
        super(Component.m_237113_("Разговор"));
        this.read(jsonObject);
    }

    private void read(JsonObject jsonObject) {
        this.ticket = jsonObject.get("ticket").getAsString();
        this.speaker = jsonObject.get("name").getAsString();
        this.faction = jsonObject.get("faction").getAsString();
        this.line = jsonObject.get("line").getAsString();
        this.detail = jsonObject.get("detail").getAsString();
        this.entity = jsonObject.get("entity").getAsInt();
        ArrayList arrayList = new ArrayList();

        for (JsonElement jsonElement : jsonObject.getAsJsonArray("choices")) {
            JsonObject jsonObject1 = jsonElement.getAsJsonObject();
            if (arrayList.size() >= 7) {
                break;
            }

            arrayList.add(new NpcDialogueScreen.Choice(jsonObject1.get("id").getAsString(), jsonObject1.get("label").getAsString()));
        }

        this.choices = List.copyOf(arrayList);
        this.waiting = false;
        this.lineOffset = 0;
    }

    static void receive(Minecraft minecraft, JsonObject jsonObject) {
        if (jsonObject.has("close")) {
            if (minecraft.f_91080_ instanceof NpcDialogueScreen npcDialogueScreen1 && npcDialogueScreen1.ticket.equals(jsonObject.get("close").getAsString())) {
                minecraft.m_91152_(null);
            }
        } else if (minecraft.f_91074_ != null && minecraft.f_91073_ != null) {
            String string = jsonObject.get("parent").getAsString();
            if (minecraft.f_91080_ instanceof NpcDialogueScreen npcDialogueScreen && npcDialogueScreen.ticket.equals(string)) {
                npcDialogueScreen.read(jsonObject);
                npcDialogueScreen.m_232761_();
                npcDialogueScreen.murmur();
            } else if (minecraft.f_91080_ == null && string.isEmpty()) {
                NpcDialogueScreen npcDialogueScreen2 = new NpcDialogueScreen(jsonObject);
                minecraft.m_91152_(npcDialogueScreen2);
                npcDialogueScreen2.murmur();
            }
        }
    }

    @Override
    protected void m_7856_() {
        this.boxW = Math.min(580, this.f_96543_ - 16);
        this.boxX = (this.f_96543_ - this.boxW) / 2;
        this.noteW = !this.detail.isBlank() && this.boxW >= 340 ? Math.min(190, this.boxW / 3) : 0;
        this.speechW = this.boxW - (this.noteW == 0 ? 0 : this.noteW + 6);
        this.noteX = this.boxX + this.speechW + 6;
        int i = this.noteW == 0 && !this.detail.isBlank() ? Math.min(3, this.wrapped(this.detail, this.speechW - 26).size()) : 0;
        int j = Math.min(4, Math.max(2, this.wrapped(this.line, this.speechW - 26).size()));
        int k = 31 + (j + i) * 10 + (this.choices.size() + 1) * 19 + 8;
        this.boxH = Math.min(this.f_96544_ - 12, k);
        this.boxY = this.f_96544_ - this.boxH - 10;
        this.actions.clear();
        int l = this.boxY + this.boxH - (this.choices.size() + 1) * 19 - 6;

        for (int m = 0; m < this.choices.size(); m++) {
            NpcDialogueScreen.Choice choice = this.choices.get(m);
            String string = m + 1 + "  " + choice.label();
            Button button = this.m_142416_(MenuInk.button(this.boxX + 8, l + m * 19, this.speechW - 16, 17, string, false, false, () -> this.choose(choice)));
            button.m_257544_(Tooltip.m_257550_(Component.m_237113_(choice.label())));
            button.f_93623_ = !this.waiting;
            this.actions.add(button);
        }

        this.m_142416_(MenuInk.button(this.boxX + 8, l + this.choices.size() * 19, this.speechW - 16, 17, "Esc   До встречи", false, false, this::m_7379_));
    }

    private List<FormattedCharSequence> wrapped(String string, int i) {
        return this.f_96547_.m_92923_(Component.m_237113_(string), Math.max(8, i));
    }

    private void choose(NpcDialogueScreen.Choice choice) {
        if (!this.waiting) {
            this.waiting = true;

            for (Button button : this.actions) {
                button.f_93623_ = false;
            }

            this.send(choice.id());
        }
    }

    private void send(String string) {
        if (this.f_96541_ != null && this.f_96541_.m_91403_() != null) {
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("ticket", this.ticket);
            jsonObject.addProperty("action", string);
            Net.toServer("npcDialogue", jsonObject.toString());
        }
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        int l = i - 49;
        if (l >= 0 && l < this.choices.size()) {
            this.choose(this.choices.get(l));
            return true;
        } else {
            return super.m_7933_(i, j, k);
        }
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        if (this.boxY <= e && d >= this.boxX && d < this.boxX + this.speechW) {
            int i = Math.max(0, this.wrapped(this.line, this.speechW - 26).size() - 4);
            this.lineOffset = Math.max(0, Math.min(i, this.lineOffset + (f < 0.0 ? 1 : -1)));
            return true;
        } else {
            return super.m_6050_(d, e, f);
        }
    }

    @Override
    public void m_86600_() {
        if (this.f_96541_ != null
            && this.f_96541_.f_91073_ != null
            && this.f_96541_.f_91074_ != null
            && this.f_96541_.f_91074_.m_6084_()
            && this.f_96541_.f_91074_.f_20916_ <= 0) {
            Entity entityx = this.f_96541_.f_91073_.m_6815_(this.entity);
            if (entityx != null && (!entityx.m_6084_() || this.f_96541_.f_91074_.m_20280_(entityx) > 28.0)) {
                this.m_7379_();
            }
        } else {
            this.m_7379_();
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        MenuInk.panel(guiGraphics, this.boxX, this.boxY, this.speechW, this.boxH, MenuInk.PANEL, MenuInk.LINE);
        MenuInk.rect(guiGraphics,this.boxX+2,this.boxY+5,1,this.boxH-10,MenuInk.PAPER);
        MenuInk.label(guiGraphics, this.f_96547_, this.speaker + "  /  " + this.faction, this.boxX + 12, this.boxY + 8, this.speechW - 22, MenuInk.PAPER);
        guiGraphics.m_280656_(this.boxX + 12, this.boxX + this.speechW - 13, this.boxY + 22, MenuInk.LINE);
        int k = this.boxY + 28;
        int l = this.boxY + this.boxH - (this.choices.size() + 1) * 19 - 9;
        List list = this.wrapped(this.line, this.speechW - 26);

        for (int m = this.lineOffset; m < list.size() && m < this.lineOffset + 4 && k + 8 <= l; k += 10) {
            guiGraphics.m_280649_(this.f_96547_, (FormattedCharSequence)list.get(m), this.boxX + 12, k, MenuInk.PAPER, false);
            m++;
        }

        if (this.noteW > 0) {
            MenuInk.panel(guiGraphics, this.noteX, this.boxY, this.noteW, this.boxH, MenuInk.PANEL, MenuInk.LINE);
            MenuInk.label(guiGraphics, this.f_96547_, "ПОРУЧЕНИЕ", this.noteX + 10, this.boxY + 8, this.noteW - 20, MenuInk.PAPER);
            guiGraphics.m_280656_(this.noteX + 9, this.noteX + this.noteW - 9, this.boxY + 22, MenuInk.LINE);
            int n = this.boxY + 29;

            for (FormattedCharSequence formattedCharSequence : this.wrapped(this.detail, this.noteW - 20)) {
                if (n + 10 > this.boxY + this.boxH - 5) {
                    break;
                }

                guiGraphics.m_280649_(this.f_96547_, formattedCharSequence, this.noteX + 10, n, MenuInk.PAPER, false);
                n += 10;
            }
        } else if (!this.detail.isBlank()) {
            for (FormattedCharSequence formattedCharSequence1 : this.wrapped(this.detail, this.speechW - 26)) {
                if (k + 8 > l) {
                    break;
                }

                guiGraphics.m_280649_(this.f_96547_, formattedCharSequence1, this.boxX + 12, k, MenuInk.QUIET, false);
                k += 10;
            }
        }

        super.m_88315_(guiGraphics, i, j, f);
    }

    double focusFactor() {
        IntegratedServer integratedServer = this.f_96541_ == null ? null : this.f_96541_.m_91092_();
        if (integratedServer != null && !integratedServer.m_6992_() && this.f_96541_.f_91066_.m_92176_().m_90612_()) {
            Entity entityx = this.f_96541_.f_91073_ == null ? null : this.f_96541_.f_91073_.m_6815_(this.entity);
            if (this.f_96541_.f_91074_ != null && entityx != null) {
                Vec3 vec3 = this.f_96541_.f_91074_.m_146892_();
                Vec3 vec31 = entityx.m_146892_().m_82546_(vec3).m_82541_();
                if (vec31.m_82526_(this.f_96541_.f_91074_.m_20154_()) < 0.93) {
                    return 1.0;
                } else {
                    double d = Math.min(1.0, (System.nanoTime() - this.openedAt) / 2.4E8);
                    return 1.0 - 0.12 * d * d * (3.0 - 2.0 * d);
                }
            } else {
                return 1.0;
            }
        } else {
            return 1.0;
        }
    }

    private void murmur() {
        Entity entityx = this.f_96541_ != null && this.f_96541_.f_91073_ != null ? this.f_96541_.f_91073_.m_6815_(this.entity) : null;
        if (entityx != null) {
            FieldRadioAudio.murmur(this, entityx.m_20148_());
        }
    }

    @Override
    public void m_7861_() {
        this.send("exit");
        FieldRadioAudio.stop(this);
        super.m_7861_();
    }

    @Override
    public boolean m_7043_() {
        return false;
    }

    @Override
    public void m_7379_() {
        if (this.f_96541_ != null) {
            this.f_96541_.m_91152_(null);
        }
    }

    private record Choice(String id, String label) {
    }
}
