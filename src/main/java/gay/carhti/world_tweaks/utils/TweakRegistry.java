package gay.carhti.world_tweaks.utils;

import gay.carhti.world_tweaks.config.Setting;
import net.minecraft.network.chat.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TweakRegistry {
    public enum AutoToolEnchantPref implements Setting.OptionLabel {
        AUTO("option.world_tweaks.auto_tool.enchant_preference.auto"),
        SILK_TOUCH("option.world_tweaks.auto_tool.enchant_preference.silk_touch"),
        FORTUNE("option.world_tweaks.auto_tool.enchant_preference.fortune"),
        NONE("option.world_tweaks.auto_tool.enchant_preference.none");

        private final String translationKey;

        AutoToolEnchantPref(String translationKey) {
            this.translationKey = translationKey;
        }

        @Override
        public Component displayName() {
            return Component.translatable(translationKey);
        }
    }

    public enum RemoteChunkLoadType implements Setting.OptionLabel {
        LOADED("option.world_tweaks.remote_plate.chunk_loading_type.loaded"),
        LAZY("option.world_tweaks.remote_plate.chunk_loading_type.lazy");

        private final String translationKey;

        RemoteChunkLoadType(String translationKey) {
            this.translationKey = translationKey;
        }

        @Override
        public Component displayName() {
            return Component.translatable(translationKey);
        }
    }

    public enum OptimizedHallsMode implements Setting.OptionLabel {
        ALWAYS("option.world_tweaks.optimized_halls.mode.always"),
        STAND_ON_CARPET("option.world_tweaks.optimized_halls.mode.stand_on_carpet");

        private final String translationKey;

        OptimizedHallsMode(String translationKey) {
            this.translationKey = translationKey;
        }

        @Override
        public Component displayName() {
            return Component.translatable(translationKey);
        }
    }

    public enum DurabilityTooltipStyle implements Setting.OptionLabel {
        NUMBER("option.world_tweaks.durability_tooltip.style.number"),
        PERCENTS("option.world_tweaks.durability_tooltip.style.percents"),
        BAR("option.world_tweaks.durability_tooltip.style.bar");

        private final String translationKey;

        DurabilityTooltipStyle(String translationKey) {
            this.translationKey = translationKey;
        }

        @Override
        public Component displayName() {
            return Component.translatable(translationKey);
        }
    }

    public enum HarvestRadius implements Setting.OptionLabel {
        RADIUS_1X1(1, "option.world_tweaks.auto_harvesting.radius.1x1"),
        RADIUS_3X3(3, "option.world_tweaks.auto_harvesting.radius.3x3"),
        RADIUS_5X5(5, "option.world_tweaks.auto_harvesting.radius.5x5"),
        RADIUS_7X7(7, "option.world_tweaks.auto_harvesting.radius.7x7"),
        RADIUS_9X9(9, "option.world_tweaks.auto_harvesting.radius.9x9");

        private final int size;
        private final String translationKey;

        HarvestRadius(int size, String translationKey) {
            this.size = size;
            this.translationKey = translationKey;
        }

        public int size() {
            return size;
        }

        @Override
        public Component displayName() {
            return Component.translatable(translationKey);
        }
    }

    public enum MaceEnchantmentPreference implements Setting.OptionLabel {
        AUTO("option.world_tweaks.mace_attack.enchant_preference.auto"),
        DENSITY("option.world_tweaks.mace_attack.enchant_preference.density"),
        BREACH("option.world_tweaks.mace_attack.enchant_preference.breach"),
        NONE("option.world_tweaks.mace_attack.enchant_preference.none");

        private final String translationKey;

        MaceEnchantmentPreference(String translationKey) {
            this.translationKey = translationKey;
        }

        @Override
        public Component displayName() {
            return Component.translatable(translationKey);
        }
    }

    public enum RestoreHeartsItem implements Setting.OptionLabel {
        ENCHANTED_GOLDEN_APPLE("option.world_tweaks.better_hardcore.restore_hearts_item.enchanted_golden_apple"),
        GOLDEN_APPLE("option.world_tweaks.better_hardcore.restore_hearts_item.golden_apple"),
        CUSTOM("option.world_tweaks.better_hardcore.restore_hearts_item.custom");

        private final String translationKey;

        RestoreHeartsItem(String translationKey) {
            this.translationKey = translationKey;
        }

        @Override
        public Component displayName() {
            return Component.translatable(translationKey);
        }
    }

    private static final Map<String, Tweak> TWEAKS = new LinkedHashMap<>();

    // --- 1. Utility ---
    public static Tweak MACE_ATTACK;
    public static Tweak ELYTRA_HOT_SWAP;
    public static Tweak CLUTCH_READY_SWAP;
    public static Tweak AUTO_TOOL;
    public static Tweak SAFETY_THRESHOLD;

    // --- 2. Visual ---
    public static Tweak DURABILITY_TOOLTIP;
    public static Tweak LONGER_CHAT_HISTORY;
    public static Tweak THIRD_PERSON_NAME_TAG;
    public static Tweak ALLOW_GUI_PORTAL;

    // --- 3. Survival ---
    public static Tweak AUTO_FISHING;
    public static Tweak INSTANT_BOAT_PICKUP;
    public static Tweak FAST_MINING;
    public static Tweak REMOTE_FISHING_ROD;
    public static Tweak REMOTE_TOTEM;
    public static Tweak CARRY_ON;
    public static Tweak NO_JUMP_DELAY;
    public static Tweak AUTO_HARVESTING;

    // --- 4. World Rules ---
    public static Tweak ANTI_TRAMPLED;
    public static Tweak FIREPROOF_ARMOR_STAND;
    public static Tweak NO_SLIME_CHUNK;
    public static Tweak NO_ANIMAL_TEMPT_DELAY;
    public static Tweak OPTIMIZED_HALLS;
    public static Tweak BETTER_BEACON;
    public static Tweak DEEPSLATE_TWEAKS;
    public static Tweak FLOWERS;
    public static Tweak RUSTING_COPPER;
    public static Tweak LARGER_ENDER_CHEST;
    public static Tweak BETTER_HARDCORE;

    private TweakRegistry() {}

    private static Tweak register(Tweak tweak) {
        TWEAKS.put(tweak.id(), tweak);
        return tweak;
    }

    private static Setting.BoolSetting boolSetting(String name, boolean defaultValue) {
        return new Setting.BoolSetting(name, defaultValue);
    }

    private static Setting.IntSetting intSetting(String name, int defaultValue, int min, int max, int step) {
        return new Setting.IntSetting(name, defaultValue, min, max, step);
    }

    private static Setting.DoubleSetting doubleSetting(String name, double defaultValue, double min, double max) {
        return new Setting.DoubleSetting(name, defaultValue, min, max, 0.5);
    }

    private static Setting.DoubleSetting doubleSetting(String name, double defaultValue, double min, double max, double step) {
        return new Setting.DoubleSetting(name, defaultValue, min, max, step);
    }

    private static <E extends Enum<E> & Setting.OptionLabel> Setting.EnumSetting<E> enumSetting(String name, E defaultValue) {
        return new Setting.EnumSetting<>(name, defaultValue);
    }

    public static void init() {
        if (!TWEAKS.isEmpty()) return;

        // --- 1. UTILITY ---
        MACE_ATTACK = register(new Tweak("mace_attack", Category.UTILITY, false));
        MACE_ATTACK.addSetting(doubleSetting("fall_distance", 1.5, 1.5, 30.0, 0.25));
        MACE_ATTACK.addSetting(boolSetting("swap_back", true));
        MACE_ATTACK.addSetting(boolSetting("sword", true));
        MACE_ATTACK.addSetting(boolSetting("axe", true));
        MACE_ATTACK.addSetting(enumSetting("enchant_preference", MaceEnchantmentPreference.AUTO));

        ELYTRA_HOT_SWAP = register(new Tweak("elytra_hot_swap", Category.UTILITY, false));
        ELYTRA_HOT_SWAP.addSetting(boolSetting("restore_on_land", true));

        CLUTCH_READY_SWAP = register(new Tweak("clutch_ready_swap", Category.UTILITY, false));
        CLUTCH_READY_SWAP.addSetting(boolSetting("silent_clutch", false));
        CLUTCH_READY_SWAP.addSetting(doubleSetting("min_fall_distance", 5.0, 5.0, 64.0));
        CLUTCH_READY_SWAP.addSetting(boolSetting("swap_back", true));
        CLUTCH_READY_SWAP.addSetting(boolSetting("auto_sneak", true));

        AUTO_TOOL = register(new Tweak("auto_tool", Category.UTILITY, false));
        AUTO_TOOL.addSetting(boolSetting("hotbar_only", false));
        AUTO_TOOL.addSetting(boolSetting("preserve_durability", true));
        AUTO_TOOL.addSetting(boolSetting("swap_back", true));
        AUTO_TOOL.addSetting(enumSetting("enchant_preference", AutoToolEnchantPref.AUTO));
        AUTO_TOOL.addSetting(boolSetting("must_sneaking", false));
        AUTO_TOOL.addSetting(boolSetting("durability_check", true));
        AUTO_TOOL.addSetting(doubleSetting("min_durability_percent", 2.5, 1.0, 50.0))
                .requires("Durability Check", true);

        SAFETY_THRESHOLD = register(new Tweak("safety_threshold", Category.UTILITY, false));
        SAFETY_THRESHOLD.addSetting(intSetting("threshold", 5, 1, 100, 1));
        SAFETY_THRESHOLD.addSetting(boolSetting("notify_sound", true));
        SAFETY_THRESHOLD.addSetting(boolSetting("notify_warning", true));

        // --- 2. VISUAL ---
        DURABILITY_TOOLTIP = register(new Tweak("durability_tooltip", Category.VISUAL, false));
        DURABILITY_TOOLTIP.addSetting(enumSetting("style", DurabilityTooltipStyle.NUMBER));
        DURABILITY_TOOLTIP.addSetting(boolSetting("damaged_compare", true))
                .requires("Style = Number", true);
        DURABILITY_TOOLTIP.addSetting(boolSetting("always_show", false));

        LONGER_CHAT_HISTORY = register(new Tweak("longer_chat_history", Category.VISUAL, false));
        LONGER_CHAT_HISTORY.addSetting(intSetting("maximum_length", 4096, 100, 16384, 64));
        LONGER_CHAT_HISTORY.addSetting(boolSetting("persistent_history", false));

        THIRD_PERSON_NAME_TAG = register(new Tweak("third_person_nametag", Category.VISUAL, false));

        ALLOW_GUI_PORTAL = register(new Tweak("allow_gui_portal", Category.VISUAL, false));

        // --- 3. BUILDING & SURVIVAL ---
        AUTO_FISHING = register(new Tweak("auto_fishing", Category.SURVIVAL, false));
        AUTO_FISHING.addSetting(intSetting("recast_delay", 1000, 0, 5000, 100));
        AUTO_FISHING.addSetting(boolSetting("open_water_detection", false));

        INSTANT_BOAT_PICKUP = register(new Tweak("instant_boat_pickup", Category.SURVIVAL, false));

        FAST_MINING = register(new Tweak("fast_mining", Category.SURVIVAL, false));
        FAST_MINING.addSetting(intSetting("global_mining_delay", 0, 0, 5, 1));
        FAST_MINING.addSetting(boolSetting("flight_mining_penalty", true));

        REMOTE_FISHING_ROD = register(new Tweak("remote_fishing_rod", Category.SURVIVAL, false));
        REMOTE_FISHING_ROD.addSetting(intSetting("chunk_loading_duration", 20, 20, 200, 1));
        REMOTE_FISHING_ROD.addSetting(enumSetting("chunk_loading_type", RemoteChunkLoadType.LOADED));
        REMOTE_FISHING_ROD.addSetting(intSetting("pulse_duration", 10, 1, 200, 1));

        REMOTE_TOTEM = register(new Tweak("remote_totem", Category.SURVIVAL, false));
        REMOTE_TOTEM.addSetting(intSetting("chunk_loading_duration", 20, 20, 200, 1));
        REMOTE_TOTEM.addSetting(enumSetting("chunk_loading_type", RemoteChunkLoadType.LOADED));
        REMOTE_TOTEM.addSetting(intSetting("pulse_duration", 10, 1, 200, 1));

        CARRY_ON = register(new Tweak("carry_on", Category.SURVIVAL, false));
        CARRY_ON.addSetting(boolSetting("villagers", true));
        CARRY_ON.addSetting(boolSetting("passive_mobs", false));
        CARRY_ON.addSetting(boolSetting("neutral_mobs", false));
        CARRY_ON.addSetting(boolSetting("hostile_mobs", false));

        NO_JUMP_DELAY = register(new Tweak("no_jump_delay", Category.SURVIVAL, false));

        AUTO_HARVESTING = register(new Tweak("auto_harvesting", Category.SURVIVAL, false));
        AUTO_HARVESTING.addSetting(enumSetting("radius", HarvestRadius.RADIUS_1X1));
        AUTO_HARVESTING.addSetting(boolSetting("same_crop_type", false));
        AUTO_HARVESTING.addSetting(boolSetting("fortune", true));
        AUTO_HARVESTING.addSetting(boolSetting("unbreaking", true));

        // --- 4. WORLD RULES ---
        ANTI_TRAMPLED = register(new Tweak("anti_trampled", Category.WORLD_RULES, false));
        FIREPROOF_ARMOR_STAND = register(new Tweak("fireproof_armor_stand", Category.WORLD_RULES, false));
        NO_SLIME_CHUNK = register(new Tweak("no_slime_chunk", Category.WORLD_RULES, false));
        NO_ANIMAL_TEMPT_DELAY = register(new Tweak("no_animal_tempt_delay", Category.WORLD_RULES, false));

        OPTIMIZED_HALLS = register(new Tweak("optimized_halls", Category.WORLD_RULES, false));
        OPTIMIZED_HALLS.addSetting(enumSetting("mode", OptimizedHallsMode.ALWAYS));
        OPTIMIZED_HALLS.addSetting(boolSetting("disable_pathfinding", true));
        OPTIMIZED_HALLS.addSetting(intSetting("villager_ticking", 5, 1, 40, 1));

        BETTER_BEACON = register(new Tweak("better_beacon", Category.WORLD_RULES, false));
        BETTER_BEACON.addSetting(intSetting("base_range", 20, 20, 256, 1));
        BETTER_BEACON.addSetting(intSetting("per_level_range", 10, 10, 256, 1));
        BETTER_BEACON.addSetting(boolSetting("height_expanded", false));

        DEEPSLATE_TWEAKS = register(new Tweak("deepslate_tweaks", Category.WORLD_RULES, false));
        DEEPSLATE_TWEAKS.addSetting(boolSetting("soft_deepslate", true));
        DEEPSLATE_TWEAKS.addSetting(boolSetting("soft_deepslate_variants", true));
        DEEPSLATE_TWEAKS.addSetting(boolSetting("soft_deepslate_ores", true));

        FLOWERS = register(new Tweak("flowers", Category.WORLD_RULES, false));
        FLOWERS.addSetting(intSetting("multiplier", 1, 1, 64, 1));

        RUSTING_COPPER = register(new Tweak("rusting_copper", Category.WORLD_RULES, false));
        RUSTING_COPPER.addSetting(boolSetting("durability", true));

        LARGER_ENDER_CHEST = register(new Tweak("larger_ender_chest", Category.WORLD_RULES, false));

        BETTER_HARDCORE = register(new Tweak("better_hardcore", Category.WORLD_RULES, false));
        BETTER_HARDCORE.addSetting(intSetting("max_hearts", 10, 10, 100, 1));
        BETTER_HARDCORE.addSetting(intSetting("min_hearts", 1, 0, 10, 1));
        BETTER_HARDCORE.addSetting(boolSetting("restore_hearts", true));
        BETTER_HARDCORE.addSetting(intSetting("restore_hearts_amount", 1, 1, 10, 1));
        BETTER_HARDCORE.addSetting(enumSetting("restore_hearts_item", RestoreHeartsItem.ENCHANTED_GOLDEN_APPLE));
        BETTER_HARDCORE.addSetting(intSetting("max_hearts_lose", 2, 1, 10, 1));
        BETTER_HARDCORE.addSetting(boolSetting("hardcore_mode_only", true));
    }

    public static Collection<Tweak> all() {
        return Collections.unmodifiableCollection(TWEAKS.values());
    }

    public static Tweak byId(String id) {
        return TWEAKS.get(id);
    }

    public static List<Tweak> byCategory(Category category) {
        return TWEAKS.values().stream()
                .filter(t -> t.category() == category)
                .toList();
    }
}
