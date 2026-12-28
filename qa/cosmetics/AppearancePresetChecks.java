import dev.shootermode.cosmetic.AppearancePreset;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import javax.imageio.ImageIO;

public final class AppearancePresetChecks {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected resource root");
        String[] ids = {"surveyor", "trail_courier", "workshop_traveler"};
        String[] digests = {
                "fec2a40498a4ba42b8f6998aa30d199aa09156eb97b0c1ad20927179190d2d56",
                "d7f212287e49b6d2166bb26619faddaf2a04ad85bf752a524f3519b32c5751ec",
                "c6de929aba336169d5011504427294d00522b91c4482c127cc30c2553d1b053f"
        };
        byte[] pngSignature = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
        AppearancePreset[] presets = AppearancePreset.values();
        check(presets.length == ids.length, "exactly three supported presets");
        HashSet<String> seen = new HashSet<>();
        Path root = Path.of(args[0]).toAbsolutePath().normalize();
        Path assets = root.resolve("assets/shootermode");
        for (int i = 0; i < presets.length; i++) {
            AppearancePreset preset = presets[i];
            String id = ids[i];
            check(preset.id().equals(id), "stable id: " + id);
            check(seen.add(id), "unique id: " + id);
            check(AppearancePreset.forExplicitChoice(id).orElseThrow() == preset, "exact choice: " + id);
            check(AppearancePreset.forLegacyOrInvalid(id) == preset, "known legacy value: " + id);
            String expected = "textures/cosmetic/" + id + ".png";
            check(preset.texturePath().equals(expected), "fixed path: " + id);
            Path imagePath = assets.resolve(preset.texturePath()).normalize();
            check(imagePath.startsWith(assets.resolve("textures/cosmetic")), "bounded resource path");
            byte[] bytes = Files.readAllBytes(imagePath);
            check(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(digests[i]), "approved bytes: " + id);
            check(bytes.length > 33 && Arrays.equals(Arrays.copyOf(bytes, 8), pngSignature), "PNG signature: " + id);
            check(bytes[24] == 8 && bytes[25] == 6, "8-bit RGBA PNG: " + id);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            check(image != null && image.getWidth() == 256 && image.getHeight() == 256, "256x256: " + id);
            check(image.getColorModel().hasAlpha(), "alpha channel: " + id);
            int opaque = 0, transparent = 0, partial = 0;
            for (int y = 0; y < 256; y++) {
                for (int x = 0; x < 256; x++) {
                    int alpha = image.getRGB(x, y) >>> 24;
                    if (alpha == 255) opaque++;
                    else if (alpha == 0) transparent++;
                    else partial++;
                }
            }
            check(opaque == 26112, "opaque PLAYER UV texels: " + id);
            check(transparent == 39424, "transparent texels: " + id);
            check(partial == 0, "no partial alpha: " + id);
        }
        String[] invalid = {null, "", " ", "a", "surveyor\n", "Surveyor", "surveyor ", " trail_courier", "TRAIL_COURIER",
                "trail-courier", "workshop traveler", "../surveyor", "textures/cosmetic/surveyor.png",
                "shootermode:surveyor", "unknown", "0", "1", "2", "\u0000surveyor", "surveyor\u0000", "сурвейор"};
        for (String id : invalid) {
            check(AppearancePreset.forExplicitChoice(id).isEmpty(), "invalid choice: " + id);
            check(AppearancePreset.forLegacyOrInvalid(id) == AppearancePreset.SURVEYOR, "legacy fallback: " + id);
        }
        System.out.println("AppearancePreset checks=" + checks + " failures=0");
    }
}
