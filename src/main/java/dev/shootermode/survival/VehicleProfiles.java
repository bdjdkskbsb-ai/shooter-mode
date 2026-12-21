package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

public final class VehicleProfiles {
    static final ResourceLocation TRUCK = id("superbwarfare", "truck");
    static final ResourceLocation URAL = SurvivalEquipment.VVP_URAL;
    static final ResourceLocation TIGR = id("vvp", "gaz_tigr");
    static final ResourceLocation APC = id("superbwarfare", "lav_150");
    static final ResourceLocation BMP = id("vvp", "bmp_3");
    static final ResourceLocation TANK = id("vvp", "t72_b3m");
    static final ResourceLocation TANK_90 = id("vvp", "t90_m");
    static final ResourceLocation HELI = id("superbwarfare", "ah_6");
    static final ResourceLocation MI8 = id("vvp", "mi_8");
    private static final List<VehicleProfiles.Category> CATEGORIES = List.of(
        new VehicleProfiles.Category(75, List.of(URAL, TIGR), List.of(TRUCK)),
        new VehicleProfiles.Category(17, List.of(BMP), List.of(APC)),
        new VehicleProfiles.Category(6, List.of(TANK, TANK_90), List.of()),
        new VehicleProfiles.Category(2, List.of(MI8), List.of(HELI))
    );
    private static final Map<ResourceLocation, VehicleProfiles.Profile> PROFILES = Map.of(
        TRUCK,
        new VehicleProfiles.Profile("грузовик", 1.5, 5.3, 3.4, false),
        URAL,
        new VehicleProfiles.Profile("Урал", 2.15, 3.8, 5.2, false),
        TIGR,
        new VehicleProfiles.Profile("Тигр", 1.85, 3.7, 3.4, false),
        APC,
        new VehicleProfiles.Profile("БТР", 1.65, 3.8, 3.3, false),
        BMP,
        new VehicleProfiles.Profile("БМП-3", 2.35, 4.75, 3.75, false),
        TANK,
        new VehicleProfiles.Profile("Т-72", 2.25, 4.55, 4.2, false),
        TANK_90,
        new VehicleProfiles.Profile("Т-90", 2.5, 5.0, 4.2, false),
        HELI,
        new VehicleProfiles.Profile("вертолёт", 7.25, 7.25, 5.0, true),
        MI8,
        new VehicleProfiles.Profile("Ми-8", 15.0, 17.0, 6.0, true)
    );

    private VehicleProfiles() {
    }

    private static ResourceLocation id(String string, String string1) {
        return new ResourceLocation(string, string1);
    }

    static VehicleProfiles.Profile profile(ResourceLocation resourceLocation) {
        return resourceLocation == null ? null : PROFILES.get(resourceLocation);
    }

    public static String label(ResourceLocation resourceLocation) {
        VehicleProfiles.Profile profile = profile(resourceLocation);
        return profile == null ? null : profile.label();
    }

    static VehicleProfiles.Span span(VehicleProfiles.Profile profile, boolean bl, double d, double e, double f) {
        return profile != null && Double.isFinite(d) && Double.isFinite(e) && Double.isFinite(f) && !(d <= 0.0) && !(e <= 0.0) && !(f <= 0.0)
            ? new VehicleProfiles.Span(
                Math.max(d / 2.0 + 0.15, bl ? profile.halfLength() : profile.halfWidth()),
                Math.max(e / 2.0 + 0.15, bl ? profile.halfWidth() : profile.halfLength()),
                Math.max(f + 0.2, profile.height())
            )
            : null;
    }

    static ResourceLocation resolve(ResourceLocation resourceLocation, Predicate<ResourceLocation> predicate) {
        if (profile(resourceLocation) == null) {
            return null;
        } else if (predicate.test(resourceLocation)) {
            return resourceLocation;
        } else {
            for (VehicleProfiles.Category category : CATEGORIES) {
                if (category.contains(resourceLocation)) {
                    List list = category.installed(predicate);
                    return list.isEmpty() ? null : (ResourceLocation)list.get(0);
                }
            }

            return null;
        }
    }

    static ResourceLocation pick(Predicate<ResourceLocation> predicate, IntUnaryOperator intUnaryOperator) {
        int i = 0;

        record Roll(int weight, List<ResourceLocation> types) {
        }

        ArrayList<Roll> arrayList = new ArrayList<>();
        for (VehicleProfiles.Category category : CATEGORIES) {
            List list = category.installed(predicate);
            if (!list.isEmpty()) {
                arrayList.add(new Roll(category.weight(), list));
                i += category.weight();
            }
        }

        if (i == 0) {
            return null;
        } else {
            int j = intUnaryOperator.applyAsInt(i);
            if (j >= 0 && j < i) {
                for (Roll candidateRoll : arrayList) {
                    if (j < candidateRoll.weight()) {
                        return candidateRoll.types().size() == 1 ? candidateRoll.types().get(0) : candidateRoll.types().get(intUnaryOperator.applyAsInt(candidateRoll.types().size()));
                    }

                    j -= candidateRoll.weight();
                }

                return null;
            } else {
                throw new IllegalArgumentException("Invalid vehicle RNG draw");
            }
        }
    }

    private record Category(int weight, List<ResourceLocation> preferred, List<ResourceLocation> fallback) {
        List<ResourceLocation> installed(Predicate<ResourceLocation> predicate) {
            List list = this.preferred.stream().filter(predicate).toList();
            return !list.isEmpty() ? list : this.fallback.stream().filter(predicate).toList();
        }

        boolean contains(ResourceLocation resourceLocation) {
            return this.preferred.contains(resourceLocation) || this.fallback.contains(resourceLocation);
        }
    }

    record Profile(String label, double halfWidth, double halfLength, double height, boolean vertical) {
    }

    record Span(double x, double z, double height) {
    }
}
