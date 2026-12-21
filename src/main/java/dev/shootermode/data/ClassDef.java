package dev.shootermode.data;

import java.util.ArrayList;
import java.util.List;

public class ClassDef {
    public String id;
    public String name;
    public String description = "";
    public int limit = 0;
    public boolean canRevive = false;
    public List<ClassDef.KitEntry> kit = new ArrayList<>();

    public ClassDef() {
    }

    public ClassDef(String string, String string1) {
        this.id = string;
        this.name = string1;
    }

    public static class KitEntry {
        public int slot;
        public String nbt;

        public KitEntry() {
        }

        public KitEntry(int i, String string) {
            this.slot = i;
            this.nbt = string;
        }
    }
}
