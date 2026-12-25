package dev.shootermode.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.shootermode.survival.pack.FieldLoadout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import org.lwjgl.glfw.GLFW;

/** Six live pocket slots. Holding the key only opens a non-pausing UI; releasing it selects, never uses, an item. */
public final class PocketRadial extends Screen {
    static final KeyMapping KEY = new KeyMapping("key.shootermode.radial_pockets", KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.shootermode");
    private static final int PANEL = 0xe5161719;
    private static final int OCCUPIED = 0xf02c2e31;
    private static final int EMPTY = 0xe1191a1c;
    private static final int EDGE = 0xff686c72;
    private static final int ACCENT = 0xffeeeeef;
    private static final int FOCUS = 0xf0505359;
    private static final int TEXT = 0xffeeeeef;
    private static final int MUTED = 0xffa4a7ac;
    private static final double STEP = 2 * Math.PI / FieldLoadout.POCKETS;

    private final LocalPlayer owner;
    private final Object connection;
    private final InputConstants.Key trigger;
    private final RadialMovement movement;
    private int cx, cy, outer, inner;
    private double mouseX, mouseY;
    private boolean finished;
    private List<Run> runs = List.of();

    private PocketRadial(Minecraft mc) {
        super(Component.m_237115_("gui.shootermode.pockets.title"));
        owner = mc.f_91074_;
        connection = mc.m_91403_();
        trigger = KEY.getKey();
        movement = new RadialMovement(mc.f_91066_);
    }

    static void keys(RegisterKeyMappingsEvent event) {
        event.register(KEY);
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, PocketRadial::key);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, PocketRadial::mouse);
    }

    private static boolean eligible(Minecraft mc) {
        LocalPlayer player = mc.f_91074_;
        return player != null && mc.f_91073_ != null && mc.m_91403_() != null
            && mc.m_91302_() && mc.m_91288_() == player && !mc.f_91066_.f_92062_
            && mc.m_91268_().m_85445_() >= 218 && mc.m_91268_().m_85446_() >= 124
            && player.m_6084_() && !player.m_5833_() && !player.m_7500_()
            && player.m_20202_() == null && !player.m_6117_()
            && player.f_36096_ == player.f_36095_ && player.f_36095_.m_142621_().m_41619_()
            && FieldUiState.enabled(mc)
            && (!ClientState.inMatch() || "ALIVE".equals(ClientState.status()) && !"ENDING".equals(ClientState.str("st")));
    }

    /** The default wheel owns unmodified default V conflicts only while our live field UI is active.
        Never rewrite another mapping or override a custom conflicting assignment. */
    private static boolean defaultV() {
        return KEY.getKey().m_84868_() == InputConstants.Type.KEYSYM && KEY.getKey().m_84873_() == GLFW.GLFW_KEY_V
            && KEY.getKeyModifier() == KeyModifier.NONE && KEY.getKey().equals(KEY.m_90861_());
    }

    private static boolean knownVOverlap(KeyMapping other) {
        return defaultV() && other.getKeyModifier() == KeyModifier.NONE
            && other.getDefaultKeyModifier() == KeyModifier.NONE && other.getKey().equals(other.m_90861_())
            && SurvivalControls.same(KEY, other);
    }

    /** Observe only this screen's ordinary movement input; never write a global KeyMapping. */
    public static void observeMovement(Minecraft mc, long window, int key, int scan, int action, int modifiers) {
        if (window == mc.m_91268_().m_85439_() && mc.f_91080_ instanceof PocketRadial wheel && wheel.valid()) {
            wheel.movement.observe(key, scan, action, modifiers);
        }
    }

    /** Local read-through for vanilla movement; other screens and mappings retain their native state. */
    public static boolean movementDown(KeyMapping mapping) {
        Minecraft mc = Minecraft.m_91087_();
        if (mc.f_91080_ instanceof PocketRadial wheel && wheel.movement.contains(mapping)) {
            return wheel.valid() && wheel.movement.down(mapping);
        }
        return mapping.m_90857_();
    }

    /** Called before the Forge raw-key broadcast, so a default-V addon cannot consume the same
        ordinary field press first. All keys/screens outside this successful capture are unchanged. */
    public static boolean captureDefaultV(Minecraft mc, long window, int key, int scan, int action, int modifiers) {
        if (window != mc.m_91268_().m_85439_() || key != GLFW.GLFW_KEY_V) return false;
        if (mc.f_91080_ instanceof PocketRadial wheel && wheel.trigger.m_84868_() == InputConstants.Type.KEYSYM
                && wheel.trigger.m_84873_() == key && defaultV()) {
            if (action == GLFW.GLFW_RELEASE) wheel.release();
            return action == GLFW.GLFW_RELEASE || action == GLFW.GLFW_REPEAT || action == GLFW.GLFW_PRESS;
        }
        int modMask = GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER;
        return action == GLFW.GLFW_PRESS && (modifiers & modMask) == 0 && defaultV() && KEY.m_90832_(key, scan) && open(mc);
    }

    private static boolean open(Minecraft mc) {
        if (mc.f_91080_ != null || !eligible(mc) || QuickField.visible(mc)
                || KEY.m_90862_() || !KEY.isConflictContextAndModifierActive()) return false;
        for (KeyMapping other : mc.f_91066_.f_92059_) {
            if (other != KEY && SurvivalControls.same(KEY, other)
                    && other.isConflictContextAndModifierActive() && !knownVOverlap(other)) return false;
        }
        PocketRadial screen = new PocketRadial(mc);
        mc.m_91152_(screen);
        if (mc.f_91080_ != screen) return false;
        // A successful radial press belongs to this UI, not overlapping default assignments.
        for (KeyMapping other : mc.f_91066_.f_92059_) {
            if (other == KEY || knownVOverlap(other)) {
                while (other.m_90859_()) { }
                other.m_7249_(false);
            }
        }
        return true;
    }

    private static void key(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && KEY.m_90832_(event.getKey(), event.getScanCode())) {
            open(Minecraft.m_91087_());
        }
    }

    private static void mouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() == GLFW.GLFW_PRESS && KEY.m_90830_(event.getButton())
                && open(Minecraft.m_91087_())) event.setCanceled(true);
    }

    @Override protected void m_7856_() {
        cx = f_96543_ / 2;
        cy = f_96544_ / 2;
        outer = Math.max(30, Math.min(93, Math.min(cx - 8, cy - 17)));
        inner = Math.max(12, (int)Math.round(outer * .36));
        // Start on the unselected center, independent of last cursor position or old selection.
        mouseX = cx;
        mouseY = cy;
        var window = f_96541_.m_91268_();
        if (f_96543_ > 0 && f_96544_ > 0) {
            GLFW.glfwSetCursorPos(window.m_85439_(),
                cx * (double)window.m_85443_() / f_96543_, cy * (double)window.m_85444_() / f_96544_);
        }
        List<Run> geometry = new ArrayList<>();
        // Cache horizontal spans. This makes the six radial segments actual annular sectors,
        // with no per-frame trigonometry for each pixel and no dependency on a texture pack.
        for (int y = -outer; y <= outer; y++) {
            int from = -outer;
            int last = paint(from, y);
            for (int x = from + 1; x <= outer + 1; x++) {
                int next = x <= outer ? paint(x, y) : -1;
                if (next != last) {
                    if (last >= 0) geometry.add(new Run(from, x, y, last));
                    from = x;
                    last = next;
                }
            }
        }
        runs = List.copyOf(geometry);
    }

    /** Top is pocket one, then clockwise around six fixed slots. Center/outside never select. */
    static int sector(double x, double y, double inner, double outer) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) return -1;
        double distance2 = x * x + y * y;
        if (distance2 < inner * inner || distance2 > outer * outer) return -1;
        return Math.floorMod((int)Math.floor(Math.atan2(x, -y) / STEP + .5), FieldLoadout.POCKETS);
    }

    private int paint(int x, int y) {
        double radius = Math.hypot(x + .5, y + .5);
        if (radius > outer) return -1;
        if (radius < inner) return 12;
        int n = sector(x + .5, y + .5, inner, outer);
        if (n < 0) return -1;
        double delta = Math.atan2(x + .5, -y - .5) / STEP;
        double border = (.5 - Math.abs(delta - Math.rint(delta))) * STEP * radius;
        return radius > outer - 1.4 || radius < inner + 1.2 || border < .85 ? n + 6 : n;
    }

    private ItemStack stack(int pocket) {
        return owner.m_150109_().m_8020_(FieldLoadout.WEAPONS + pocket);
    }

    private boolean usable(int pocket) {
        return pocket >= 0 && pocket < FieldLoadout.POCKETS
            && !stack(pocket).m_41619_() && FieldLoadout.accepts(FieldLoadout.WEAPONS + pocket, stack(pocket));
    }

    private int candidate() {
        return sector(mouseX - cx, mouseY - cy, inner, outer);
    }

    private boolean valid() {
        return !finished && f_96541_ != null && f_96541_.f_91080_ == this
            && f_96541_.f_91074_ == owner && f_96541_.m_91403_() == connection && eligible(f_96541_);
    }

    @Override public boolean m_7043_() {
        return false;
    }

    @Override public void m_86600_() {
        if (!valid()) cancel();
    }

    @Override public void m_7861_() {
        // Replacement by inventory, disconnect, another screen etc. must not commit a slot.
        finished = true;
    }

    @Override public void m_7379_() {
        cancel();
    }

    private void cancel() {
        finished = true;
        if (f_96541_ != null && f_96541_.f_91080_ == this) f_96541_.m_91152_(null);
    }

    private void release() {
        int selected = valid() ? candidate() : -1;
        boolean commit = usable(selected);
        cancel();
        if (commit && f_96541_.f_91080_ == null && f_96541_.f_91074_ == owner
                && f_96541_.m_91403_() == connection && eligible(f_96541_)) {
            PocketActions.selectPocket(selected);
        }
    }

    @Override public void m_94757_(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    @Override public boolean m_7979_(double x, double y, int button, double dx, double dy) {
        m_94757_(x, y);
        return true;
    }

    @Override public boolean m_6375_(double x, double y, int button) {
        m_94757_(x, y);
        return true; // Hover and release the bound trigger; clicks cannot use an item.
    }

    @Override public boolean m_6348_(double x, double y, int button) {
        m_94757_(x, y);
        if (trigger.m_84868_() == InputConstants.Type.MOUSE && trigger.m_84873_() == button) release();
        return true;
    }

    @Override public boolean m_6050_(double x, double y, double delta) {
        return true;
    }

    @Override public boolean m_7933_(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            cancel();
        } else if (ClientBootstrap.FIELD_UI_TOGGLE.m_90832_(key, scan)
                && ClientBootstrap.FIELD_UI_TOGGLE.isConflictContextAndModifierActive()) {
            boolean toggle = valid();
            cancel();
            if (toggle && f_96541_.f_91080_ == null && FieldHud.visuals(f_96541_)) {
                FieldUiState.toggle(f_96541_);
            }
        } else if (openingShortcut(key, scan)) {
            // KeyboardHandler continues ordinary input dispatch after closing this screen.
            // Do not commit the hovered slot when the user requests a different interface.
            cancel();
            return false;
        }
        return true;
    }

    private boolean openingShortcut(int key, int scan) {
        var options = f_96541_.f_91066_;
        for (KeyMapping mapping : new KeyMapping[]{SurvivalControls.BAG, options.f_92092_,
                options.f_92098_, options.f_92100_, options.f_92101_,
                ClientBootstrap.OPEN_ADMIN, ClientBootstrap.OPEN_MAP, ClientBootstrap.OPEN_PACK}) {
            if (mapping.m_90832_(key, scan) && mapping.isConflictContextAndModifierActive()) return true;
        }
        return false;
    }

    @Override public boolean m_7920_(int key, int scan, int modifiers) {
        if ((trigger.m_84868_() == InputConstants.Type.KEYSYM && trigger.m_84873_() == key)
                || (trigger.m_84868_() == InputConstants.Type.SCANCODE && trigger.m_84873_() == scan)) release();
        return true;
    }

    private void centered(GuiGraphics g, String text, int x, int y, int color) {
        g.m_280056_(f_96547_, text, x - f_96547_.m_92895_(text) / 2, y, color, false);
    }

    private void label(GuiGraphics g, String title, int x, int y, int width, int color) {
        int measured = Math.max(1, f_96547_.m_92895_(title));
        if (measured <= width) {
            centered(g, title, x, y, color);
            return;
        }
        var pose = g.m_280168_();
        pose.m_85836_();
        try {
            float scale = (float)width / measured;
            pose.m_85837_(x, y, 0);
            pose.m_85841_(scale, scale, 1);
            centered(g, title, 0, 0, color);
        } finally {
            pose.m_85849_();
        }
    }

    private static String text(String key) {
        return Component.m_237115_("gui.shootermode.pockets." + key).getString();
    }

    @Override public void m_88315_(GuiGraphics g, int x, int y, float partialTick) {
        if (!valid()) return;
        int hover = candidate();
        boolean[] ready = new boolean[FieldLoadout.POCKETS];
        for (int i = 0; i < ready.length; i++) ready[i] = usable(i);
        g.m_286007_(() -> {
            for (Run run : runs) {
                int sector = run.paint;
                int color;
                if (sector == 12) color = PANEL;
                else if (sector >= 6) color = sector - 6 == hover && ready[hover] ? ACCENT : EDGE;
                else color = !ready[sector] ? EMPTY : sector == hover ? FOCUS : OCCUPIED;
                g.m_280509_(cx + run.left, cy + run.y, cx + run.right, cy + run.y + 1, color);
            }
        });

        String title = text("title");
        centered(g, title, cx, cy - outer - 12, TEXT);
        centered(g, "×", cx, cy - 4, MUTED);
        int radius = (inner + outer) / 2;
        for (int i = 0; i < ready.length; i++) {
            int sx = cx + (int)Math.round(Math.sin(i * STEP) * radius);
            int sy = cy - (int)Math.round(Math.cos(i * STEP) * radius);
            ItemStack item = stack(i);
            if (ready[i]) {
                g.m_280480_(item, sx - 8, sy - 11);
                g.m_280370_(f_96547_, item, sx - 8, sy - 11);
            } else {
                centered(g, "–", sx, sy - 10, MUTED);
            }
            String label = FieldActions.label(i + 2);
            label(g, label, sx, sy + 7, Math.max(18, (int)(radius * .82)), ready[i] && i == hover ? ACCENT : MUTED);
        }
        String info = hover >= 0 && !ready[hover] ? text("empty")
            : hover >= 0 ? FieldActions.label(hover + 2) + "  ·  " + text("release") : text("cancel");
        label(g, info, cx, cy + outer + 5, f_96543_ - 12, TEXT);
    }

    private record Run(int left, int right, int y, int paint) {}
}
