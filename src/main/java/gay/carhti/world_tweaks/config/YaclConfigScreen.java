package gay.carhti.world_tweaks.config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.LabelOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.DoubleSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import gay.carhti.world_tweaks.utils.Category;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.List;
import java.util.Locale;

public final class YaclConfigScreen {

    private YaclConfigScreen() {}

    public static Screen create(Screen parent) {
        return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("tweak.world_tweaks.config.title"))
                .save(ConfigManager::save)
                .categories(createCategories())
                .build()
                .generateScreen(parent);
    }

    private static List<ConfigCategory> createCategories() {
        // Create categories in order: Utilities, Survival, Visuality, World Rules
        var categories = new java.util.ArrayList<ConfigCategory>();
        
        // Utilities
        var cat = createCategory(Category.UTILITY);
        if (cat != null) categories.add(cat);
        // Survival
        cat = createCategory(Category.SURVIVAL);
        if (cat != null) categories.add(cat);
        // Visuality
        cat = createCategory(Category.VISUAL);
        if (cat != null) categories.add(cat);
        // World Rules
        cat = createCategory(Category.WORLD_RULES);
        if (cat != null) categories.add(cat);
        
        return categories;
    }

    private static ConfigCategory createCategory(Category category) {
        var tweaks = TweakRegistry.byCategory(category);
        if (tweaks.isEmpty()) {
            return null;
        }
        
        return ConfigCategory.createBuilder()
                .name(category.displayComponent())
                .tooltip(Component.translatable("category.world_tweaks." + category.name().toLowerCase() + ".tooltip"))
                .groups(tweaks.stream()
                        .map(YaclConfigScreen::createTweakGroup)
                        .toList())
                .build();
    }

    private static OptionGroup createTweakGroup(Tweak tweak) {
        OptionGroup.Builder groupBuilder = OptionGroup.createBuilder()
                .name(tweak.displayName())
                .collapsed(false);

        groupBuilder.option(LabelOption.create(tweak.displayDescription()));

        groupBuilder.option(createTweakToggleOption(tweak));

        for (Setting<?> setting : tweak.settings()) {
            Option<?> option = createSettingOption(setting);
            if (option != null) {
                groupBuilder.option(option);
            }
        }

        return groupBuilder.build();
    }

    private static Option<Boolean> createTweakToggleOption(Tweak tweak) {
        return Option.<Boolean>createBuilder()
                .name(Component.translatable("tweak.world_tweaks.toggle", tweak.displayName()))
                .description(OptionDescription.of(Component.translatable("tweak.world_tweaks.toggle.description")))
                .binding(tweak.defaultEnabled(), tweak::isEnabled, tweak::setEnabled)
                .controller(TickBoxControllerBuilder::create)
                .build();
    }

    private static Option<?> createSettingOption(Setting<?> setting) {
        return switch (setting) {
            case Setting.BoolSetting b -> createBoolOption(b);
            case Setting.IntSetting i -> createIntOption(i);
            case Setting.DoubleSetting d -> createDoubleOption(d);
            case Setting.EnumSetting<?> e -> createEnumOption(e);
        };
    }

    private static Option<Boolean> createBoolOption(Setting.BoolSetting setting) {
        return Option.<Boolean>createBuilder()
                .name(setting.displayName())
                .description(OptionDescription.of(buildDescription(setting)))
                .binding(setting.defaultValue(), setting::get, setting::set)
                .controller(TickBoxControllerBuilder::create)
                .available(true)
                .build();
    }

    private static Option<Integer> createIntOption(Setting.IntSetting setting) {
        return Option.<Integer>createBuilder()
                .name(setting.displayName())
                .description(OptionDescription.of(buildDescription(setting)))
                .binding(setting.defaultValue(), setting::get, setting::set)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(setting.min(), setting.max())
                        .step(setting.step())
                        .formatValue(val -> Component.literal(String.valueOf(val))))
                .available(true)
                .build();
    }

    private static Option<Double> createDoubleOption(Setting.DoubleSetting setting) {
        return Option.<Double>createBuilder()
                .name(setting.displayName())
                .description(OptionDescription.of(buildDescription(setting)))
                .binding(setting.defaultValue(), setting::get, setting::set)
                .controller(opt -> DoubleSliderControllerBuilder.create(opt)
                        .range(setting.min(), setting.max())
                        .step(setting.step())
                        .formatValue(val -> Component.literal(String.format(Locale.ROOT, "%.2f", val))))
                .available(true)
                .build();
    }

    private static <E extends Enum<E>> Option<E> createEnumOption(Setting.EnumSetting<E> setting) {
        return Option.<E>createBuilder()
                .name(setting.displayName())
                .description(OptionDescription.of(buildDescription(setting)))
                .binding(setting.defaultValue(), setting::get, setting::set)
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(setting.enumClass())
                        .formatValue(val -> {
                            Component display = setting.optionDisplayName(val);
                            return display == null ? Component.literal(val.name()) : display;
                        }))
                .available(true)
                .build();
    }



    /**
     * Builds the option description, appending "Required Options" section if the setting has dependencies.
     */
    private static Component buildDescription(Setting<?> setting) {
        Component base = setting.displayDescription();
        if (setting.requirements().isEmpty()) {
            return base;
        }

        var builder = Component.literal("").append(base);
        builder.append(Component.literal("\n\n"));
        builder.append(Component.literal("Required Options:").withStyle(Style.EMPTY.withBold(true)));

        for (Setting.Requirement req : setting.requirements()) {
            Component stateLabel = req.requireOn()
                    ? Component.literal("[ON]").withStyle(Style.EMPTY.withBold(true).withColor(TextColor.GREEN))
                    : Component.literal("[OFF]").withStyle(Style.EMPTY.withBold(true).withColor(TextColor.RED));
            
            builder.append(Component.literal("\n- " + req.optionName() + " ")).append(stateLabel);
        }

        return builder;
    }

    }
