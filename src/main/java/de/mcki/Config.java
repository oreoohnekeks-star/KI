package de.mcki;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    public String apiKey = "";
    public String model = "claude-sonnet-5-6";

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("minecraft-ki.json");
    }

    public static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(file()), Config.class);
            if (c != null) return c;
        } catch (IOException | RuntimeException ignored) {
            // noch keine Datei: Standardwerte
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(file(), new Gson().toJson(this));
        } catch (IOException e) {
            McKiMod.LOG.warn("Konfiguration nicht gespeichert", e);
        }
    }
}
