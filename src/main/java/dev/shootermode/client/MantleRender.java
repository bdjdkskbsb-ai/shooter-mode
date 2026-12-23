package dev.shootermode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;

/** Shares one server-directed pose between skin arms, the local model and remote player models. */
public final class MantleRender {
    private MantleRender() {}

    /** Mantle's existing first-person hand animation owns both arms while climbing. */
    public static boolean ownsHands(LocalPlayer player) {
        return MantleClient.arms(player) != null;
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, MantleRender::hands);
    }

    private static void hands(RenderHandEvent event) {
        Minecraft mc = Minecraft.m_91087_();
        LocalPlayer p = mc.f_91074_;
        MantleClient.Arms arms = MantleClient.arms(p);
        if (arms == null || mc.m_91288_() != p || !mc.f_91066_.m_92176_().m_90612_()
                || !(mc.m_91290_().m_114382_(p) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        arm(event, renderer, p, 1, arms.right());
        arm(event, renderer, p, -1, arms.left());
    }

    private static void arm(RenderHandEvent event, PlayerRenderer renderer, LocalPlayer p, int side, float lift) {
        PoseStack pose = event.getPoseStack();
        pose.m_85836_();
        try {
            pose.m_252880_(side * (.37F - .09F * lift), -.62F + .26F * lift, -.33F);
            pose.m_252781_(Axis.f_252403_.m_252977_(side * 9F));
            pose.m_252781_(Axis.f_252529_.m_252977_(-94F + 52F * lift));
            pose.m_252880_(side * .35F, -.03F, 0);
            if (side > 0) renderer.m_117770_(pose, event.getMultiBufferSource(), event.getPackedLight(), p);
            else renderer.m_117813_(pose, event.getMultiBufferSource(), event.getPackedLight(), p);
        } finally {
            pose.m_85849_();
        }
    }

    public static void animate(PlayerModel<?> model, Player player) {
        MantleClient.Arms arms = MantleClient.arms(player);
        if (arms == null) return;
        Minecraft mc = Minecraft.m_91087_();
        if (mc.f_91074_ == player && mc.f_91066_.m_92176_().m_90612_()) return;
        lift(model.f_102811_, model.f_103375_, arms.right(), 1);
        lift(model.f_102812_, model.f_103374_, arms.left(), -1);
        model.f_102813_.f_104203_ = -1.2F * arms.knee();
        model.f_102814_.f_104203_ = .38F * arms.knee();
        model.f_103377_.m_104315_(model.f_102813_);
        model.f_103376_.m_104315_(model.f_102814_);
    }

    private static void lift(ModelPart arm, ModelPart sleeve, float lift, int side) {
        arm.f_104203_ = -.22F - 2.53F * lift;
        arm.f_104204_ = 0;
        arm.f_104205_ = side * (.14F + .09F * lift);
        sleeve.m_104315_(arm);
    }
}
