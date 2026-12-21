package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.shootermode.data.Settings;
import java.util.ArrayDeque;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent.Chat;
import net.minecraftforge.client.event.RenderGuiEvent.Post;
import net.minecraftforge.common.MinecraftForge;

final class FieldNotices {
    private static final long VIEW_NS = 4000000000L;
    private static final long WAIT_NS = 45000000000L;
    private static final int PANEL = -350806760;
    private static final int EDGE = -10984363;
    private static final int PAPER = -987416;
    private static final int AMBER = -614066;
    private static final int GREEN = -5649260;
    private static final int YELLOW = -12447;
    private static final ArrayDeque<FieldNotices.Notice> queue = new ArrayDeque<>(4);
    private static Object connection;

    private FieldNotices() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(FieldNotices::render);
        MinecraftForge.EVENT_BUS.addListener(FieldNotices::chat);
        MinecraftForge.EVENT_BUS.addListener(FieldNotices::logout);
    }

    static boolean receive(String string, String string1) {
        if (!"fieldNotice".equals(string)) {
            return false;
        } else if (string1 != null && string1.length() <= 1024) {
            try {
                JsonObject jsonObject = JsonParser.parseString(string1).getAsJsonObject();
                String string2 = clean(word(jsonObject.get("text")), 200);
                String string3 = word(jsonObject.get("tone"));
                if (string2.isEmpty()) {
                    return true;
                }

                if (!"warning".equals(string3) && !"success".equals(string3)) {
                    string3 = "info";
                }

                Minecraft minecraft = Minecraft.m_91087_();
                if (minecraft.f_91074_ == null || minecraft.m_91403_() == null) {
                    return true;
                }

                if (!FieldUiState.prefersField()) {
                    minecraft.f_91074_.m_5661_(Component.m_237113_(string2), false);
                } else {
                    enqueue(minecraft.m_91403_(), string2, string3, System.nanoTime());
                }
            } catch (RuntimeException runtimeException) {
            }

            return true;
        } else {
            return true;
        }
    }

    private static String word(JsonElement jsonElement) {
        return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString() ? jsonElement.getAsString() : "";
    }

    static String clean(String string, int i) {
        StringBuilder stringBuilder = new StringBuilder(i);

        for (int j = 0; j < string.length() && stringBuilder.length() < i; j++) {
            char c = string.charAt(j);
            if (c == 167) {
                j++;
            } else if (!Character.isISOControl(c) && Character.getType(c) != 16) {
                if (Character.isHighSurrogate(c)) {
                    if (j + 1 < string.length() && Character.isLowSurrogate(string.charAt(j + 1)) && stringBuilder.length() + 2 <= i) {
                        stringBuilder.append(c).append(string.charAt(++j));
                    }
                } else if (!Character.isLowSurrogate(c)) {
                    stringBuilder.append(c);
                }
            } else if ((c == '\n' || c == '\r' || c == '\t') && stringBuilder.length() > 0 && stringBuilder.charAt(stringBuilder.length() - 1) != ' ') {
                stringBuilder.append(' ');
            }
        }

        return stringBuilder.toString().strip();
    }

    static void enqueue(Object object, String string, String string1, long l) {
        if (object != null) {
            if (connection != object) {
                queue.clear();
                connection = object;
            }

            expire(l);
            FieldNotices.Notice notice = queue.peekLast();
            if (notice == null || !notice.text.equals(string) || !notice.tone.equals(string1) || l - notice.born >= 500000000L) {
                while (queue.size() >= 4) {
                    queue.removeFirst();
                }

                queue.addLast(new FieldNotices.Notice(string, string1, l));
            }
        }
    }

    private static void expire(long l) {
        Iterator iterator = queue.iterator();

        while (iterator.hasNext()) {
            FieldNotices.Notice notice = (FieldNotices.Notice)iterator.next();
            if (notice.seen == 0L ? l - notice.born > 45000000000L : l - notice.seen >= 4000000000L) {
                iterator.remove();
            }
        }
    }

    private static void logout(LoggingOut loggingOut) {
        clear();
    }

    static void clear() {
        queue.clear();
        connection = null;
    }

    private static void render(Post post) {
        draw(Minecraft.m_91087_(), post.getGuiGraphics(), System.nanoTime());
    }

    static void draw(Minecraft minecraft, GuiGraphics guiGraphics, long l) {
        if (connection == minecraft.m_91403_() && minecraft.f_91074_ != null) {
            expire(l);
            if (!queue.isEmpty() && minecraft.f_91080_ == null && !minecraft.f_91066_.f_92062_ && FieldUiState.enabled(minecraft)) {
                int i = guiGraphics.m_280182_();
                int j = guiGraphics.m_280206_();
                if (i >= 170 && j >= 110 && !QuickField.visible(minecraft)) {
                    boolean bl = ClientState.inMatch();
                    boolean bl1 = bl && "RUNNING".equals(ClientState.str("st"));
                    boolean bl2 = bl1
                        && !"br".equals(ClientState.str("mode"))
                        && ClientState.num("team") >= 0
                        && "ALIVE".equals(ClientState.status())
                        && Settings.bool("radarEnabled");
                    int k = Math.min("capture".equals(ClientState.str("mode")) ? 340 : 244, i - 16);
                    boolean bl3 = bl2 && (i - k) / 2 >= 98;
                    boolean bl4 = bl2 && !bl3 && i >= 207;
                    int m = bl4 ? 99 : 8;
                    int n = !bl ? 8 : (bl3 && j >= 176 ? 100 : matchNoticeTop(j, bl2));
                    FieldDisplay.Layout layout = FieldDisplay.plan(minecraft, i, j);
                    int o = Math.min(j - 4, n + 76);
                    if (layout.status().w() > 0) {
                        o = Math.min(o, layout.status().y() - 3);
                    }

                    if (layout.devices().w() > 0) {
                        o = Math.min(o, layout.devices().y() - 3);
                    }

                    int p = Math.min(188, i - m - 8);
                    FieldDisplay.Box box = layout.nativePanel();
                    if (box.overlaps(new FieldDisplay.Box(m, n, p, Math.max(0, o - n)))) {
                        o = Math.min(o, box.y() - 2);
                    }

                    if (p >= 100 && n + 23 <= o) {
                        Font font = minecraft.f_91062_;

                        for (FieldNotices.Notice notice : queue) {
                            if (n + 23 > o) {
                                break;
                            }

                            if (notice.seen == 0L) {
                                notice.seen = l;
                            }

                            String string = notice.tone;

                            int q = switch (string) {
                                case "success" -> -5649260;
                                case "warning" -> -12447;
                                default -> -614066;
                            };
                            int r = Math.max(100, Math.min(p, font.m_92895_(notice.text) + 20));
                            TerminalUi.panel(guiGraphics, m, n, r, 22, -350806760, -10984363);
                            guiGraphics.m_280509_(m + 3, n + 3, m + 5, n + 19, q);
                            TerminalUi.label(guiGraphics, font, notice.text, m + 9, n + 7, r - 16, -987416);
                            n += 26;
                        }
                    }
                }
            }
        } else {
            clear();
        }
    }

    private static int matchNoticeTop(int i, boolean bl) {
        return i >= 123 ? 55 : (bl ? 55 : 53);
    }

    private static void chat(Chat chat) {
        Minecraft minecraft = Minecraft.m_91087_();
        GuiGraphics guiGraphics = chat.getGuiGraphics();
        int i = guiGraphics.m_280182_();
        int j = guiGraphics.m_280206_();
        if (minecraft.f_91080_ == null
            && !minecraft.f_91066_.f_92062_
            && minecraft.m_91288_() == minecraft.f_91074_
            && FieldHud.panelWidth(i, j) != 0
            && FieldUiState.enabled(minecraft)) {
            chat.setPosY(Math.min(chat.getPosY(), Math.max(31, j - (ClientState.inMatch() ? 46 : 78))));
        }
    }

    private static final class Notice {
        final String text;
        final String tone;
        final long born;
        long seen;

        Notice(String string, String string1, long l) {
            this.text = string;
            this.tone = string1;
            this.born = l;
        }
    }
}
