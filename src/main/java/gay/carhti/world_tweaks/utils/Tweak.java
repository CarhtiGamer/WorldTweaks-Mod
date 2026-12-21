package gay.carhti.world_tweaks.utils;

import gay.carhti.world_tweaks.config.Setting;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Tweak {
    private final String id;
    private final String nameKey;
    private final String descriptionKey;
    private final Category category;
    private final boolean defaultEnabled;
    private final Map<String, Setting<?>> settings = new LinkedHashMap<>();

    private boolean enabled;

    public Tweak(String id, Category category, boolean defaultEnabled) {
        this.id = id;
        this.nameKey = "tweak.world_tweaks." + id + ".name";
        this.descriptionKey = "tweak.world_tweaks." + id + ".description";
        this.category = category;
        this.defaultEnabled = defaultEnabled;
        this.enabled = defaultEnabled;
    }

    public <S extends Setting<?>> S addSetting(S setting) {
        setting.bindTranslationPrefix(this.id);
        this.settings.put(setting.id(), setting);
        return setting;
    }

    public String id() { return id; }
    public Component displayName() { return Component.translatable(nameKey); }
    public Component displayDescription() { return Component.translatable(descriptionKey); }
    public Category category() { return category; }
    public boolean isEnabled() { return enabled; }
    public boolean defaultEnabled() { return defaultEnabled; }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<Setting<?>> settings() {
        return List.copyOf(settings.values());
    }

    @SuppressWarnings("unchecked")
    public <T extends Setting<?>> T getSetting(String settingId, Class<T> clazz) {
        Setting<?> setting = settings.get(settingId);
        if (clazz.isInstance(setting)) {
            return (T) setting;
        }
        return null;
    }

    public boolean getBool(String settingId, boolean fallback) {
        Setting.BoolSetting setting = getSetting(settingId, Setting.BoolSetting.class);
        return setting != null ? setting.get() : fallback;
    }

    public int getInt(String settingId, int fallback) {
        Setting.IntSetting setting = getSetting(settingId, Setting.IntSetting.class);
        return setting != null ? setting.get() : fallback;
    }

    public double getDouble(String settingId, double fallback) {
        Setting.DoubleSetting setting = getSetting(settingId, Setting.DoubleSetting.class);
        return setting != null ? setting.get() : fallback;
    }

    @SuppressWarnings("unchecked")
    public <E extends Enum<E>> E getEnum(String settingId, E fallback) {
        Setting.EnumSetting<?> setting = getSetting(settingId, Setting.EnumSetting.class);
        if (setting != null) {
            Enum<?> value = setting.get();
            if (fallback.getDeclaringClass().isInstance(value)) {
                return (E) value;
            }
        }
        return fallback;
    }
}