package gay.carhti.world_tweaks.tweaks.visual;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import gay.carhti.world_tweaks.utils.TweakRegistry.DurabilityTooltipStyle;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Adds a custom durability line (number, percentage, or bar) to item tooltips. */
public final class DurabilityTooltipTweak {
    private static final String DURABILITY_LABEL_KEY = "tooltip.world_tweaks.durability.label";
    private static final int BAR_SEGMENTS = 10;

    private static final Style LABEL_STYLE = Style.EMPTY.withColor(0xAAAAAA);
    private static final Style SUFFIX_STYLE = Style.EMPTY.withColor(0x888888);
    private static final Style EMPTY_BAR_STYLE = Style.EMPTY.withColor(0x555555);

    private static final int COLOR_FULL = 0x55FF55;
    private static final int COLOR_MEDIUM = 0xFFFF55;
    private static final int COLOR_LOW = 0xFFAA00;
    private static final int COLOR_CRITICAL = 0xFF5555;

    private DurabilityTooltipTweak() {}

    public static void onItemTooltip(ItemStack stack, Item.TooltipContext tooltipContext,
                                     TooltipFlag tooltipFlag, List<Component> lines) {
        Tweak tweak = TweakRegistry.DURABILITY_TOOLTIP;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return;
        }

        if (stack == null || stack.isEmpty() || !stack.isDamageableItem() || stack.has(DataComponents.UNBREAKABLE)) {
            return;
        }

        int maxDurability = stack.getMaxDamage();
        if (maxDurability <= 0) {
            return;
        }

        boolean alwaysShow = tweak.getBool("always_show", false);
        if (!alwaysShow && !stack.isDamaged()) {
            return;
        }

        int remaining = Math.max(0, maxDurability - stack.getDamageValue());
        double ratio = Math.clamp((double) remaining / (double) maxDurability, 0.0, 1.0);

        DurabilityTooltipStyle style = tweak.getEnum("style", DurabilityTooltipStyle.NUMBER);
        boolean damagedCompare = tweak.getBool("damaged_compare", true);

        Component formattedLine = buildTooltipLine(style, damagedCompare, remaining, maxDurability, ratio);

        // Replace vanilla F3+H line or an existing World Tweaks durability line in-place
        int replaceIndex = -1;
        for (int i = lines.size() - 1; i >= 0; i--) {
            if (lines.get(i).getContents() instanceof TranslatableContents tc
                    && ("item.durability".equals(tc.getKey()) || DURABILITY_LABEL_KEY.equals(tc.getKey()))) {
                if (replaceIndex == -1) {
                    replaceIndex = i;
                } else {
                    lines.remove(i);
                    replaceIndex--;
                }
            }
        }

        if (replaceIndex != -1) {
            lines.set(replaceIndex, formattedLine);
        } else {
            lines.add(formattedLine);
        }
    }

    private static Component buildTooltipLine(DurabilityTooltipStyle style, boolean damagedCompare,
                                              int remaining, int maxDurability, double ratio) {
        MutableComponent line = Component.translatable(DURABILITY_LABEL_KEY)
                .withStyle(LABEL_STYLE);

        Style valueStyle = Style.EMPTY.withColor(colorForRatio(ratio));

        switch (style) {
            case NUMBER -> {
                line.append(Component.literal(String.valueOf(remaining)).withStyle(valueStyle));
                if (damagedCompare) {
                    line.append(Component.literal(" / " + maxDurability).withStyle(SUFFIX_STYLE));
                }
            }
            case PERCENTS -> {
                int percent = (int) Math.round(ratio * 100.0);
                if (remaining > 0 && percent == 0) {
                    percent = 1;
                }
                line.append(Component.literal(percent + "%").withStyle(valueStyle));
            }
            case BAR -> {
                int filled = (int) Math.round(ratio * BAR_SEGMENTS);
                if (remaining > 0 && filled == 0) {
                    filled = 1;
                }
                filled = Math.clamp(filled, 0, BAR_SEGMENTS);
                int empty = BAR_SEGMENTS - filled;

                line.append(Component.literal("[").withStyle(SUFFIX_STYLE));
                if (filled > 0) {
                    line.append(Component.literal("█".repeat(filled)).withStyle(valueStyle));
                }
                if (empty > 0) {
                    line.append(Component.literal("░".repeat(empty)).withStyle(EMPTY_BAR_STYLE));
                }
                line.append(Component.literal("]").withStyle(SUFFIX_STYLE));
            }
        }

        return line;
    }

    private static int colorForRatio(double ratio) {
        if (ratio <= 0.0) {
            return COLOR_CRITICAL;
        }
        if (ratio >= 1.0) {
            return COLOR_FULL;
        }
        if (ratio < 0.25) {
            return lerpRgb(COLOR_CRITICAL, COLOR_LOW, ratio / 0.25);
        }
        if (ratio < 0.55) {
            return lerpRgb(COLOR_LOW, COLOR_MEDIUM, (ratio - 0.25) / 0.30);
        }
        return lerpRgb(COLOR_MEDIUM, COLOR_FULL, (ratio - 0.55) / 0.45);
    }

    private static int lerpRgb(int from, int to, double t) {
        int r1 = (from >> 16) & 0xFF;
        int g1 = (from >> 8) & 0xFF;
        int b1 = from & 0xFF;

        int r2 = (to >> 16) & 0xFF;
        int g2 = (to >> 8) & 0xFF;
        int b2 = to & 0xFF;

        int r = (int) Math.round(r1 + (r2 - r1) * t);
        int g = (int) Math.round(g1 + (g2 - g1) * t);
        int b = (int) Math.round(b1 + (b2 - b1) * t);

        return (r << 16) | (g << 8) | b;
    }
}