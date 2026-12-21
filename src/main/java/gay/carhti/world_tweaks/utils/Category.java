package gay.carhti.world_tweaks.utils;

import net.minecraft.network.chat.Component;

public enum Category {
    UTILITY("category.world_tweaks.utility"),
    SURVIVAL("category.world_tweaks.survival"),
    VISUAL("category.world_tweaks.visual"),
    WORLD_RULES("category.world_tweaks.world_rules");

    private final String translationKey;

    Category(String translationKey) {
        this.translationKey = translationKey;
    }

    public Component displayComponent() {
        return Component.translatable(translationKey);
    }
}
