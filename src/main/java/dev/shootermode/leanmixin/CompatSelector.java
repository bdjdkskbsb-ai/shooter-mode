package dev.shootermode.leanmixin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class CompatSelector implements IMixinConfigPlugin {
    @Override
    public void onLoad(String string) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> set, Set<String> set1) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String string, ClassNode classNode, String string1, IMixinInfo iMixinInfo) {
    }

    @Override
    public void postApply(String string, ClassNode classNode, String string1, IMixinInfo iMixinInfo) {
    }

    private static boolean verified(Object object) throws ReflectiveOperationException {
        Object object1 = object.getClass().getMethod("getOwningFile").invoke(object);
        Object object2 = object1.getClass().getMethod("getFile").invoke(object1);
        Path path = (Path)object2.getClass().getMethod("getFilePath").invoke(object2);
        if (!Files.isRegularFile(path)) {
            return false;
        } else {
            try {
                int i;
                try (InputStream inputStream = Files.newInputStream(path)) {
                    MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
                    byte[] b = new byte[65536];

                    while ((i = inputStream.read(b)) > 0) {
                        messageDigest.update(b, 0, i);
                    }

                    return HexFormat.of().formatHex(messageDigest.digest()).equals("dd5d66221097de2da5be685f3b6200b5203cc2845fbde26cb815fc0fe4a13a81");
                }

                
            } catch (IOException | NoSuchAlgorithmException noSuchAlgorithmException) {
                return false;
            }
        }
    }

    @Override
    public boolean shouldApplyMixin(String string1, String string) {
        if (!string.endsWith(".Sbw088Origins")) {
            return true;
        } else {
            try {
                Class class_ = Class.forName("net.minecraftforge.fml.loading.FMLLoader");
                Object object = class_.getMethod("getLoadingModList").invoke(null);
                Iterable iterable = (Iterable)object.getClass().getMethod("getMods").invoke(object);
                boolean bl = false;

                for (Object object1 : iterable) {
                    Object object2 = object1.getClass().getMethod("getModId").invoke(object1);
                    if ("leaningornot".equals(object2)) {
                        return false;
                    }

                    if ("superbwarfare".equals(object2)) {
                        bl = "0.8.8".equals(String.valueOf(object1.getClass().getMethod("getVersion").invoke(object1))) && verified(object1);
                    }
                }

                return bl;
            } catch (RuntimeException | LinkageError | ReflectiveOperationException reflectiveOperationException) {
                return false;
            }
        }
    }
}
