package dev.shootermode.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.shootermode.ShooterMod;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import java.util.ArrayList;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Render SBW's fixed item perspective. Its GUI perspective intentionally selects a flat icon. */
final class FieldItemPreview {
    private static final int LIGHT = 0xF000F0;
    private static final WeakHashMap<BakedModel, ArrayList<Measurement>> CACHE = new WeakHashMap<>();
    private static final Vector3f KEY = new Vector3f(.35f, .8f, 1).normalize();
    private static final Vector3f FILL = new Vector3f(-.65f, -.25f, .8f).normalize();
    private record Measurement(CompoundTag tag, Bounds bounds) {}

    private FieldItemPreview() {}

    static void draw(GuiGraphics g, Font font, ItemStack stack, int x, int y, int w, int h, boolean turn) {
        if (stack.m_41619_() || w < 3 || h < 3) return;
        var id = ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        boolean sbw = id != null && "superbwarfare".equals(id.m_135827_());
        if ((sbw || FieldLoadout.gun(stack)) && model(g, stack, x, y, w, h, turn)) {
            g.m_280370_(font, stack, x + Math.max(0, w - 17), y + Math.max(0, h - 17));
            return;
        }
        // Ordinary items retain their GUI art, decorations and item-specific render extensions.
        int side = Math.min(20, Math.min(w, h)) - 2;
        PoseStack pose = g.m_280168_();
        pose.m_85836_();
        try {
            pose.m_85837_(x + (w - side) * .5, y + (h - side) * .5, 0);
            pose.m_85841_(side / 16f, side / 16f, 1);
            g.m_280480_(stack, 0, 0);
            g.m_280370_(font, stack, 0, 0);
        } finally {
            pose.m_85849_();
        }
    }

    static void cursor(GuiGraphics g, Font font, ItemStack stack, int x, int y, boolean turn) {
        int w = FieldLoadout.gun(stack) ? 18 * FieldGrid.width(stack, turn) : 18;
        int h = FieldLoadout.gun(stack) ? 18 * FieldGrid.height(stack, turn) : 18;
        PoseStack pose = g.m_280168_();
        pose.m_85836_();
        try {
            pose.m_85837_(0, 0, 140);
            draw(g, font, stack, x - w / 2, y - h / 2, w, h, turn);
        } finally {
            pose.m_85849_();
        }
    }

    private static void render(ItemStack stack, PoseStack pose, MultiBufferSource target, BakedModel model) {
        Minecraft.m_91087_().m_91291_().m_115143_(stack, ItemDisplayContext.FIXED, false, pose, target,
            LIGHT, OverlayTexture.f_118083_, model);
    }

    private static boolean model(GuiGraphics g, ItemStack stack, int x, int y, int w, int h, boolean rotated) {
        Minecraft mc = Minecraft.m_91087_();
        if (mc.f_91074_ == null || mc.f_91073_ == null) return false;
        // A renderer may initialize client-only tags. Do not let it edit the menu or a server snapshot.
        ItemStack display = stack.m_41777_();
        BakedModel model = null;
        try {
            model = mc.m_91291_().m_174264_(display, mc.f_91073_, mc.f_91074_, 0);
            // Pure generated items such as armour plates keep their native artwork.
            if (!FieldLoadout.gun(stack) && !model.m_7539_() && !model.m_7521_()) return false;
            ArrayList<Measurement> entries = CACHE.computeIfAbsent(model, unused -> new ArrayList<>());
            CompoundTag tag = stack.m_41783_();
            Bounds box = null;
            for (int i = 0; i < entries.size(); i++) {
                Measurement cached = entries.get(i);
                if (Objects.equals(cached.tag, tag)) {
                    if (cached.bounds == null) return false;
                    box = cached.bounds;
                    if (i != 0) entries.add(0, entries.remove(i));
                    break;
                }
            }
            if (box == null) {
                Bounds bounds = new Bounds();
                render(display, new PoseStack(), layer -> new Probe(bounds), model);
                box = bounds.valid() ? bounds : null;
                if (entries.size() >= 8) entries.remove(entries.size() - 1);
                entries.add(0, new Measurement(tag == null ? null : tag.m_6426_(), box));
                if (box == null) return false;
            }
            float scale = Math.min(((rotated ? h : w) - 3) / box.width(), ((rotated ? w : h) - 3) / box.height());
            if (!Float.isFinite(scale) || scale <= 0) return false;

            // GuiGraphics scissor coordinates are in screen units, including the board's scale and translation.
            Matrix4f parent = g.m_280168_().m_85850_().m_252922_();
            Vector3f a = parent.transformPosition(new Vector3f(x, y, 0));
            Vector3f b = parent.transformPosition(new Vector3f(x + w, y + h, 0));
            PoseStack pose = new PoseStack();
            pose.m_252931_(parent);
            pose.m_85837_(x + w * .5, y + h * .5, 150);
            if (rotated) pose.m_252781_(new Quaternionf().rotationZ((float)Math.PI * .5f));
            pose.m_252931_(new Matrix4f().scaling(1, -1, 1));
            pose.m_85841_(scale, scale, scale);
            pose.m_85837_(-box.centerX(), -box.centerY(), -box.centerZ());
            g.m_280262_();
            g.m_280588_((int)Math.floor(a.x), (int)Math.floor(a.y), (int)Math.ceil(b.x), (int)Math.ceil(b.y));
            try {
                // The broad face is parallel to the screen. Light it from the front, then restore GUI lighting.
                RenderSystem.setShaderLights(KEY, FILL);
                render(display, pose, g.m_280091_(), model);
            } finally {
                try { g.m_280091_().m_109911_(); }
                finally { Lighting.m_84931_(); g.m_280618_(); }
            }
            return true;
        } catch (RuntimeException | LinkageError incompatible) {
            // Keep the item accessible when a resource pack or optional renderer cannot provide this view.
            if (model != null) {
                var entries = CACHE.computeIfAbsent(model, unused -> new ArrayList<>());
                if (entries.size() >= 8) entries.remove(entries.size() - 1);
                CompoundTag tag = stack.m_41783_();
                entries.add(0, new Measurement(tag == null ? null : tag.m_6426_(), null));
            }
            ShooterMod.LOGGER.warn("Cannot preview {} using its fixed perspective", stack.m_41720_(), incompatible);
            return false;
        }
    }

    /** Measure actual vertices including the active resource pack, LOD and attachments. Never retain mesh data. */
    private static final class Bounds {
        float minX = Float.POSITIVE_INFINITY, minY = minX, minZ = minX;
        float maxX = Float.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
        void add(float x, float y, float z) {
            minX = Math.min(minX, x); maxX = Math.max(maxX, x);
            minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
        }
        float width() { return maxX - minX; }
        float height() { return maxY - minY; }
        float centerX() { return (minX + maxX) * .5f; }
        float centerY() { return (minY + maxY) * .5f; }
        float centerZ() { return (minZ + maxZ) * .5f; }
        boolean valid() { return width() > .001f && height() > .001f && Float.isFinite(width() + height() + centerZ()); }
    }

    private record Probe(Bounds bounds) implements VertexConsumer {
        @Override public VertexConsumer m_5483_(double x, double y, double z) {
            bounds.add((float)x, (float)y, (float)z);
            return this;
        }
        @Override public VertexConsumer m_6122_(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer m_7421_(float u, float v) { return this; }
        @Override public VertexConsumer m_7122_(int u, int v) { return this; }
        @Override public VertexConsumer m_7120_(int u, int v) { return this; }
        @Override public VertexConsumer m_5601_(float x, float y, float z) { return this; }
        @Override public void m_5752_() {}
        @Override public void m_7404_(int r, int g, int b, int a) {}
        @Override public void m_141991_() {}
    }
}
