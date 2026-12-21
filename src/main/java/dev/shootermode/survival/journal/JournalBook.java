package dev.shootermode.survival.journal;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class JournalBook {
    static final int MAX_COORDINATE = 30000000;
    static final int AREA = 32;
    static final int MAX_RADIO_HISTORY = 4096;
    static final int MAX_RETIRED_RADIO = 8192;
    static final int RADIO_WIRE_LIMIT = 128;
    static final int MAX_TOTAL = 4200;
    static final int MAX_NAME = 32;
    static final int NPC_RANGE = 500;
    static final int MOVE_FLOOR = 4;
    static final int SEARCH_CELL = 64;
    static final int RADIO_RADIUS = 46;
    static final int RADIO_GOOD_RADIUS = 45;
    static final int RADIO_EXCELLENT_RADIUS = 20;
    static final int RADIO_EXACT_RADIUS = 0;
    static final int RADIO_RECEIVER_ONLY = -1;
    static final int ACTIVITY_RADIUS = 32;
    static final int MAX_LEAD = 320;
    private final ArrayList<JournalBook.Entry> entries = new ArrayList<>();
    private final HashMap<UUID, JournalBook.Entry> radio = new HashMap<>();
    private final Set<UUID> decodedRadio = new LinkedHashSet<>();
    private final Set<UUID> retiredRadio = new LinkedHashSet<>();

    private static int defaultRadius(JournalBook.Kind kind, String string) {
        if (kind == JournalBook.Kind.RADIO) {
            return string != null && !string.isBlank() ? 46 : -1;
        } else {
            return kind != JournalBook.Kind.ACTIVITY && kind != JournalBook.Kind.WAVE ? 0 : 32;
        }
    }

    static JournalBook.AllyMarker allyMarker(UUID uUID, UUID uUID1, JournalBook.Entry entry) {
        if (uUID != null && uUID1 != null && !uUID.equals(uUID1) && entry != null && entry.kind() == JournalBook.Kind.MARKER && entry.id() != null) {
            UUID uUID2 = UUID.nameUUIDFromBytes(("ally:" + uUID + ":" + uUID1 + ":" + entry.id()).getBytes(StandardCharsets.UTF_8));
            return new JournalBook.AllyMarker(uUID2, entry.label(), entry.x(), entry.z());
        } else {
            return null;
        }
    }

    List<JournalBook.Entry> entries() {
        return List.copyOf(this.entries);
    }

    List<JournalBook.Entry> visibleEntries() {
        ArrayList arrayList = new ArrayList(232);
        int i = 0;

        for (int j = this.entries.size() - 1; j >= 0; j--) {
            JournalBook.Entry entry = this.entries.get(j);
            if (entry.kind() != JournalBook.Kind.ACTIVITY && (entry.kind() != JournalBook.Kind.RADIO || entry.radius() != -1 && i++ < 128)) {
                arrayList.add(entry);
            }
        }

        Collections.reverse(arrayList);
        return List.copyOf(arrayList);
    }

    boolean hasRadioLead(UUID uUID) {
        return uUID != null && (this.decodedRadio.contains(uUID) || this.retiredRadio.contains(uUID));
    }

    List<UUID> consumedRadio() {
        return List.copyOf(this.decodedRadio);
    }

    void restoreConsumedRadio(UUID uUID) {
        if (uUID != null && !this.retiredRadio.contains(uUID) && this.decodedRadio.size() < 4096) {
            this.decodedRadio.add(uUID);
        }
    }

    List<UUID> retiredRadio() {
        return List.copyOf(this.retiredRadio);
    }

    void restoreRetiredRadio(UUID uUID) {
        if (uUID != null) {
            JournalBook.Entry entry = this.radio.remove(uUID);
            if (entry != null) {
                this.entries.remove(entry);
            }

            this.decodedRadio.remove(uUID);
            if (this.retiredRadio.add(uUID) && this.retiredRadio.size() > 8192) {
                this.retiredRadio.remove(this.retiredRadio.iterator().next());
            }
        }
    }

    boolean retireRadio(UUID uUID) {
        if (uUID != null && (this.radio.containsKey(uUID) || this.decodedRadio.contains(uUID))) {
            this.restoreRetiredRadio(uUID);
            return true;
        } else {
            return false;
        }
    }

    boolean knows(JournalBook.Kind kind, UUID uUID) {
        return this.find(kind, uUID) != null;
    }

    JournalBook.Entry find(JournalBook.Kind kind, UUID uUID) {
        if (kind != null && uUID != null) {
            if (kind == JournalBook.Kind.RADIO) {
                return this.radio.get(uUID);
            } else {
                for (JournalBook.Entry entry : this.entries) {
                    if (entry.kind() == kind && uUID.equals(entry.subject())) {
                        return entry;
                    }
                }

                return null;
            }
        } else {
            return null;
        }
    }

    boolean mark(String string, int i, int j) {
        String string1 = safeLabel(string);
        if (!string1.isEmpty() && valid(i, j) && this.count(JournalBook.Kind.MARKER) < JournalBook.Kind.MARKER.limit) {
            this.entries.add(new JournalBook.Entry(UUID.randomUUID(), JournalBook.Kind.MARKER, null, string1, i, j));
            return true;
        } else {
            return false;
        }
    }

    boolean removeMarker(UUID uUID) {
        return uUID != null && this.entries.removeIf(entry -> entry.kind() == JournalBook.Kind.MARKER && uUID.equals(entry.id()));
    }

    boolean renameMarker(UUID uUID, String string) {
        if (uUID == null) {
            return false;
        } else {
            String string1 = safeLabel(string);
            if (string1.isEmpty()) {
                return false;
            } else {
                for (int i = 0; i < this.entries.size(); i++) {
                    JournalBook.Entry entry = this.entries.get(i);
                    if (entry.kind() == JournalBook.Kind.MARKER && entry.id().equals(uUID)) {
                        if (!string1.equals(entry.label())) {
                            this.entries.set(i, new JournalBook.Entry(entry.id(), entry.kind(), null, string1, entry.x(), entry.z()));
                        }

                        return true;
                    }
                }

                return false;
            }
        }
    }

    boolean refresh(JournalBook.Kind kind, UUID uUID, int i, int j) {
        if ((kind == JournalBook.Kind.NPC || kind == JournalBook.Kind.VEHICLE) && valid(i, j)) {
            JournalBook.Entry entry = this.find(kind, uUID);
            if (entry == null) {
                return false;
            } else {
                long l = (long)i - entry.x();
                long m = (long)j - entry.z();
                if (l * l + m * m < 16L) {
                    return false;
                } else {
                    this.entries
                        .set(this.entries.indexOf(entry), new JournalBook.Entry(entry.id(), entry.kind(), entry.subject(), entry.label(), i, j, entry.body()));
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    static boolean trackable(double d, boolean bl, boolean bl1, boolean bl2) {
        return bl && bl1 && bl2 && Double.isFinite(d) && d >= 0.0 && d <= 250000.0;
    }

    boolean discover(JournalBook.Kind kind, UUID uUID, String string, int i, int j) {
        return this.discover(kind, uUID, string, i, j, "");
    }

    boolean discover(JournalBook.Kind kind, UUID uUID, String string, int i, int j, String string1) {
        if (kind == null || kind == JournalBook.Kind.MARKER || uUID == null || this.knows(kind, uUID)) {
            return false;
        } else if (!safeLabel(string).isEmpty() && valid(i, j)) {
            if (this.count(kind) >= kind.limit) {
                if (kind == JournalBook.Kind.RADIO) {
                    return false;
                }

                for (int k = 0; k < this.entries.size(); k++) {
                    if (this.entries.get(k).kind() == kind) {
                        this.entries.remove(k);
                        break;
                    }
                }
            }

            return this.restore(new JournalBook.Entry(UUID.randomUUID(), kind, uUID, string, i, j, string1));
        } else {
            return false;
        }
    }

    boolean decodeRadio(UUID uUID, String string, String string1, int i, int j, int k) {
        String string2 = safeLead(string1);
        if (uUID != null
            && !this.hasRadioLead(uUID)
            && this.decodedRadio.size() < 4096
            && !string2.isEmpty()
            && !safeLabel(string).isEmpty()
            && validRadioArea(i, j, k)) {
            JournalBook.Entry entry = this.find(JournalBook.Kind.RADIO, uUID);
            if (entry == null) {
                return this.restore(new JournalBook.Entry(UUID.randomUUID(), JournalBook.Kind.RADIO, uUID, string, i, j, string2, k));
            } else if (entry.radius() == -1 && entry.body().isEmpty()) {
                JournalBook.Entry entry1 = new JournalBook.Entry(entry.id(), entry.kind(), entry.subject(), entry.label(), i, j, string2, k);
                this.entries.remove(entry);
                this.entries.add(entry1);
                this.radio.put(uUID, entry1);
                this.restoreConsumedRadio(uUID);
                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    boolean addRadioLead(UUID uUID, String string, int i, int j) {
        JournalBook.Entry entry = this.find(JournalBook.Kind.RADIO, uUID);
        return entry != null && valid(i, j) && this.decodeRadio(uUID, entry.label(), string, searchCenter(i), searchCenter(j), 46);
    }

    boolean restore(JournalBook.Entry entry) {
        if (entry != null
            && entry.id() != null
            && entry.kind() != null
            && valid(entry.x(), entry.z())
            && this.entries.size() < 4200
            && this.count(entry.kind()) < entry.kind().limit
            && (entry.kind().equals(JournalBook.Kind.MARKER) || entry.subject() != null)
            && (entry.kind() != JournalBook.Kind.RADIO || !this.retiredRadio.contains(entry.subject()))
            && !this.entries.stream().anyMatch(entry3 -> entry3.id().equals(entry.id()))
            && !this.knows(entry.kind(), entry.subject())) {
            String string = safeLabel(entry.label());
            if (string.isEmpty()) {
                return false;
            } else {
                String string1 = entry.kind() == JournalBook.Kind.RADIO ? safeLead(entry.body()) : "";
                int i = defaultRadius(entry.kind(), string1);
                int j = entry.kind().exact ? entry.x() : coarse(entry.x());
                int k = entry.kind().exact ? entry.z() : coarse(entry.z());
                if (entry.kind() == JournalBook.Kind.RADIO && !string1.isEmpty()) {
                    i = entry.radius();
                    if (!validRadioRadius(i)) {
                        return false;
                    }

                    j = searchCenter(entry.x(), i);
                    k = searchCenter(entry.z(), i);
                }

                JournalBook.Entry entry1 = new JournalBook.Entry(
                    entry.id(), entry.kind(), entry.kind() == JournalBook.Kind.MARKER ? null : entry.subject(), string, j, k, string1, i
                );
                this.entries.add(entry1);
                if (entry.kind() == JournalBook.Kind.RADIO) {
                    this.radio.put(entry.subject(), entry1);
                    if (!string1.isEmpty()) {
                        this.restoreConsumedRadio(entry.subject());
                    }
                }

                return true;
            }
        } else {
            return false;
        }
    }

    private long count(JournalBook.Kind kind) {
        return kind == JournalBook.Kind.RADIO ? this.radio.size() : this.entries.stream().filter(entry -> entry.kind() == kind).count();
    }

    static boolean valid(int i, int j) {
        return Math.abs((long)i) <= 30000000L && Math.abs((long)j) <= 30000000L;
    }

    static boolean near(int i, int j, int k, int l) {
        if (valid(i, j) && valid(k, l)) {
            long m = (long)k - i;
            long n = (long)l - j;
            return m * m + n * n <= 65536L;
        } else {
            return false;
        }
    }

    static int coarse(int i) {
        int j = Math.floorDiv(i, 32) * 32 + 16;
        return Math.max(-30000000, Math.min(30000000, j));
    }

    static int searchCenter(int i) {
        return searchCenter(i, 46);
    }

    static boolean validRadioRadius(int i) {
        return i == 46 || i == 45 || i == 20 || i == 0;
    }

    static boolean validRadioArea(int i, int j, int k) {
        return validRadioRadius(k) && valid(i, j) && i == searchCenter(i, k) && j == searchCenter(j, k);
    }

    static int searchCenter(int i, int j) {
        byte b = switch (j) {
            case 0 -> 1;
            case 20 -> 24;
            case 45 -> 56;
            case 46 -> 64;
            default -> throw new IllegalArgumentException("Invalid radio radius");
        };
        long l = (long)Math.floorDiv(i, b) * b + b / 2;
        return (int)Math.max(-30000000L, Math.min(30000000L, l));
    }

    static String safeLead(String string) {
        if (string != null && string.length() <= 4096) {
            StringBuilder stringBuilder = new StringBuilder();
            boolean bl = false;
            int i = 0;
            int j = 0;

            while (j < string.length() && i < 320) {
                int k = string.codePointAt(j);
                j += Character.charCount(k);
                if (!Character.isWhitespace(k) && !Character.isSpaceChar(k)) {
                    int l = Character.getType(k);
                    if (!Character.isISOControl(k) && l != 16 && l != 19 && k != 167) {
                        if (bl && i + 1 < 320) {
                            stringBuilder.append(' ');
                            i++;
                        }

                        bl = false;
                        stringBuilder.appendCodePoint(k);
                        i++;
                    }
                } else {
                    bl = stringBuilder.length() > 0;
                }
            }

            return stringBuilder.toString();
        } else {
            return "";
        }
    }

    static String safeLabel(String string) {
        if (string != null && string.length() <= 128) {
            String string1 = Normalizer.normalize(string, Form.NFC);
            StringBuilder stringBuilder = new StringBuilder(32);
            int i = 0;
            boolean bl = false;
            int j = 0;

            while (j < string1.length() && i < 32) {
                int k = string1.codePointAt(j);
                j += Character.charCount(k);
                if (!Character.isWhitespace(k) && !Character.isSpaceChar(k)) {
                    if (Character.isLetterOrDigit(k) || k < 128 && ".,!?:;+-_()#".indexOf(k) >= 0) {
                        if (bl && i + 1 < 32) {
                            stringBuilder.append(' ');
                            i++;
                        }

                        bl = false;
                        stringBuilder.appendCodePoint(k);
                        i++;
                    }
                } else {
                    bl = stringBuilder.length() != 0;
                }
            }

            return stringBuilder.toString();
        } else {
            return "";
        }
    }

    record AllyMarker(UUID id, String label, int x, int z) {
    }

    record Entry(UUID id, JournalBook.Kind kind, UUID subject, String label, int x, int z, String body, int radius) {
        Entry(UUID uUID, JournalBook.Kind kind, UUID uUID1, String string, int i, int j, String string1) {
            this(uUID, kind, uUID1, string, i, j, string1, JournalBook.defaultRadius(kind, string1));
        }

        Entry(UUID uUID, JournalBook.Kind kind, UUID uUID1, String string, int i, int j) {
            this(uUID, kind, uUID1, string, i, j, "");
        }
    }

    static enum Kind {
        MARKER(24, true),
        NPC(32, true),
        VEHICLE(32, true),
        RADIO(4096, false),
        ACTIVITY(16, false),
        WAVE(16, false);

        final int limit;
        final boolean exact;

        private Kind(int j, boolean bl) {
            this.limit = j;
            this.exact = bl;
        }

        String wire() {
            return this == WAVE ? "activity" : this.name().toLowerCase(Locale.ROOT);
        }
    }
}
