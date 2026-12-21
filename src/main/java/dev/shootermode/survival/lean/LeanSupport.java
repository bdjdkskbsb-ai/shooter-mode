package dev.shootermode.survival.lean;

public final class LeanSupport {
    private LeanSupport() {
    }

    public static boolean available() {
        return LeanSupport.Check.supported;
    }

    private static final class Check {
        static final boolean supported = detect();

        static boolean detect() {
            try {
                Class class_ = Class.forName("com.atsuishio.superbwarfare.item.gun.GunItem", false, LeanSupport.class.getClassLoader());
                return LeanHook.class.isAssignableFrom(class_);
            } catch (LinkageError | ClassNotFoundException classNotFoundException) {
                return false;
            }
        }
    }
}
