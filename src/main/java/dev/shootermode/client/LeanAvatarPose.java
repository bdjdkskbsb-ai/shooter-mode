package dev.shootermode.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

/** A render-local upper-body roll for the ordinary vanilla player model. */
public final class LeanAvatarPose {
    private LeanAvatarPose() {}

    public static final class Scope {
        private Frame frame;
        public final boolean resumeParent;

        public Scope(boolean resumeParent) {
            this.resumeParent = resumeParent;
        }

        public boolean active() {
            return frame != null && frame.applied;
        }

        public void pose(PlayerModel<?> model, float amount) {
            if (!Float.isFinite(amount) || Math.abs(amount) < .001F) return;
            frame = new Frame(model, (float)Math.toRadians(-17.0F * amount));
            frame.apply();
        }

        public void restore() {
            if (frame != null) frame.restore();
        }

        public void resume() {
            if (frame != null) frame.apply();
        }
    }

    private static final class Frame {
        private final ModelPart[] upper;
        private final float[][] original;
        private final float angle, cosine, sine, hipX, hipY;
        private boolean applied;

        Frame(PlayerModel<?> model, float angle) {
            this.angle = angle;
            cosine = (float)Math.cos(angle);
            sine = (float)Math.sin(angle);
            // The leg pivots are the existing animated waist anchor. Neither the
            // legs nor their skin overlays are altered, including crouched pose.
            hipX = (model.f_102813_.f_104200_ + model.f_102814_.f_104200_) * .5F;
            hipY = (model.f_102813_.f_104201_ + model.f_102814_.f_104201_) * .5F;
            upper = new ModelPart[]{
                model.f_102808_, model.f_102809_, model.f_102810_,
                model.f_102811_, model.f_102812_, model.f_103378_,
                model.f_103375_, model.f_103374_
            };
            original = new float[upper.length][3];
            for (int i = 0; i < upper.length; i++) {
                ModelPart part = upper[i];
                original[i][0] = part.f_104200_;
                original[i][1] = part.f_104201_;
                original[i][2] = part.f_104205_;
            }
        }

        void apply() {
            for (int i = 0; i < upper.length; i++) {
                ModelPart part = upper[i];
                float x = original[i][0] - hipX;
                float y = original[i][1] - hipY;
                part.f_104200_ = hipX + cosine * x - sine * y;
                part.f_104201_ = hipY + sine * x + cosine * y;
                // Vanilla applies Euler Z/Y/X in that order. Adding the world-
                // model Z roll preserves the existing yaw/pitch animation.
                part.f_104205_ = original[i][2] + angle;
            }
            applied = true;
        }

        void restore() {
            if (!applied) return;
            for (int i = 0; i < upper.length; i++) {
                ModelPart part = upper[i];
                part.f_104200_ = original[i][0];
                part.f_104201_ = original[i][1];
                part.f_104205_ = original[i][2];
            }
            applied = false;
        }
    }
}
