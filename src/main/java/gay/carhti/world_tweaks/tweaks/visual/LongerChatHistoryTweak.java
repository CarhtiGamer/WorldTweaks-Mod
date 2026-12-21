package gay.carhti.world_tweaks.tweaks.visual;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Extends chat history to a configurable length and optionally persists it to disk. */
public final class LongerChatHistoryTweak {
    private static final Path HISTORY_FILE = FabricLoader.getInstance().getGameDir().resolve("chat_history.txt");
    private static final Deque<String> PERSISTED_LINES = new ArrayDeque<>();

    private static boolean loadedFromDisk = false;
    private static boolean restoringIntoChat = false;
    private static boolean dirty = false;

    private LongerChatHistoryTweak() {}

    public static int getMaxChatLines(int defaultMax) {
        Tweak tweak = TweakRegistry.LONGER_CHAT_HISTORY;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return defaultMax;
        }
        return tweak.getInt("maximum_length", 4096);
    }

    public static boolean isPersistentHistoryEnabled() {
        Tweak tweak = TweakRegistry.LONGER_CHAT_HISTORY;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null && tweak.isEnabled() && tweak.getBool("persistent_history", false);
    }

    /**
     * Loads chat_history.txt into the ChatComponent once when the client is ready.
     */
    public static void ensureHistoryLoaded(Minecraft client) {
        if (loadedFromDisk || client == null) {
            return;
        }
        if (!isPersistentHistoryEnabled()) {
            return;
        }

        loadedFromDisk = true;
        if (!Files.exists(HISTORY_FILE)) {
            return;
        }

        try {
            List<String> lines = Files.readAllLines(HISTORY_FILE, StandardCharsets.UTF_8);
            int limit = getMaxChatLines(4096);
            int start = Math.max(0, lines.size() - limit);

            ChatComponent chat = client.gui.hud.getChat();
            restoringIntoChat = true;
            try {
                for (int i = start; i < lines.size(); i++) {
                    String decoded = unescapeLine(lines.get(i));
                    PERSISTED_LINES.addLast(decoded);
                    chat.addClientSystemMessage(Component.literal(decoded));
                }
            } finally {
                restoringIntoChat = false;
            }
        } catch (IOException e) {
            WorldTweaksCore.LOGGER.warn("Failed to read chat_history.txt", e);
        }
    }

    /**
     * Records an incoming chat message for persistence in chat_history.txt.
     */
    public static void onMessageAdded(GuiMessage message) {
        if (restoringIntoChat || message == null || !isPersistentHistoryEnabled()) {
            return;
        }
        String text = message.content().getString();
        PERSISTED_LINES.addLast(text);

        int limit = getMaxChatLines(4096);
        while (PERSISTED_LINES.size() > limit) {
            PERSISTED_LINES.removeFirst();
        }
        dirty = true;
    }

    /**
     * Flushes chat_history.txt to disk when leaving a world or shutting down the client.
     */
    public static void saveToDisk() {
        if (!dirty || !isPersistentHistoryEnabled()) {
            return;
        }
        dirty = false;

        int limit = getMaxChatLines(4096);
        while (PERSISTED_LINES.size() > limit) {
            PERSISTED_LINES.removeFirst();
        }

        List<String> encoded = new ArrayList<>(PERSISTED_LINES.size());
        for (String line : PERSISTED_LINES) {
            encoded.add(escapeLine(line));
        }

        try {
            Files.write(HISTORY_FILE, encoded, StandardCharsets.UTF_8);
        } catch (IOException e) {
            WorldTweaksCore.LOGGER.warn("Failed to write chat_history.txt", e);
        }
    }

    private static String escapeLine(String line) {
        return line.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n");
    }

    private static String unescapeLine(String line) {
        StringBuilder out = new StringBuilder(line.length());
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                char next = line.charAt(++i);
                if (next == 'n') {
                    out.append('\n');
                } else {
                    out.append(next);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}