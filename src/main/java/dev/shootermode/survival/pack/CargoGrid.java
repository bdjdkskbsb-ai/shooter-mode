package dev.shootermode.survival.pack;

import java.util.Arrays;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** A chest or vehicle keeps its own slot numbers. Secondary cells point to that same physical stack. */
public final class CargoGrid {
    private final int cols;
    private final int[] owner;
    private final int[] width;
    private final int[] height;

    public CargoGrid(BoardMenu menu, AbstractContainerMenu container, int skip) {
        cols = menu.cols();
        owner = new int[menu.cargo()];
        width = new int[owner.length];
        height = new int[owner.length];
        Arrays.fill(owner, -1);
        // Native containers, other mods and old saves can already contain tightly packed stacks.
        // Reserve every real source first so an expanded silhouette can never hide another item.
        for (int i = 0; i < owner.length; i++) {
            if (i != skip && !container.m_38853_(i).m_7993_().m_41619_()) owner[i] = i;
        }
        for (int i = 0; i < owner.length; i++) {
            if (owner[i] != i) continue;
            ItemStack stack = container.m_38853_(i).m_7993_();
            boolean turn = FieldGrid.turned(stack);
            int w = FieldGrid.width(stack, turn);
            int h = FieldGrid.height(stack, turn);
            if (!free(i, w, h, i)) w = h = 1;
            width[i] = w;
            height[i] = h;
            for (int y = 0; y < h; y++) Arrays.fill(owner, i + y * cols, i + y * cols + w, i);
        }
    }

    private boolean free(int anchor, int w, int h, int ignore) {
        if (anchor < 0 || anchor >= owner.length || anchor % cols + w > cols
                || anchor / cols + h > owner.length / cols) return false;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int occupied = owner[anchor + x + y * cols];
                if (occupied >= 0 && occupied != ignore) return false;
            }
        }
        return true;
    }

    public boolean fits(int cell, ItemStack stack, boolean turn) {
        return !stack.m_41619_() && free(cell, FieldGrid.width(stack, turn), FieldGrid.height(stack, turn), -1);
    }

    public int owner(int cell) { return owner[cell] < 0 ? cell : owner[cell]; }
    public int width(int cell) { return Math.max(1, width[owner(cell)]); }
    public int height(int cell) { return Math.max(1, height[owner(cell)]); }
}
