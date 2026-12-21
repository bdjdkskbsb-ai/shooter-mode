package dev.shootermode.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.client.event.RenderGuiEvent.Post;
import net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.registries.ForgeRegistries;

final class FieldHud {
    private static final int PANEL = -401138408;
    private static final int EDGE = -10984363;
    private static final int TRACK = -12892614;
    private static final int TEXT = -987416;
    private static final int MUTED = -4274505;
    private static final int ACCENT = -614066;
    private static final int HEALTH = -1473674;
    private static final int ARMOR = -7029560;
    private static final int FOOD = -4271242;
    private static final int XP = -8279678;
    private static final int ABSORB = -12447;
    static final int ICON_ROW = 21;
    static final int ICON_COL = 26;
    static final int RESERVE_SBW = 72;
    private static final ClassValue<Boolean> GUNS = new ClassValue<Boolean>() {
        protected Boolean computeValue(Class<?> class_) {
            for (Class<?> class_x = class_; class_x != null; class_x = class_x.getSuperclass()) {
                if (class_x.getName().equals("com.atsuishio.superbwarfare.item.gun.GunItem")) {
                    return true;
                }
            }

            return false;
        }
    };
    private static int selected = -1;
    private static Item held;
    private static Object lastPlayer;
    private static long showUntil;

    static boolean superbWarfareGun(ItemStack itemStack) {
        return !itemStack.m_41619_() && GUNS.get(itemStack.m_41720_().getClass());
    }

    static boolean weapon(ItemStack itemStack) {
        return kind(itemStack) <= 1;
    }

    static int kind(ItemStack itemStack) {
        if (itemStack.m_41619_()) {
            return 3;
        } else {
            Item item = itemStack.m_41720_();
            if (item instanceof TridentItem || item instanceof BowItem || item instanceof CrossbowItem || superbWarfareGun(itemStack)) {
                return 0;
            } else if (item instanceof SwordItem) {
                return 1;
            } else {
                ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(item);
                if (resourceLocation == null) {
                    return 3;
                } else {
                    String string = resourceLocation.m_135815_();
                    if (!token(string, "knife")
                        && !token(string, "bayonet")
                        && !token(string, "dagger")
                        && !token(string, "karambit")
                        && !token(string, "machete")) {
                        return string.contains("launcher")
                                || string.endsWith("_ammo")
                                || string.endsWith("_round")
                                || string.startsWith("ammo_")
                                || !token(string, "grenade") && !token(string, "flashbang") && !token(string, "molotov")
                            ? 3
                            : 2;
                    } else {
                        return 1;
                    }
                }
            }
        }
    }

    static boolean token(String string, String string1) {
        return string.equals(string1) || string.startsWith(string1 + "_") || string.endsWith("_" + string1) || string.contains("_" + string1 + "_");
    }

    static FieldHud.Equipment equipped(Inventory inventory, ItemStack itemStack) {
        ArrayList arrayList = new ArrayList(3);
        ArrayList arrayList1 = new ArrayList(1);
        ArrayList arrayList2 = new ArrayList(2);
        ArrayList arrayList3 = new ArrayList(5);
        List list = List.of(arrayList, arrayList1, arrayList2, arrayList3);
        boolean bl = superbWarfareGun(itemStack);

        for (int i = 0; i < 9; i++) {
            ItemStack itemStack1 = inventory.m_8020_(i);
            bl |= superbWarfareGun(itemStack1);
            if (i != inventory.f_35977_ && !itemStack1.m_41619_()) {
                int j = kind(itemStack1);
                ((ArrayList)list.get(j)).add(new FieldHud.EquipmentEntry(itemStack1, i, j <= 1));
            }
        }

        if (!itemStack.m_41619_() && !superbWarfareGun(itemStack)) {
            int k = kind(itemStack);
            ((ArrayList)list.get(k)).add(new FieldHud.EquipmentEntry(itemStack, -1, k <= 1));
        }

        return new FieldHud.Equipment(arrayList, arrayList1, arrayList2, arrayList3, bl);
    }

    private FieldHud() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(FieldHud::hideVanilla);
        MinecraftForge.EVENT_BUS.addListener(FieldHud::render);
        QuickField.register();
        FieldNotices.register();
    }

    static boolean visuals(Minecraft minecraft) {
        LocalPlayer localPlayer = minecraft.f_91074_;
        if (localPlayer == null
            || !localPlayer.m_6084_()
            || localPlayer.m_5833_()
            || localPlayer.m_7500_()
            || minecraft.f_91073_ == null
            || minecraft.m_91403_() == null) {
            return false;
        } else if (FieldUiState.activeGame(minecraft)) {
            return true;
        } else {
            long l = FieldHudClock.matchAgeMillis(minecraft);
            String string = ClientState.status();
            return ClientState.inMatch() && l >= 0L && l <= 8000L && ("ALIVE".equals(string) || "DOWNED".equals(string));
        }
    }

    static int panelWidth(int i, int j) {
        return FieldDisplay.panelWidth(i, j);
    }

    private static boolean replacing(Minecraft minecraft, int i, int j) {
        return !minecraft.f_91066_.f_92062_
            && minecraft.f_91074_ != null
            && minecraft.m_91288_() == minecraft.f_91074_
            && panelWidth(i, j) > 0
            && FieldUiState.enabled(minecraft);
    }

    private static void hideVanilla(Pre pre) {
        Minecraft minecraft = Minecraft.m_91087_();
        GuiGraphics guiGraphics = pre.getGuiGraphics();
        if (replacing(minecraft, guiGraphics.m_280182_(), guiGraphics.m_280206_())) {
            if (pre.getOverlay() != null) {
                ResourceLocation resourceLocation = pre.getOverlay().id();
                if (VanillaGuiOverlay.HOTBAR.id().equals(resourceLocation)
                    || VanillaGuiOverlay.PLAYER_HEALTH.id().equals(resourceLocation)
                    || VanillaGuiOverlay.ARMOR_LEVEL.id().equals(resourceLocation)
                    || VanillaGuiOverlay.FOOD_LEVEL.id().equals(resourceLocation)
                    || VanillaGuiOverlay.EXPERIENCE_BAR.id().equals(resourceLocation)
                    || VanillaGuiOverlay.ITEM_NAME.id().equals(resourceLocation)) {
                    pre.setCanceled(true);
                }
            }
        }
    }

    private static void render(Post post) {
        FieldDisplay.render(post);
    }

    static void drawEquipment(GuiGraphics guiGraphics, Font font, FieldHud.Equipment equipment, int i, int j) {
        if (equipment.reservesAmmoHud()) {
            SideEquipmentRail.draw(guiGraphics, font, equipment, i, j);
        } else {
            ArrayList arrayList = new ArrayList<>(equipment.weapons());
            arrayList.addAll(equipment.blades());
            List list = equipment.grenades();
            List list1 = equipment.utility();
            int k = i - 6;
            int l = j - (equipment.reservesAmmoHud() ? 72 : 7);
            int m = Math.max(1, Math.min(3, (l - 6) / 21));
            if (j >= 174) {
                byte b = 3;
                byte c = 3;
                byte d = 3;
                int v = cols(arrayList.size(), b);
                int w = Math.max(Math.min(arrayList.size(), b), Math.min(list.size(), c)) * 26;
                drawGroup(guiGraphics, font, arrayList, k, l, b, -614066);
                drawGroup(guiGraphics, font, list, k, l - Math.max(1, v) * 21 - 6, c, -987416);
                drawGroup(guiGraphics, font, list1, k - w - (w > 0 ? 8 : 0), Math.min(l, j - 72), d, -4274505);
            } else {
                int n = Math.max(1, (Math.min(l, j - 72) - 4) / 21);
                int o = Math.max(2, cols(list1.size(), n));
                boolean bl = !arrayList.isEmpty() && !list.isEmpty();
                int p = Math.max(1, cols(arrayList.size(), bl ? Math.max(1, m - 1) : m));
                int q = Math.max(1, cols(list.size(), bl ? Math.max(1, m - 1) : m));
                int r = cols(arrayList.size(), p);
                int s = cols(list.size(), q);
                int t = Math.max(Math.min(arrayList.size(), p), Math.min(list.size(), q));
                boolean bl1 = r + s <= m && (t + Math.min(list1.size(), o)) * 26 + 16 <= i;
                if (!bl1) {
                    p = Math.max(1, cols(arrayList.size(), m));
                    q = Math.max(1, cols(list.size(), m));
                    t = Math.min(arrayList.size(), p) + Math.min(list.size(), q);
                }

                int u = k - t * 26 - (t > 0 ? 4 : 0);
                drawGroup(guiGraphics, font, arrayList, k, l, p, -614066);
                drawGroup(guiGraphics, font, list, bl1 ? k : k - Math.min(arrayList.size(), p) * 26, bl1 ? l - r * 21 : l, q, -987416);
                drawGroup(guiGraphics, font, list1, u, Math.min(l, j - 72), o, -4274505);
            }
        }
    }

    private static int cols(int i, int j) {
        return (i + j - 1) / j;
    }

    private static void drawGroup(GuiGraphics guiGraphics, Font font, List<FieldHud.EquipmentEntry> list, int i, int j, int k, int l) {
        int m = list.size();
        int n = cols(m, k);
        int o = m - (n - 1) * k;
        int p = 0;

        for (int q = 0; q < n; q++) {
            int r = q == 0 ? o : k;
            int s = j - (n - q) * 21;

            for (int t = 0; t < r; t++) {
                FieldHud.EquipmentEntry equipmentEntry = (FieldHud.EquipmentEntry)list.get(p++);
                int u = i - (r - t) * 26;
                guiGraphics.m_280480_(equipmentEntry.stack(), u + 2, s + 2);
                if (!equipmentEntry.weapon()) {
                    guiGraphics.m_280370_(font, equipmentEntry.stack(), u + 2, s + 2);
                }

                String string = equipmentEntry.index() < 0 ? "Д" : Integer.toString(equipmentEntry.index() + 1);
                guiGraphics.m_280056_(font, string, u + 19, s + 1, l, true);
            }
        }
    }

    private static void compactVital(GuiGraphics guiGraphics, Font font, int i, int j, int k, String string, String string1, float f, int l) {
        TerminalUi.label(guiGraphics, font, string, i, j, k, -4274505);
        TerminalUi.label(guiGraphics, font, string1, i, j + 9, k, -987416);
        guiGraphics.m_280509_(i, j + 18, i + k, j + 20, -12892614);
        if (f > 0.0F) {
            guiGraphics.m_280509_(i, j + 18, i + Math.round(k * f), j + 20, l);
        }
    }

    private static void vital(GuiGraphics guiGraphics, Font font, int i, int j, int k, String string, String string1, float f, int l, boolean bl) {
        TerminalUi.label(guiGraphics, font, string, i, j, 31, -4274505);
        int m = i + 34;
        int n = Math.max(18, Math.min(35, k - 72));
        guiGraphics.m_280509_(m, j + 3, m + n, j + 6, -12892614);
        if (f > 0.0F) {
            guiGraphics.m_280509_(m, j + 3, m + Math.round(n * f), j + 6, l);
        }

        TerminalUi.label(guiGraphics, font, string1, m + n + 4, j, k - 38 - n, bl ? -12447 : -987416);
    }

    static float ratio(float f, float g) {
        return g > 0.0F && Float.isFinite(g) && Float.isFinite(f) ? Math.max(0.0F, Math.min(1.0F, f / g)) : 0.0F;
    }

    record Equipment(
        List<FieldHud.EquipmentEntry> weapons,
        List<FieldHud.EquipmentEntry> blades,
        List<FieldHud.EquipmentEntry> grenades,
        List<FieldHud.EquipmentEntry> utility,
        boolean reservesAmmoHud
    ) {
    }

    record EquipmentEntry(ItemStack stack, int index, boolean weapon) {
    }
}
