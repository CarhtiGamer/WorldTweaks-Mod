package gay.carhti.world_tweaks.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public abstract sealed class Setting<T> permits
        Setting.BoolSetting,
        Setting.IntSetting,
        Setting.DoubleSetting,
        Setting.EnumSetting {

    public interface OptionLabel {
        Component displayName();
    }

    /**
     * Describes a required option dependency for display in the config UI.
     */
    public record Requirement(String optionName, boolean requireOn) {}

    private final String id;
    private final T defaultValue;
    private String nameKey;
    private String descriptionKey;
    private T value;
    private final List<Requirement> requirements = new ArrayList<>();

    /**
     * Marks this setting as requiring another option to be in a specific state.
     * Displayed in the description as "Required Options: - <name> ON/OFF".
     */
    public void requires(String optionName, boolean requireOn) {
        this.requirements.add(new Requirement(optionName, requireOn));
    }

    public List<Requirement> requirements() {
        return requirements;
    }

    protected Setting(String id, T defaultValue) {
        this.id = id;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
        this.nameKey = "setting.world_tweaks." + id + ".name";
        this.descriptionKey = "setting.world_tweaks." + id + ".description";
    }

    public void bindTranslationPrefix(String tweakId) {
        String base = "setting.world_tweaks." + tweakId + "." + this.id;
        this.nameKey = base + ".name";
        this.descriptionKey = base + ".description";
    }

    public String id() { return id; }
    public Component displayName() { return Component.translatable(nameKey); }
    public Component displayDescription() { return Component.translatable(descriptionKey); }
    public T defaultValue() { return defaultValue; }
    public T get() { return value; }

    public void set(T newValue) {
        T clamped = clamp(newValue);
        if (!Objects.equals(this.value, clamped)) {
            this.value = clamped;
        }
    }

    protected T clamp(T raw) {
        return raw;
    }

    public abstract JsonElement toJson();
    public abstract void fromJson(JsonElement element);

    public static final class BoolSetting extends Setting<Boolean> {
        public BoolSetting(String id, boolean defaultValue) {
            super(id, defaultValue);
        }

        @Override
        public JsonElement toJson() {
            return new JsonPrimitive(get());
        }

        @Override
        public void fromJson(JsonElement element) {
            if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
                set(element.getAsBoolean());
            }
        }
    }

    public static final class IntSetting extends Setting<Integer> {
        private final int min;
        private final int max;
        private final int step;

        public IntSetting(String id, int defaultValue, int min, int max, int step) {
            super(id, defaultValue);
            this.min = min;
            this.max = max;
            this.step = Math.max(1, step);
        }

        public int min() { return min; }
        public int max() { return max; }
        public int step() { return step; }

        @Override
        protected Integer clamp(Integer raw) {
            return Math.clamp(raw, min, max);
        }

        @Override
        public JsonElement toJson() {
            return new JsonPrimitive(get());
        }

        @Override
        public void fromJson(JsonElement element) {
            if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
                set(element.getAsInt());
            }
        }
    }

    public static final class DoubleSetting extends Setting<Double> {
        private final double min;
        private final double max;
        private final double step;

        public DoubleSetting(String id, double defaultValue, double min, double max, double step) {
            super(id, defaultValue);
            this.min = min;
            this.max = max;
            this.step = Math.max(0.01, step);
        }

        public double min() { return min; }
        public double max() { return max; }
        public double step() { return step; }

        @Override
        protected Double clamp(Double raw) {
            return Math.clamp(raw, min, max);
        }

        @Override
        public JsonElement toJson() {
            return new JsonPrimitive(get());
        }

        @Override
        public void fromJson(JsonElement element) {
            if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
                set(element.getAsDouble());
            }
        }
    }

    public static final class EnumSetting<E extends Enum<E>> extends Setting<E> {
        private final Class<E> enumClass;

        public EnumSetting(String id, E defaultValue) {
            super(id, defaultValue);
            this.enumClass = defaultValue.getDeclaringClass();
        }

        public Class<E> enumClass() {
            return enumClass;
        }

        public Component optionDisplayName(E option) {
            if (option instanceof OptionLabel labeled) {
                return labeled.displayName();
            }
            return Component.literal(option.name());
        }

        @Override
        public JsonElement toJson() {
            return new JsonPrimitive(get().name());
        }

        @Override
        public void fromJson(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                JsonPrimitive prim = element.getAsJsonPrimitive();
                if (prim.isString()) {
                    try {
                        set(Enum.valueOf(enumClass, prim.getAsString()));
                    } catch (IllegalArgumentException ignored) {
                        set(defaultValue());
                    }
                } else if (prim.isNumber()) {
                    E[] constants = enumClass.getEnumConstants();
                    int idx = prim.getAsInt() - 1;
                    if (idx >= 0 && idx < constants.length) {
                        set(constants[idx]);
                    }
                }
            }
        }
    }

}