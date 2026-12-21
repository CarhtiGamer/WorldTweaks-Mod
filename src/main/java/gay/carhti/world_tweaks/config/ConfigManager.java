package gay.carhti.world_tweaks.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("World_Tweaks");
    private static final Path CONFIG_FILE = CONFIG_DIR.resolve("tweaks.json");

    private ConfigManager() {}

    public static void load() {
        if (Files.exists(CONFIG_FILE)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_FILE, StandardCharsets.UTF_8)) {
                JsonElement parsed = JsonParser.parseReader(reader);
                if (parsed.isJsonObject()) {
                    JsonObject root = parsed.getAsJsonObject();
                    JsonObject tweaksObj = root.has("tweaks") && root.get("tweaks").isJsonObject()
                            ? root.getAsJsonObject("tweaks")
                            : root;
                    applyTweaksJson(tweaksObj);
                }
            } catch (IOException | JsonParseException e) {
                WorldTweaksCore.LOGGER.error("Failed to read {}", CONFIG_FILE, e);
            }
        } else {
            save();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_DIR);
            JsonObject root = new JsonObject();
            JsonObject tweaksObj = new JsonObject();
            for (Tweak tweak : TweakRegistry.all()) {
                tweaksObj.add(tweak.id(), serializeTweak(tweak));
            }
            root.add("tweaks", tweaksObj);
            writeJson(root);
        } catch (IOException e) {
            WorldTweaksCore.LOGGER.error("Failed to save World Tweaks configuration", e);
        }
    }

    private static void applyTweaksJson(JsonObject tweaksObj) {
        for (Tweak tweak : TweakRegistry.all()) {
            JsonElement tweakElem = tweaksObj.get(tweak.id());
            if (tweakElem != null && tweakElem.isJsonObject()) {
                deserializeTweak(tweak, tweakElem.getAsJsonObject());
            }
        }
    }

    private static JsonObject serializeTweak(Tweak tweak) {
        JsonObject obj = new JsonObject();
        obj.addProperty("enabled", tweak.isEnabled());
        if (!tweak.settings().isEmpty()) {
            JsonObject settingsObj = new JsonObject();
            for (Setting<?> setting : tweak.settings()) {
                settingsObj.add(setting.id(), setting.toJson());
            }
            obj.add("settings", settingsObj);
        }
        return obj;
    }

    private static void deserializeTweak(Tweak tweak, JsonObject obj) {
        if (obj.has("enabled") && obj.get("enabled").isJsonPrimitive()) {
            tweak.setEnabled(obj.get("enabled").getAsBoolean());
        }
        if (obj.has("settings") && obj.get("settings").isJsonObject()) {
            JsonObject settingsObj = obj.getAsJsonObject("settings");
            for (Setting<?> setting : tweak.settings()) {
                if (settingsObj.has(setting.id())) {
                    setting.fromJson(settingsObj.get(setting.id()));
                }
            }
        }
    }

    private static void writeJson(JsonObject root) throws IOException {
        try (Writer writer = Files.newBufferedWriter(ConfigManager.CONFIG_FILE, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        }
    }
}