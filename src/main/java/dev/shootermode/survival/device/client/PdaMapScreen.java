package dev.shootermode.survival.device.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.shootermode.client.MapCache;
import dev.shootermode.client.FieldUiState;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.SurvivalDevices;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

final class PdaMapScreen extends Screen {
    private static final int ATLAS = 128;
    private static final int INK = DeviceSkin.INK;
    private static final int DIM = DeviceSkin.MUTED;
    private static final int ACCENT = DeviceSkin.AMBER;
    private static DynamicTexture texture;
    private static ResourceLocation textureId;
    private final List<SurvivalDevices.Clue> local;
    private List<PdaMapScreen.Entry> entries = List.of();
    private List<PdaMapScreen.Radiogram> transmissions = List.of();
    private int commIndex;
    private int commTextOffset;
    private List<PdaMapScreen.Row> drawnRows = List.of();
    private final List<Button> tabs = new ArrayList<>();
    private PdaMapScreen.Tab tab = PdaMapScreen.Tab.MAP;
    private EditBox label;
    private Button add;
    private Button remove;
    private Button rename;
    private Button center;
    private String centerTooltipText;
    private Button newMarker;
    private Button returnAction;
    private Component returnNotice;
    private int returnNoticeUntil;
    Button commPrev;
    Button commNext;
    Button commReplay;
    Button playerChat;
    private String selected = "";
    private String notice = "";
    private String task = "";
    private int x;
    private int y;
    private int w;
    private int h;
    private int side;
    private int tabPitch;
    int viewX;
    int viewY;
    int viewW;
    int viewH;
    private int zoom = PdaMapScale.selected();
    private int first;
    private int detailOffset;
    private int ticks;
    private boolean follow = true;
    private boolean dragging;
    private boolean panned;
    private double downX;
    private double downY;
    private Integer targetX;
    private Integer targetZ;
    private double cx;
    private double cz;
    private long rebuilt;
    private ClientLevel sampled;
    private boolean dirty = true;
    final PdaChatPanel pdaChat;
    final PdaAccountSnapshot account = new PdaAccountSnapshot();

    PdaMapScreen(List<SurvivalDevices.Clue> list) {
        super(tr("title"));
        this.local = List.copyOf(list);
        this.pdaChat = new PdaChatPanel(this);
    }

    private static Component tr(String string, Object... objects) {
        return Component.m_237110_("gui.shootermode.pda." + string, objects);
    }

    @Override
    public boolean m_7043_() {
        return false;
    }

    @Override
    protected void m_7856_() {
        this.account.reset();
        this.w = Math.max(108, Math.min(458, this.f_96543_ - 12));
        this.h = Math.max(123, Math.min(260, this.f_96544_ - 12));
        this.x = (this.f_96543_ - this.w) / 2;
        this.y = (this.f_96544_ - this.h) / 2;
        this.side = Math.max(43, Math.min(122, this.w / 3));
        this.viewX = this.x + this.side + 8;
        this.viewY = this.y + 29;
        this.viewW = this.x + this.w - 9 - this.viewX;
        this.viewH = this.y + this.h - 34 - this.viewY;
        this.tabPitch = Math.max(10, Math.min(17, (this.notesBottom() - this.viewY - 43) / PdaMapScreen.Tab.values().length));
        this.tabs.clear();

        for (PdaMapScreen.Tab tabx : PdaMapScreen.Tab.values()) {
            Button button = this.m_142416_(
                DeviceSkin.tab(
                    tr(tabx.name().toLowerCase(Locale.ROOT)),
                    button1 -> this.select(tabx),
                    this.x + 9,
                    this.y + 29 + tabx.ordinal() * this.tabPitch,
                    this.side - 13,
                    this.tabPitch - 1
                )
            );
            this.tabs.add(button);
        }

        int j = Math.min(59, this.viewW / 4);
        int k = Math.min(61, this.viewW / 5);
        int l = this.viewW - j - 3 * k - 8;
        int m = this.y + this.h - 26;
        this.center = this.m_142416_(DeviceSkin.key(centerCaption(j), button1 -> {
            this.follow = true;
            if (this.f_96541_ != null && this.f_96541_.f_91074_ != null) {
                this.cx = this.f_96541_.f_91074_.m_20185_();
                this.cz = this.f_96541_.f_91074_.m_20189_();
            }

            this.dirty = true;
        }, this.viewX, m, j, 18));
        this.centerTooltipText=null;
        centerHelp(null);
        int n = this.viewX + j + 2;
        this.label = this.m_142416_(new EditBox(this.f_96547_, n, m, l, 18, tr("name")));
        this.label.m_94199_(40);
        this.label.m_257771_(tr("name"));
        n += l + 2;
        this.add = this.m_142416_(DeviceSkin.key(tr("save_target"), button1 -> {
            if (this.targetInRange()) {
                JsonObject jsonObject = request("mark");
                jsonObject.addProperty("name", this.label.m_94155_().strip());
                jsonObject.addProperty("x", this.targetX);
                jsonObject.addProperty("z", this.targetZ);
                send(jsonObject);
            }
        }, n, m, k, 18));
        this.rename = this.m_142416_(DeviceSkin.key(tr("rename"), button1 -> {
            if (this.ownMarkerSelected() && !this.label.m_94155_().isBlank()) {
                JsonObject jsonObject = request("rename");
                jsonObject.addProperty("id", this.selected);
                jsonObject.addProperty("name", this.label.m_94155_().strip());
                send(jsonObject);
            }
        }, n + k + 2, m, k, 18));
        this.remove = this.m_142416_(DeviceSkin.key(tr("remove"), button1 -> {
            if (this.ownMarkerSelected()) {
                JsonObject jsonObject = request("remove");
                jsonObject.addProperty("id", this.selected);
                send(jsonObject);
            }
        }, n + (k + 2) * 2, m, k, 18));
        this.newMarker = this.m_142416_(
            DeviceSkin.key(tr("map_marker"), button1 -> this.select(PdaMapScreen.Tab.MARKERS), n, m, Math.min(83, this.viewW - j - 2), 18)
        );
        PdaChatAccess.Widths widths = PdaChatAccess.footer(this.viewW);
        int i = widths.page();
        this.commPrev = this.m_142416_(DeviceSkin.key(Component.m_237113_("‹"), button1 -> this.turnComms(-1), this.viewX, m, i, 18));
        this.commNext = this.m_142416_(DeviceSkin.key(Component.m_237113_("›"), button1 -> this.turnComms(1), this.viewX + i + 2, m, i, 18));
        this.commReplay = this.m_142416_(DeviceSkin.key(tr("comms_replay"), button1 -> {
            PdaMapScreen.Radiogram radiogram = this.transmission();
            if (radiogram != null && !radiogram.clip().isEmpty()) {
                FieldRadioAudio.replay(radiogram.clip());
            }
        }, this.viewX + i * 2 + 4, m, widths.replay(), 18));
        this.playerChat = this.m_142416_(
            DeviceSkin.key(
                tr("chat_intercepts"), button1 -> PdaChatPanel.toggle(this, this.f_96541_), this.viewX + 2 * i + widths.replay() + 6, m, widths.chat(), 18
            )
        );
        this.playerChat.m_257544_(Tooltip.m_257550_(tr("chat_intercepts_hint")));
        int returnWidth=returnButtonWidth();
        this.returnAction=this.m_142416_(DeviceSkin.key(
            PdaReturnScreen.tr(this.f_96547_.m_92895_(PdaReturnScreen.tr("action").getString())+8<=returnWidth?"action":"action_short"),
            button -> {
                if(this.f_96541_!=null && this.f_96541_.f_91080_==this && FieldUiState.voluntaryReturnAvailable(this.f_96541_))
                    this.f_96541_.m_91152_(new PdaReturnScreen(this));
            },this.x+this.w-returnWidth-12,this.y+9,returnWidth,13));
        this.returnAction.m_257544_(Tooltip.m_257550_(PdaReturnScreen.tr("action_hint")));
        this.label.m_94151_(string -> this.refreshControls());
        this.pdaChat.setup();
        this.refreshControls();
        if (this.f_96541_ != null && this.f_96541_.m_91403_() != null) {
            send(request("open"));
        }
    }

    private void select(PdaMapScreen.Tab tab) {
        this.tab = tab;
        this.dragging = false;
        this.first = this.detailOffset = 0;
        this.selected = "";
        if (this.tab != PdaMapScreen.Tab.MARKERS && this.tab != PdaMapScreen.Tab.MAP) {
            this.targetX = this.targetZ = null;
        }

        this.label.m_94144_("");
        this.refreshControls();
    }

    private boolean ownMarkerSelected() {
        return this.entryById(this.selected) != null && this.entryById(this.selected).kind().equals("marker");
    }

    private PdaMapScreen.Entry entryById(String string) {
        for (PdaMapScreen.Entry entry : this.entries) {
            if (entry.id().equals(string)) {
                return entry;
            }
        }

        return null;
    }

    private void choose(String string) {
        this.selected = string;
        this.detailOffset = 0;
        if (this.tab == PdaMapScreen.Tab.MARKERS) {
            this.targetX = this.targetZ = null;
            this.label.m_94144_(this.ownMarkerSelected() ? this.entryById(string).label() : "");
        }

        this.refreshControls();
    }

    void refreshControls() {
        for (PdaMapScreen.Tab tabx : PdaMapScreen.Tab.values()) {
            this.tabs.get(tabx.ordinal()).f_93623_ = tabx != this.tab;
        }

        boolean bl = this.tab == PdaMapScreen.Tab.MARKERS;
        boolean bl1 = bl && this.ownMarkerSelected();
        this.label.m_94194_(bl);
        if (!bl && this.m_7222_() == this.label) {
            this.m_7522_(null);
        }

        this.add.f_93624_ = this.rename.f_93624_ = this.remove.f_93624_ = bl;
        this.add.f_93623_ = bl && this.targetInRange();
        this.rename.f_93623_ = bl1 && !this.label.m_94155_().isBlank();
        this.remove.f_93623_ = bl1;
        this.center.f_93624_ = this.tab != PdaMapScreen.Tab.TASKS && this.tab != PdaMapScreen.Tab.COMMS;
        boolean bl2 = this.tab == PdaMapScreen.Tab.COMMS;
        this.commPrev.f_93624_ = this.commNext.f_93624_ = this.commReplay.f_93624_ = this.playerChat.f_93624_ = bl2;
        this.playerChat.f_93623_ = bl2 && PdaPlayerChat.allowed(this.f_96541_);
        this.commPrev.f_93623_ = bl2 && this.commIndex > 0;
        this.commNext.f_93623_ = bl2 && this.commIndex + 1 < this.transmissions.size() + this.local.size();
        PdaMapScreen.Radiogram radiogram = this.transmission();
        this.commReplay.f_93623_ = bl2 && radiogram != null && !radiogram.clip().isEmpty();
        this.newMarker.f_93624_ = this.tab == PdaMapScreen.Tab.MAP;
        this.newMarker.f_93623_ = this.targetX != null;
        if(this.returnAction!=null){
            boolean eligible=this.f_96541_!=null && FieldUiState.voluntaryReturnAvailable(this.f_96541_);
            this.returnAction.f_93624_=eligible;
            this.returnAction.f_93623_=eligible;
            if(this.returnNotice!=null && this.ticks<returnNoticeUntil)
                this.returnAction.m_257544_(Tooltip.m_257550_(this.returnNotice));
            else this.returnAction.m_257544_(Tooltip.m_257550_(PdaReturnScreen.tr("action_hint")));
        }
        this.pdaChat.refresh();
    }

    void returnNotice(Component message) {
        this.returnNotice=message;
        this.returnNoticeUntil=this.ticks+120;
    }

    private boolean targetInRange() {
        if (this.f_96541_ != null && this.f_96541_.f_91074_ != null && this.targetX != null && this.targetZ != null) {
            double d = this.targetX.intValue() + 0.5 - this.f_96541_.f_91074_.m_20185_();
            double e = this.targetZ.intValue() + 0.5 - this.f_96541_.f_91074_.m_20189_();
            return d * d + e * e <= 65536.0;
        } else {
            return false;
        }
    }

    @Override
    public void m_86600_() {
        this.refreshControls();
        if (++this.ticks % 40 == 0 && this.f_96541_ != null && this.f_96541_.m_91403_() != null) {
            send(request("open"));
        }

        this.account.update(this.f_96541_);
        this.pdaChat.tick();
    }

    private static JsonObject request(String string) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("a", string);
        return jsonObject;
    }

    private static void send(JsonObject jsonObject) {
        Net.toServer("journal", jsonObject.toString());
    }

    void receive(JsonObject jsonObject) {
        if (!text(jsonObject, "error").isBlank()) {
            this.notice = text(jsonObject, "error");
        }

        if (jsonObject.has("entries") && jsonObject.get("entries").isJsonArray()) {
            this.entries = readEntries(jsonObject);
            if (jsonObject.has("comms")) {
                PdaMapScreen.Radiogram radiogram = this.transmission();
                this.transmissions = readComms(jsonObject);
                int i = -1;
                if (radiogram != null) {
                    for (int j = 0; j < this.transmissions.size(); j++) {
                        if (this.transmissions.get(j).id().equals(radiogram.id())) {
                            i = j;
                            break;
                        }
                    }

                    if (radiogram.id().startsWith("local:")) {
                        int k = Integer.parseInt(radiogram.id().substring(6));
                        i = this.transmissions.size() + k;
                    }
                }

                if (i < 0) {
                    this.commTextOffset = 0;
                }

                this.commIndex = Math.max(0, i);
            }

            this.task = text(jsonObject, "task");
            if (!this.selected.isEmpty() && !this.selected.startsWith("local:") && this.entryById(this.selected) == null) {
                this.selected = "";
                this.detailOffset = 0;
            }

            this.drawnRows = this.rows();
            this.refreshControls();
        }
    }

    static List<PdaMapScreen.Entry> readEntries(JsonObject jsonObject) {
        if (jsonObject.has("entries") && jsonObject.get("entries").isJsonArray()) {
            ArrayList arrayList = new ArrayList();

            for (JsonElement jsonElement : jsonObject.getAsJsonArray("entries")) {
                if (arrayList.size() >= 288) {
                    break;
                }

                if (jsonElement.isJsonObject()) {
                    JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                    String string = text(jsonObject1, "id");
                    String string1 = text(jsonObject1, "kind");
                    if (!string.isBlank() && supportedKind(string1)) {
                        boolean bl = jsonObject1.has("exact")
                            && jsonObject1.get("exact").isJsonPrimitive()
                            && jsonObject1.getAsJsonPrimitive("exact").isBoolean()
                            && jsonObject1.get("exact").getAsBoolean();
                        arrayList.add(
                            new PdaMapScreen.Entry(
                                string,
                                string1,
                                text(jsonObject1, "label"),
                                text(jsonObject1, "body"),
                                integer(jsonObject1, "x"),
                                integer(jsonObject1, "z"),
                                bl,
                                text(jsonObject1, "dim"),
                                normalRadius(integer(jsonObject1, "radius"))
                            )
                        );
                    }
                }
            }

            return List.copyOf(arrayList);
        } else {
            return List.of();
        }
    }

    static boolean supportedKind(String string) {
        return switch (string) {
            case "marker", "ally_marker", "radio", "activity", "npc", "vehicle" -> true;
            default -> false;
        };
    }

    private static String text(JsonObject jsonObject, String string) {
        if (jsonObject.has(string) && jsonObject.get(string).isJsonPrimitive() && jsonObject.getAsJsonPrimitive(string).isString()) {
            String string1 = jsonObject.get(string).getAsString();
            return string1.length() <= 1024 ? string1 : string1.substring(0, 1024);
        } else {
            return "";
        }
    }

    private static Integer integer(JsonObject jsonObject, String string) {
        try {
            return jsonObject.has(string) && jsonObject.get(string).isJsonPrimitive() && jsonObject.getAsJsonPrimitive(string).isNumber()
                ? jsonObject.get(string).getAsBigDecimal().intValueExact()
                : null;
        } catch (RuntimeException runtimeException) {
            return null;
        }
    }

    private static int normalRadius(Integer integer) {
        return integer == null ? 16 : Math.max(0, Math.min(256, integer));
    }

    private static boolean applies(PdaMapScreen.Tab tab, String string) {
        if (!supportedKind(string)) {
            return false;
        } else {
            return switch (tab) {
                case MAP -> true;
                case ACTIVITIES -> string.equals("activity");
                case LEADS -> string.equals("radio");
                case MARKERS -> string.equals("marker") || string.equals("ally_marker");
                case NPC -> string.equals("npc");
                case VEHICLES -> string.equals("vehicle");
                case TASKS, COMMS -> false;
            };
        }
    }

    static boolean point(String string, boolean bl, int i) {
        return bl && supportedKind(string) && !string.equals("activity") && (!string.equals("radio") || i == 0);
    }

    private boolean point(PdaMapScreen.Entry entry) {
        return point(entry.kind(), entry.exact(), entry.radius());
    }

    private boolean drawable(PdaMapScreen.Entry entry, String string) {
        return applies(this.tab, entry.kind()) && entry.x() != null && entry.z() != null && (entry.dim().isEmpty() || string.equals(entry.dim()));
    }

    private List<PdaMapScreen.Row> rows() {
        ArrayList arrayList = new ArrayList();
        if (this.tab == PdaMapScreen.Tab.LEADS) {
            for (int i = 0; i < this.local.size(); i++) {
                SurvivalDevices.Clue clue = this.local.get(i);
                arrayList.add(new PdaMapScreen.Row("local:" + i, clue.title(), clue.body()));
            }
        }

        for (PdaMapScreen.Entry entry : this.entries) {
            if (applies(this.tab, entry.kind())) {
                String string = entry.kind().equals("ally_marker") ? tr("ally", entry.label()).getString() : entry.label();
                String string1 = entry.x() == null || entry.z() == null
                    ? ""
                    : (this.point(entry) ? "X " + entry.x() + " / Z " + entry.z() : tr("area").getString());
                String string2 = entry.body().isBlank() ? string1 : entry.body() + (string1.isEmpty() ? "" : "  •  " + string1);
                arrayList.add(new PdaMapScreen.Row(entry.id(), string, string2));
            }
        }

        return arrayList;
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        this.m_280273_(guiGraphics);
        DeviceSkin.panel(guiGraphics, this.x, this.y, this.w, this.h, false);
        DeviceSkin.topRail(guiGraphics, this.x + 10, this.y + 8, this.w - 20, false);
        DeviceSkin.well(guiGraphics, this.x + 8, this.viewY - 1, this.side - 10, this.notesBottom() - this.viewY + 1, false);
        DeviceSkin.well(guiGraphics, this.viewX, this.viewY, this.viewW, this.viewH, false);
        int k = returnButtonWidth();
        boolean returningNotice=this.returnNotice!=null && this.ticks<this.returnNoticeUntil;
        if(returningNotice){
            this.line(guiGraphics,this.returnNotice.getString(),this.x+16,this.y+12,Math.max(1,this.w-k-34),ACCENT);
        }else{
            this.accountHeader(guiGraphics,k,i,j);
        }
        if(this.returnAction==null || !this.returnAction.f_93624_){
            String string = tr(this.tab.name().toLowerCase(Locale.ROOT)).getString();
            DeviceSkin.card(guiGraphics,this.x+this.w-k-12,this.y+10,k,11,DeviceSkin.SELECTED,DeviceSkin.EDGE,3);
            guiGraphics.m_280056_(this.f_96547_, this.f_96547_.m_92834_(string, k - 10), this.x + this.w - k - 7, this.y + 12, DeviceSkin.AMBER, false);
        }
        if (this.tab == PdaMapScreen.Tab.TASKS) {
            guiGraphics.m_280614_(this.f_96547_, tr("tasks"), this.viewX + 8, this.viewY + 9, DeviceSkin.AMBER, false);
            Object object = this.task.isBlank() ? tr("tasks_empty") : Component.m_237113_(this.task);
            guiGraphics.m_280554_(this.f_96547_, (FormattedText)object, this.viewX + 8, this.viewY + 26, Math.max(12, this.viewW - 16), DeviceSkin.INK);
        } else if (this.tab == PdaMapScreen.Tab.COMMS) {
            this.renderComms(guiGraphics);
        } else {
            this.map(guiGraphics, i, j, f);
            if (this.tab != PdaMapScreen.Tab.MAP) {
                this.list(guiGraphics);
            }
        }

        FooterHint footer=footerHint();
        super.m_88315_(guiGraphics, i, j, f);
        if(footer!=null) renderFooterHint(guiGraphics,footer,i,j);
    }

    /** Measure the localized caption against DeviceSkin's existing five-pixel inset.
     * Its original geometry and click handler never change. Full action remains in tooltip. */
    private Component centerCaption(int width) {
        int room=Math.max(0,width-5);
        for(String key:List.of("center","center_short","center_tiny","center_glyph")) {
            Component candidate=tr(key);
            if(this.f_96547_.m_92895_(candidate.getString())<=room) return candidate;
        }
        return Component.m_237113_("");
    }

    private void centerHelp(Component supplementary) {
        String text=tr("center").getString();
        if(supplementary!=null) text+="\n"+supplementary.getString();
        if(!text.equals(this.centerTooltipText)) {
            this.centerTooltipText=text;
            this.center.m_257544_(Tooltip.m_257550_(Component.m_237113_(text)));
        }
    }

    /** Use actual visible widget clearance, not the old assumed marker position.
     * Never display a clipped instruction or selected-coordinate fragment. */
    private FooterHint footerHint() {
        if(this.center==null) return null;
        if(this.tab==PdaMapScreen.Tab.MARKERS || this.tab==PdaMapScreen.Tab.TASKS || this.tab==PdaMapScreen.Tab.COMMS
                || this.f_96541_==null || this.f_96541_.f_91074_==null || this.f_96541_.f_91073_==null
                || this.viewW<1 || this.viewH<1 || !this.center.f_93624_) {
            centerHelp(null);
            return null;
        }
        boolean coordinates=this.targetX!=null;
        Component full=coordinates?tr("target_coords",this.targetX,this.targetZ):tr("map_hint");
        Component compact=coordinates?tr("target_coords_short",this.targetX,this.targetZ):tr("map_hint_short");
        Component tiny=coordinates?tr("target_coords_tiny"):tr("map_hint_tiny");
        int edge=this.center.m_252754_()+this.center.m_5711_();
        if(this.newMarker!=null && this.newMarker.f_93624_)
            edge=Math.max(edge,this.newMarker.m_252754_()+this.newMarker.m_5711_());
        int left=edge+4,room=this.viewX+this.viewW-left;
        // When the true remainder is too narrow even for a help symbol, keep the
        // complete instruction available in the existing active center tooltip.
        for(Component candidate:List.of(full,compact,tiny,Component.m_237113_("?"))) {
            int width=this.f_96547_.m_92895_(candidate.getString());
            if(width>0 && width<=room) {
                centerHelp(candidate==full?null:full);
                return new FooterHint(left,this.y+this.h-20,width,candidate,full);
            }
        }
        centerHelp(full);
        return null;
    }

    private void renderFooterHint(GuiGraphics g,FooterHint hint,int mouseX,int mouseY) {
        g.m_280056_(this.f_96547_,hint.visible.getString(),hint.x,hint.y,DeviceSkin.MUTED,false);
        if(mouseX>=hint.x && mouseX<hint.x+hint.width && mouseY>=hint.y && mouseY<hint.y+9)
            g.m_280557_(this.f_96547_,hint.full,mouseX,mouseY);
    }

    private record FooterHint(int x,int y,int width,Component visible,Component full) {}

    /** Reserve the same exact width in the button and header; keep the balance rail separate. */
    private int returnButtonWidth() {
        return Math.min(Math.max(94,this.f_96547_.m_92895_(PdaReturnScreen.tr("action").getString())+8),this.w/3);
    }

    /** Reuses the existing top rail: no viewport/tab/footer geometry changes. */
    private void accountHeader(GuiGraphics g, int returnWidth, int mouseX, int mouseY) {
        int left = this.x + 16;
        int right = this.x + this.w - returnWidth - 18;
        int available = Math.max(1, right-left);
        Integer balance = this.account.value(this.f_96541_);
        String value = balance == null ? "—" : balance.toString();
        Component fullLabel = tr("account_status", value);
        String full = fullLabel.getString();
        boolean hasNotice = !this.notice.isBlank();
        String title = hasNotice ? this.notice : this.f_96539_.getString();
        if (this.f_96547_.m_92895_(full)+8 > available) full = tr("account_status_short", value).getString();
        // An ultra-narrow window displays a labelled badge and a complete hover value,
        // never an ambiguous bare or truncated number.
        if (this.f_96547_.m_92895_(full)+8 > available) full = tr("account_status_label").getString();
        int badge = Math.min(available, this.f_96547_.m_92895_(full)+8);
        int titleWidth = available-badge-4;
        if (!hasNotice && this.f_96547_.m_92895_(title) > titleWidth) title = tr("account_title_short").getString();
        if (titleWidth > 0) this.line(g,title,left,this.y+12,titleWidth,hasNotice?ACCENT:INK);
        if (hasNotice && mouseX>=left && mouseX<left+titleWidth && mouseY>=this.y+10 && mouseY<this.y+21)
            g.m_280557_(this.f_96547_,Component.m_237113_(this.notice),mouseX,mouseY);
        int badgeX = right-badge;
        DeviceSkin.card(g,badgeX,this.y+10,badge,11,DeviceSkin.SELECTED,DeviceSkin.EDGE,3);
        this.line(g,full,badgeX+3,this.y+12,Math.max(1,badge-6),balance==null?DIM:INK);
        if (mouseX>=badgeX && mouseX<right && mouseY>=this.y+10 && mouseY<this.y+21)
            g.m_280557_(this.f_96547_,fullLabel,mouseX,mouseY);
    }

    static List<PdaMapScreen.Radiogram> readComms(JsonObject jsonObject) {
        if (jsonObject.has("comms") && jsonObject.get("comms").isJsonArray()) {
            ArrayList arrayList = new ArrayList();
            HashSet hashSet = new HashSet();

            for (JsonElement jsonElement : jsonObject.getAsJsonArray("comms")) {
                if (arrayList.size() >= 48) {
                    break;
                }

                if (jsonElement.isJsonObject()) {
                    JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                    String string = text(jsonObject1, "id");
                    String string1 = text(jsonObject1, "body");
                    if (!string.isBlank() && !string.startsWith("local:") && !string1.isBlank() && hashSet.add(string)) {
                        String string3 = text(jsonObject1, "clip");

                        String string2 = switch (string3) {
                            case "cache" -> "cache";
                            case "post" -> "post";
                            default -> "";
                        };
                        Integer integer = integer(jsonObject1, "channel");
                        Integer integer1 = integer(jsonObject1, "frequency");
                        arrayList.add(
                            new PdaMapScreen.Radiogram(
                                string,
                                text(jsonObject1, "label"),
                                string1,
                                string2,
                                integer != null && integer > 0 && integer <= 99 ? integer : null,
                                integer1 != null && integer1 > 0 && integer1 <= 9999 ? integer1 : null,
                                ticks(jsonObject1)
                            )
                        );
                    }
                }
            }

            return List.copyOf(arrayList);
        } else {
            return List.of();
        }
    }

    private static Long ticks(JsonObject jsonObject) {
        try {
            JsonElement jsonElement = jsonObject.get("received");
            if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
                long l = jsonElement.getAsBigDecimal().longValueExact();
                return l < 0L ? null : l;
            } else {
                return null;
            }
        } catch (RuntimeException runtimeException) {
            return null;
        }
    }

    static String frequency(Integer integer) {
        return integer == null ? "" : integer / 10 + "." + integer % 10;
    }

    private PdaMapScreen.Radiogram transmission() {
        if (this.commIndex < 0) {
            return null;
        } else if (this.commIndex < this.transmissions.size()) {
            return this.transmissions.get(this.commIndex);
        } else {
            int i = this.commIndex - this.transmissions.size();
            if (i >= this.local.size()) {
                return null;
            } else {
                SurvivalDevices.Clue clue = this.local.get(i);
                return new PdaMapScreen.Radiogram("local:" + i, tr("comms_note", clue.title()).getString(), clue.body(), "", null, null, null);
            }
        }
    }

    private void turnComms(int i) {
        this.commIndex = Math.max(0, Math.min(this.commIndex + i, this.transmissions.size() + this.local.size() - 1));
        this.commTextOffset = 0;
        this.refreshControls();
    }

    private boolean overViewport(double d, double e) {
        return d >= this.viewX && d < this.viewX + this.viewW && e >= this.viewY && e < this.viewY + this.viewH;
    }

    private void renderComms(GuiGraphics guiGraphics) {
        if (this.pdaChat.showChat()) {
            this.pdaChat.draw(guiGraphics);
        } else {
            int i = this.viewX + 6;
            int j = this.viewY + 6;
            int k = this.viewY + this.viewH - 4;
            int l = this.viewW - 12;
            if (l > 0 && k > j) {
                PdaMapScreen.Radiogram radiogram = this.transmission();
                guiGraphics.m_280588_(this.viewX + 1, this.viewY + 1, this.viewX + this.viewW - 1, this.viewY + this.viewH - 1);

                try {
                    if (radiogram != null) {
                        String string = this.commIndex + 1 + " / " + (this.transmissions.size() + this.local.size());
                        this.line(guiGraphics, string, i, j, l, DeviceSkin.MUTED);
                        String string1 = radiogram.label().isBlank() ? tr("comms").getString() : radiogram.label();
                        this.line(guiGraphics, string1, i, j + 12, l, DeviceSkin.AMBER);
                        int m = j + 24;
                        boolean bl = k - m >= 33;
                        if (bl && radiogram.channel() != null && radiogram.frequency() != null) {
                            this.line(guiGraphics, tr("comms_station", radiogram.channel(), frequency(radiogram.frequency())).getString(), i, m, l, DeviceSkin.MUTED);
                            m += 11;
                        }

                        if (bl && radiogram.received() != null) {
                            long n = (radiogram.received() % 24000L + 6000L) % 24000L;
                            long o = n * 3600L;
                            String string2 = String.format(Locale.ROOT, "%02d:%02d", o / 3600000L, o / 60000L % 60L);
                            this.line(guiGraphics, tr("comms_time", 1L + radiogram.received() / 24000L, string2).getString(), i, m, l, DeviceSkin.MUTED);
                            m += 12;
                        }

                        if (k - m < 10) {
                            m = j + 24;
                        }

                        int p = Math.max(0, (k - m) / 10);
                        List list = this.f_96547_.m_92923_(Component.m_237113_(radiogram.body()), l);
                        this.commTextOffset = Math.min(this.commTextOffset, Math.max(0, list.size() - p));

                        for (int q = 0; q < p && this.commTextOffset + q < list.size(); q++) {
                            guiGraphics.m_280649_(this.f_96547_, (FormattedCharSequence)list.get(this.commTextOffset + q), i, m + q * 10, DeviceSkin.INK, false);
                        }

                        scrollbar(guiGraphics, this.viewX + this.viewW - 3, m, k, p, list.size(), this.commTextOffset);
                        return;
                    }

                    guiGraphics.m_280554_(this.f_96547_, tr("comms_empty"), i, j, l, DeviceSkin.MUTED);
                } finally {
                    guiGraphics.m_280618_();
                }
            }
        }
    }

    private void map(GuiGraphics guiGraphics, int i, int j, float f) {
        if (this.f_96541_ != null && this.f_96541_.f_91074_ != null && this.f_96541_.f_91073_ != null && this.viewW >= 1 && this.viewH >= 1) {
            LocalPlayer localPlayer = this.f_96541_.f_91074_;
            if (this.follow && (this.sampled == null || Math.abs(this.cx - localPlayer.m_20185_()) > 1.0 || Math.abs(this.cz - localPlayer.m_20189_()) > 1.0)) {
                this.cx = localPlayer.m_20185_();
                this.cz = localPlayer.m_20189_();
                this.dirty = true;
            }

            long l = System.nanoTime();
            if (texture == null) {
                texture = new DynamicTexture(128, 128, false);
                textureId = this.f_96541_.m_91097_().m_118490_("shootermode_pda_atlas", texture);
            }

            if (this.sampled != this.f_96541_.f_91073_ || this.dirty || l - this.rebuilt > 500000000L) {
                NativeImage nativeImage = texture.m_117991_();
                if (nativeImage == null) {
                    return;
                }

                double d = PdaMapScale.blocksPerPixel(this.zoom, this.viewH) * this.viewH;

                for (int k = 0; k < 128; k++) {
                    for (int m = 0; m < 128; m++) {
                        double e = this.cx + (k + 0.5 - 64.0) / 128.0 * d * this.aspect();
                        double g = this.cz + (m + 0.5 - 64.0) / 128.0 * d;
                        int p = MapCache.color((int)Math.floor(e), (int)Math.floor(g));
                        nativeImage.m_84988_(k, m, p == 0 ? -14537946 : p);
                    }
                }

                texture.m_117985_();
                this.sampled = this.f_96541_.f_91073_;
                this.rebuilt = l;
                this.dirty = false;
            }

            int q = this.viewX + this.viewW;
            int r = this.viewY + this.viewH;
            String string = localPlayer.m_9236_().m_46472_().m_135782_().toString();
            guiGraphics.m_280588_(this.viewX, this.viewY, q, r);

            try {
                guiGraphics.m_280411_(textureId, this.viewX, this.viewY, this.viewW, this.viewH, 0.0F, 0.0F, 128, 128, 128, 128);
                guiGraphics.m_280509_(this.viewX, this.viewY, q, r, 606019093);

                for (int s = this.viewY + 2; s < r; s += 4) {
                    guiGraphics.m_280509_(this.viewX, s, q, s + 1, 270213403);
                }

                for (PdaMapScreen.Entry entry1 : this.entries) {
                    if (this.drawable(entry1, string) && !this.point(entry1)) {
                        this.area(guiGraphics, entry1);
                    }
                }

                for (PdaMapScreen.Entry entry2 : this.entries) {
                    if (this.drawable(entry2, string) && this.point(entry2)) {
                        int yx = this.screenX(entry2.x().intValue() + 0.5);
                        int n = this.screenY(entry2.z().intValue() + 0.5);
                        int z = color(entry2.kind());
                        if (this.selected.equals(entry2.id())) {
                            guiGraphics.m_280637_(yx - 6, n - 6, 13, 13, -987418);
                        }

                        guiGraphics.m_280509_(yx - 4, n - 4, yx + 5, n + 5, -14473440);
                        guiGraphics.m_280509_(yx - 2, n - 2, yx + 3, n + 3, z);
                        if (entry2.kind().equals("ally_marker")) {
                            guiGraphics.m_280509_(yx, n - 1, yx + 1, n + 2, -14473440);
                            guiGraphics.m_280509_(yx - 1, n, yx + 2, n + 1, -14473440);
                        }
                    }
                }

                if (this.targetX != null && this.targetZ != null) {
                    int t = this.screenX(this.targetX.intValue() + 0.5);
                    int wx = this.screenY(this.targetZ.intValue() + 0.5);
                    guiGraphics.m_280637_(t - 4, wx - 4, 9, 9, this.targetInRange() ? -799875 : -3767951);
                }

                int u = this.screenX(localPlayer.m_20185_());
                int xx = this.screenY(localPlayer.m_20189_());
                double hx = Math.toRadians(localPlayer.m_5675_(f));

                for (int ba = 0; ba < 9; ba++) {
                    int o = u - (int)Math.round(Math.sin(hx) * ba);
                    int bb = xx + (int)Math.round(Math.cos(hx) * ba);
                    guiGraphics.m_280509_(o - 1, bb - 1, o + 1, bb + 1, -661080);
                }

                guiGraphics.m_280509_(u - 2, xx - 2, u + 3, xx + 3, -987418);
                guiGraphics.m_280056_(this.f_96547_, "N", this.viewX + this.viewW / 2 - 2, this.viewY + 4, -987418, true);
                this.drawScale(guiGraphics);
            } finally {
                guiGraphics.m_280618_();
            }

            if (this.overMap(i, j)) {
                PdaMapScreen.Entry entry = this.hit(i, j);
                if (entry != null) {
                    if ("npc".equals(entry.kind()) || "vehicle".equals(entry.kind())) {
                        observationHint(guiGraphics, entry, i, j);
                        return;
                    }
                    guiGraphics.m_280557_(
                        this.f_96547_,
                        (Component)(entry.kind().equals("ally_marker")
                            ? tr("ally", entry.label())
                            : (!this.point(entry) && !entry.kind().equals("activity") ? tr("area") : Component.m_237113_(entry.label()))),
                        i,
                        j
                    );
                }
            }

        }
    }

    // Journal entries contain a saved position, without a live fix or observation time.
    private void observationHint(GuiGraphics g, Entry entry, int mouseX, int mouseY) {
        String status = "Последняя известная позиция";
        int width = Math.min(this.viewW, 12 + Math.max(this.f_96547_.m_92895_(status),
            this.f_96547_.m_92895_(entry.label())));
        int left = Math.max(this.viewX, Math.min(mouseX + 8, this.viewX + this.viewW - width));
        int top = mouseY < this.viewY + 36 ? mouseY + 8 : mouseY - 34;
        DeviceSkin.card(g, left, top, width, 27, DeviceSkin.WELL, DeviceSkin.EDGE, 3);
        line(g, status, left + 6, top + 4, width - 12, DeviceSkin.INK);
        line(g, entry.label(), left + 6, top + 15, width - 12, DeviceSkin.MUTED);
    }

    private void drawScale(GuiGraphics guiGraphics) {
        if (this.viewW >= 64 && this.viewH >= 32) {
            double d = PdaMapScale.blocksPerPixel(this.zoom, this.viewH);
            // The widest map spans 2048 blocks. A byte used to wrap at 128 and stall at zero.
            int b = 8;
            int limit = Math.min(60, this.viewW / 3);
            while (b < 2048 && 2.0 * b / d < limit) {
                b *= 2;
            }

            int i = (int)Math.round(b / d);
            if (i >= 8) {
                String string = Integer.toString(b);
                int j = this.viewX + 6;
                int k = this.viewY + this.viewH - 7;
                guiGraphics.m_280509_(j - 2, k - 11, j + Math.max(i, this.f_96547_.m_92895_(string)) + 3, k + 4, -970708702);
                guiGraphics.m_280509_(j, k, j + i + 1, k + 1, -987418);
                guiGraphics.m_280509_(j, k - 2, j + 1, k + 2, -987418);
                guiGraphics.m_280509_(j + i, k - 2, j + i + 1, k + 2, -987418);
                guiGraphics.m_280056_(this.f_96547_, string, j, k - 10, -987418, false);
            }
        }
    }

    private static int color(String string) {
        return switch (string) {
            case "npc" -> -5315714;
            case "vehicle" -> -7284751;
            case "radio" -> -2840073;
            case "activity" -> -417667;
            case "ally_marker" -> -8200763;
            default -> -799875;
        };
    }

    private void area(GuiGraphics guiGraphics, PdaMapScreen.Entry entry) {
        int i = this.screenX(entry.x().intValue());
        int j = this.screenY(entry.z().intValue());
        int k = this.areaPixels(entry);
        int l = color(entry.kind()) & 16777215;
        if (circleArea(entry)) {
            this.drawSearchCircle(guiGraphics, entry, i, j, k, l);
        } else {
            int m = Math.max(this.viewX, i - k);
            int n = Math.min(this.viewX + this.viewW, i + k + 1);
            int o = Math.max(this.viewY, j - k);
            int p = Math.min(this.viewY + this.viewH, j + k + 1);
            if (m < n && o < p) {
                guiGraphics.m_280509_(m, o, n, p, (this.selected.equals(entry.id()) ? 1140850688 : 637534208) | l);
                int q = (this.selected.equals(entry.id()) ? -301989888 : -1610612736) | l;

                for (int r = m; r < n; r += 6) {
                    int s = Math.min(r + 3, n);
                    if (o == j - k) {
                        guiGraphics.m_280509_(r, o, s, o + 1, q);
                    }

                    if (p == j + k + 1) {
                        guiGraphics.m_280509_(r, p - 1, s, p, q);
                    }
                }

                for (int t = o; t < p; t += 6) {
                    int u = Math.min(t + 3, p);
                    if (m == i - k) {
                        guiGraphics.m_280509_(m, t, m + 1, u, q);
                    }

                    if (n == i + k + 1) {
                        guiGraphics.m_280509_(n - 1, t, n, u, q);
                    }
                }
            }
        }
    }

    private static boolean circleArea(PdaMapScreen.Entry entry) {
        return searchCircle(entry.kind(), entry.radius());
    }

    static boolean searchCircle(String string, int i) {
        return string.equals("radio") && (i == 20 || i == 45);
    }

    private void drawSearchCircle(GuiGraphics guiGraphics, PdaMapScreen.Entry entry, int i, int j, int k, int l) {
        int m = this.viewX + this.viewW;
        int n = this.viewY + this.viewH;
        int o = Math.max(this.viewY, j - k);
        int p = Math.min(n - 1, j + k);
        if (o <= p && i + k >= this.viewX && i - k < m) {
            boolean bl = this.selected.equals(entry.id());
            int q = (bl ? 1140850688 : 637534208) | l;
            int r = (bl ? -301989888 : -1610612736) | l;
            guiGraphics.m_286007_(() -> {
                for (int ba = o; ba <= p; ba++) {
                    int bb = ba - j;
                    int bc = (int)Math.floor(Math.sqrt(k * k - bb * bb));
                    int bd = i - bc;
                    int be = i + bc;
                    int bf = Math.max(this.viewX, bd);
                    int bg = Math.min(m, be + 1);
                    if (bf < bg) {
                        guiGraphics.m_280509_(bf, ba, bg, ba + 1, q);
                        if (bd == bf) {
                            guiGraphics.m_280509_(bf, ba, bf + 1, ba + 1, r);
                        }

                        if (be == bg - 1 && be != bd) {
                            guiGraphics.m_280509_(bg - 1, ba, bg, ba + 1, r);
                        }
                    }
                }
            });
        }
    }

    private int areaPixels(PdaMapScreen.Entry entry) {
        int i = areaRadius(entry.radius());
        return Math.max(circleArea(entry) ? 1 : 8, (int)Math.ceil(i / PdaMapScale.blocksPerPixel(this.zoom, this.viewH)));
    }

    static int areaRadius(int i) {
        return Math.max(0, Math.min(256, i));
    }

    private String dimension() {
        return this.f_96541_ != null && this.f_96541_.f_91073_ != null ? this.f_96541_.f_91073_.m_46472_().m_135782_().toString() : "";
    }

    private PdaMapScreen.Entry hit(double d, double e) {
        String string = this.dimension();
        PdaMapScreen.Entry entry = null;
        PdaMapScreen.Entry entry1 = null;
        double f = 7.0;

        for (PdaMapScreen.Entry entry2 : this.entries) {
            if (this.drawable(entry2, string)) {
                boolean bl = this.point(entry2);
                double g = bl ? 0.5 : 0.0;
                double hx = d - this.screenX(entry2.x().intValue() + g);
                double i = e - this.screenY(entry2.z().intValue() + g);
                if (bl) {
                    double k = Math.hypot(hx, i);
                    if (k < f) {
                        entry = entry2;
                        f = k;
                    }
                } else {
                    double j = circleArea(entry2) ? Math.hypot(hx, i) : Math.max(Math.abs(hx), Math.abs(i));
                    if (j <= Math.max(4, this.areaPixels(entry2)) && (entry1 == null || entry2.radius() < entry1.radius())) {
                        entry1 = entry2;
                    }
                }
            }
        }

        return entry != null ? entry : entry1;
    }

    private double aspect() {
        return (double)this.viewW / Math.max(1, this.viewH);
    }

    private int screenX(double d) {
        return this.viewX + (int)Math.round(this.viewW * 0.5 + (d - this.cx) / PdaMapScale.blocksPerPixel(this.zoom, this.viewH));
    }

    private int screenY(double d) {
        return this.viewY + (int)Math.round(this.viewH * 0.5 + (d - this.cz) / PdaMapScale.blocksPerPixel(this.zoom, this.viewH));
    }

    private int listY() {
        return this.viewY + PdaMapScreen.Tab.values().length * this.tabPitch + 3;
    }

    private int notesBottom() {
        return this.y + this.h - 9;
    }

    private static int rowCapacity(int i, int j) {
        return i >= 28 && j > 0 ? Math.min(j, Math.min(6, Math.max(1, i / 24))) : 0;
    }

    private int rowsVisible() {
        return rowCapacity(this.notesBottom() - this.listY(), this.drawnRows.size());
    }

    private int detailsY() {
        return this.listY() + this.rowsVisible() * 12;
    }

    private boolean overNotes(double d, double e) {
        return this.tab != PdaMapScreen.Tab.MAP
            && this.tab != PdaMapScreen.Tab.TASKS
            && this.tab != PdaMapScreen.Tab.COMMS
            && d >= this.x + 8
            && d < this.x + this.side - 2
            && e >= this.listY()
            && e < this.notesBottom();
    }

    private void list(GuiGraphics guiGraphics) {
        this.drawnRows = this.rows();
        int i = this.listY();
        int j = this.x + 9;
        int k = this.side - 12;
        int l = this.notesBottom();
        if (i + 9 < l) {
            guiGraphics.m_280588_(j, i, j + k, l);

            try {
                guiGraphics.m_280509_(j, i, j + k, l, DeviceSkin.WELL);
                int m = this.rowsVisible();
                this.first = Math.max(0, Math.min(this.first, this.drawnRows.size() - m));

                for (int n = this.first; n < Math.min(this.first + m, this.drawnRows.size()); n++) {
                    PdaMapScreen.Row row = this.drawnRows.get(n);
                    int o = i + (n - this.first) * 12;
                    if (this.selected.equals(row.id())) {
                        guiGraphics.m_280509_(j, o, j + k, o + 12, DeviceSkin.SELECTED);
                    }

                    this.line(guiGraphics, row.title(), j + 3, o + 2, k - 8, this.selected.equals(row.id()) ? DeviceSkin.AMBER : DeviceSkin.INK);
                }

                int q = this.detailsY();
                if (m > 0) {
                    guiGraphics.m_280509_(j, q, j + k, q + 1, DeviceSkin.EDGE);
                }

                scrollbar(guiGraphics, j + k - 2, i, q, m, this.drawnRows.size(), this.first);
                String string = this.drawnRows.isEmpty() ? tr("empty").getString() : tr("choose").getString();
                if (this.tab == PdaMapScreen.Tab.MARKERS && this.targetX != null) {
                    string = this.targetMessage();
                }

                for (PdaMapScreen.Row row1 : this.drawnRows) {
                    if (this.selected.equals(row1.id())) {
                        string = row1.title() + " · " + row1.body();
                        break;
                    }
                }

                List list = this.f_96547_.m_92923_(Component.m_237113_(string), Math.max(1, k - 8));
                int r = Math.max(0, (l - q - 4) / 10);
                this.detailOffset = Math.max(0, Math.min(this.detailOffset, list.size() - r));

                for (int p = 0; p < r && p + this.detailOffset < list.size(); p++) {
                    guiGraphics.m_280649_(this.f_96547_, (FormattedCharSequence)list.get(p + this.detailOffset), j + 3, q + 4 + p * 10, DeviceSkin.MUTED, false);
                }

                scrollbar(guiGraphics, j + k - 2, q + 3, l - 2, r, list.size(), this.detailOffset);
            } finally {
                guiGraphics.m_280618_();
            }
        }
    }

    private static void scrollbar(GuiGraphics guiGraphics, int i, int j, int k, int l, int m, int n) {
        int o = k - j;
        if (o >= 5 && l > 0 && l < m) {
            int p = Math.max(4, o * l / m);
            int q = j + (o - p) * n / (m - l);
            guiGraphics.m_280509_(i, j, i + 1, k, DeviceSkin.TRACK);
            guiGraphics.m_280509_(i, q, i + 1, q + p, DeviceSkin.MUTED);
        }
    }

    private String targetMessage() {
        return (this.targetInRange() ? tr("target_coords", this.targetX, this.targetZ) : tr("target_too_far")).getString();
    }

    private void line(GuiGraphics guiGraphics, String string, int i, int j, int k, int l) {
        if (k > 0) {
            guiGraphics.m_280056_(this.f_96547_, this.f_96547_.m_92834_(string, k), i, j, l, false);
        }
    }

    private boolean overMap(double d, double e) {
        return this.tab != PdaMapScreen.Tab.TASKS && this.tab != PdaMapScreen.Tab.COMMS && this.overViewport(d, e);
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        if (super.m_6375_(d, e, i)) {
            return true;
        } else if (i != 0) {
            return false;
        } else if (this.overNotes(d, e)) {
            int j = (int)(e - this.listY()) / 12;
            if (j < this.rowsVisible() && this.first + j < this.drawnRows.size()) {
                this.choose(this.drawnRows.get(this.first + j).id());
                PdaMapScreen.Entry entry = this.entryById(this.selected);
                if (entry != null && this.drawable(entry, this.dimension())) {
                    this.follow = false;
                    this.cx = entry.x().intValue() + (this.point(entry) ? 0.5 : 0.0);
                    this.cz = entry.z().intValue() + (this.point(entry) ? 0.5 : 0.0);
                    this.dirty = true;
                }
            }

            return true;
        } else if (!this.overMap(d, e)) {
            return false;
        } else {
            this.dragging = true;
            this.panned = false;
            this.downX = d;
            this.downY = e;
            return true;
        }
    }

    @Override
    public boolean m_6348_(double d, double e, int i) {
        if (this.dragging && i == 0) {
            this.dragging = false;
            if (!this.panned && this.overMap(d, e) && Math.hypot(d - this.downX, e - this.downY) <= 3.0) {
                this.pick(d, e);
            }

            return true;
        } else {
            return super.m_6348_(d, e, i);
        }
    }

    private void pick(double d, double e) {
        PdaMapScreen.Entry entry = this.hit(d, e);
        if (entry != null) {
            this.choose(entry.id());
        } else {
            this.choose("");
            if (this.tab == PdaMapScreen.Tab.MAP || this.tab == PdaMapScreen.Tab.MARKERS) {
                double f = PdaMapScale.blocksPerPixel(this.zoom, this.viewH);
                this.targetX = (int)Math.floor(this.cx + (d - this.viewX - this.viewW * 0.5) * f);
                this.targetZ = (int)Math.floor(this.cz + (e - this.viewY - this.viewH * 0.5) * f);
                this.refreshControls();
            }
        }
    }

    @Override
    public boolean m_7979_(double d, double e, int i, double f, double g) {
        if (this.dragging && i == 0) {
            if (!this.panned && Math.hypot(d - this.downX, e - this.downY) <= 3.0) {
                return true;
            } else {
                this.panned = true;
                this.follow = false;
                double hx = PdaMapScale.blocksPerPixel(this.zoom, this.viewH);
                this.cx = PdaMapScale.clamp(this.cx - f * hx);
                this.cz = PdaMapScale.clamp(this.cz - g * hx);
                this.dirty = true;
                return true;
            }
        } else {
            return super.m_7979_(d, e, i, f, g);
        }
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        if (this.pdaChat.scroll(d, e, f)) {
            return true;
        } else if (f == 0.0) {
            return super.m_6050_(d, e, f);
        } else {
            int i = f > 0.0 ? -1 : 1;
            if (this.tab == PdaMapScreen.Tab.COMMS && this.overViewport(d, e)) {
                this.commTextOffset = Math.max(0, this.commTextOffset + i);
                return true;
            } else if (this.overMap(d, e)) {
                int j = PdaMapScale.next(this.zoom, i);
                if (j != this.zoom) {
                    if (this.follow && this.f_96541_ != null && this.f_96541_.f_91074_ != null && this.sampled == null) {
                        this.cx = this.f_96541_.f_91074_.m_20185_();
                        this.cz = this.f_96541_.f_91074_.m_20189_();
                    }

                    this.cx = PdaMapScale.anchor(this.cx, d - this.viewX - this.viewW * 0.5, this.viewH, this.zoom, j);
                    this.cz = PdaMapScale.anchor(this.cz, e - this.viewY - this.viewH * 0.5, this.viewH, this.zoom, j);
                    this.follow = false;
                    this.zoom = j;
                    PdaMapScale.select(j);
                    this.dirty = true;
                }

                return true;
            } else if (this.overNotes(d, e)) {
                if (e >= this.detailsY()) {
                    this.detailOffset += i;
                } else {
                    this.first += i;
                }

                return true;
            } else {
                return super.m_6050_(d, e, f);
            }
        }
    }

    Font pdaFont() {
        return this.f_96547_;
    }

    void pdaAddWidget(AbstractWidget abstractWidget) {
        this.m_142416_(abstractWidget);
    }

    boolean pdaComms() {
        return this.tab == PdaMapScreen.Tab.COMMS;
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        return this.pdaChat.key(i) ? true : super.m_7933_(i, j, k);
    }

    record Entry(String id, String kind, String label, String body, Integer x, Integer z, boolean exact, String dim, int radius) {
    }

    record Radiogram(String id, String label, String body, String clip, Integer channel, Integer frequency, Long received) {
    }

    private record Row(String id, String title, String body) {
    }

    private static enum Tab {
        MAP,
        ACTIVITIES,
        LEADS,
        MARKERS,
        NPC,
        VEHICLES,
        TASKS,
        COMMS;
    }
}
