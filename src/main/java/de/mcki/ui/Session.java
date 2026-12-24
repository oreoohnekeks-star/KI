package de.mcki.ui;

import com.mojang.blaze3d.platform.NativeImage;
import de.mcki.Config;
import de.mcki.McKiMod;
import de.mcki.ai.Assistant;
import de.mcki.ai.Output;
import de.mcki.ai.Wiki;
import de.mcki.data.GameData;
import de.mcki.data.GameData.Recipe;
import de.mcki.data.Items;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Chatverlauf und Daten; bleibt erhalten, wenn das Fenster geschlossen wird. */
final class Session {
    sealed interface Entry {}
    record Text(String text, boolean user) implements Entry {}
    record Title(String text) implements Entry {}
    record Card(Recipe recipe) implements Entry {}
    record Picture(Identifier texture, int width, int height) implements Entry {}

    static final List<Entry> LOG = new ArrayList<>();
    static final Config CONFIG = Config.load();
    static Items items;
    static boolean busy;
    private static Assistant assistant;
    private static int images;

    static void init() {
        if (assistant != null) return;
        try {
            Path root = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                    .findPath("data/minecraft").orElseThrow();
            GameData data = new GameData(root);
            if (data.recipeCount() == 0) throw new IllegalStateException("keine Rezepte gefunden");
            items = new Items();
            for (Item item : BuiltInRegistries.ITEM) {
                items.add(BuiltInRegistries.ITEM.getKey(item).toString(), new ItemStack(item).getHoverName().getString());
            }
            assistant = new Assistant(data, items);
            LOG.add(new Text("Hi! Frag mich alles zu Minecraft. " + data.recipeCount()
                    + " Rezepte sind direkt aus deinem Spiel geladen.", false));
            if (CONFIG.apiKey.isBlank()) {
                LOG.add(new Text("Modus: Spieldaten + Wiki. Für freie Fragen: /key DEIN-API-KEY", false));
            }
        } catch (Exception e) {
            McKiMod.LOG.error("Spieldaten nicht lesbar", e);
            LOG.add(new Text("Spieldaten konnten nicht geladen werden: " + e.getMessage(), false));
        }
    }

    static ItemStack stack(String id) {
        Identifier key = Identifier.tryParse(id);
        if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.getValue(key));
    }

    static void ask(String question) {
        question = question.trim();
        if (question.isEmpty() || busy) return;
        if (question.startsWith("/key")) {
            CONFIG.apiKey = question.substring(4).trim();
            CONFIG.save();
            LOG.add(new Text(CONFIG.apiKey.isEmpty() ? "API-Key entfernt." : "API-Key gespeichert. KI ist an.", false));
            return;
        }
        if (question.startsWith("/model ")) {
            CONFIG.model = question.substring(7).trim();
            CONFIG.save();
            LOG.add(new Text("Modell: " + CONFIG.model, false));
            return;
        }
        if (question.equals("/neu")) {
            LOG.clear();
            assistant = null;
            init();
            return;
        }
        LOG.add(new Text(question, true));
        if (assistant == null) return;
        busy = true;
        Minecraft mc = Minecraft.getInstance();
        String lang = mc.getLanguageManager().getSelected().startsWith("de") ? "de" : "en";
        String q = question;
        Assistant a = assistant;
        CompletableFuture.runAsync(() -> a.ask(q, CONFIG.apiKey, CONFIG.model, lang, new Output() {
            public void text(String text) {
                mc.execute(() -> LOG.add(new Text(text, false)));
            }

            public void recipes(String title, List<Recipe> list) {
                mc.execute(() -> {
                    LOG.add(new Title(title + (list.size() > 24 ? " (24 von " + list.size() + ")" : "")));
                    list.stream().limit(24).forEach(r -> LOG.add(new Card(r)));
                });
            }

            public void image(String url) {
                loadImage(mc, url);
            }
        })).whenComplete((v, error) -> mc.execute(() -> busy = false));
    }

    /** Läuft im Hintergrund; wandelt jedes Bildformat in PNG um. */
    private static void loadImage(Minecraft mc, String url) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Wiki.download(url)));
            if (img == null) return;
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(img, "png", png);
            NativeImage nativeImage = NativeImage.read(png.toByteArray());
            mc.execute(() -> {
                Identifier id = Identifier.fromNamespaceAndPath("mcki", "wiki/" + images++);
                mc.getTextureManager().register(id, new DynamicTexture(() -> "mcki wiki", nativeImage));
                LOG.add(new Picture(id, nativeImage.getWidth(), nativeImage.getHeight()));
            });
        } catch (Exception e) {
            McKiMod.LOG.warn("Bild nicht geladen: {}", url, e);
        }
    }
}
