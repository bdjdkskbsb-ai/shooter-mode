package dev.shootermode.data;

public record SettingDef(String key, String group, String label, SettingDef.Type type, double min, double max, double def) {
    public static enum Type {
        BOOL,
        INT,
        FLOAT;
    }
}
