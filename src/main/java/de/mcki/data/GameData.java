package de.mcki.data;

import com.google.gson.*;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Liest Rezepte, Tags und Beutetabellen direkt aus den Vanilla-Spieldaten. Ohne Minecraft-Klassen. */
public final class GameData {
    /** slots: jeder Platz enthält alle erlaubten Items (leer = freier Platz). shaped: 3x3-Raster. */
    public record Recipe(String id, String type, boolean shaped, List<List<String>> slots, String result, int count) {
        public boolean uses(String item) {
            return slots.stream().anyMatch(s -> s.contains(item));
        }
    }

    private final List<Recipe> recipes = new ArrayList<>();
    private final Map<String, List<String>> tags = new HashMap<>();
    private final Map<String, Set<String>> sources = new HashMap<>();

    /** root = Ordner "data/minecraft" */
    public GameData(Path root) throws IOException {
        Map<String, JsonObject> rawTags = readAll(root.resolve("tags/item"));
        for (String name : rawTags.keySet()) resolveTag(name, rawTags, new HashSet<>());
        readAll(root.resolve("recipe")).forEach(this::addRecipe);
        readAll(root.resolve("loot_table")).forEach((name, json) -> collectDrops(json, name));
    }

    private static Map<String, JsonObject> readAll(Path dir) throws IOException {
        Map<String, JsonObject> out = new TreeMap<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json"))::iterator) {
                String name = dir.relativize(file).toString().replace('\\', '/');
                try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    out.put(name.substring(0, name.length() - 5), JsonParser.parseReader(r).getAsJsonObject());
                }
            }
        }
        return out;
    }

    private static String full(String id) {
        return id.contains(":") ? id : "minecraft:" + id;
    }

    private List<String> resolveTag(String name, Map<String, JsonObject> raw, Set<String> seen) {
        List<String> done = tags.get(name);
        if (done != null) return done;
        JsonObject json = raw.get(name);
        if (json == null || !seen.add(name)) return List.of();
        LinkedHashSet<String> items = new LinkedHashSet<>();
        for (JsonElement e : json.getAsJsonArray("values")) {
            String value = e.isJsonObject() ? e.getAsJsonObject().get("id").getAsString() : e.getAsString();
            if (value.startsWith("#")) items.addAll(resolveTag(full(value.substring(1)).substring(10), raw, seen));
            else items.add(full(value));
        }
        List<String> result = List.copyOf(items);
        tags.put(name, result);
        return result;
    }

    private List<String> ingredient(JsonElement e) {
        if (e == null || e.isJsonNull()) return List.of();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(x -> out.addAll(ingredient(x)));
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("item")) out.add(full(o.get("item").getAsString()));
            if (o.has("tag")) out.addAll(tags.getOrDefault(full(o.get("tag").getAsString()).substring(10), List.of()));
        } else {
            String s = e.getAsString();
            if (s.startsWith("#")) out.addAll(tags.getOrDefault(full(s.substring(1)).substring(10), List.of()));
            else out.add(full(s));
        }
        return List.copyOf(out);
    }

    private void addRecipe(String name, JsonObject json) {
        String type = json.get("type").getAsString().replace("minecraft:", "");
        JsonElement result = json.get("result");
        if (result == null) return; // Spezialrezepte (z. B. Feuerwerk) stehen nicht in den Daten
        String item;
        int count = 1;
        if (result.isJsonObject()) {
            JsonObject r = result.getAsJsonObject();
            if (!r.has("id")) return;
            item = full(r.get("id").getAsString());
            if (r.has("count")) count = r.get("count").getAsInt();
        } else {
            item = full(result.getAsString());
        }

        List<List<String>> slots = new ArrayList<>();
        boolean shaped = type.equals("crafting_shaped");
        if (shaped) {
            JsonArray pattern = json.getAsJsonArray("pattern");
            JsonObject key = json.getAsJsonObject("key");
            for (int y = 0; y < 3; y++) {
                String row = y < pattern.size() ? pattern.get(y).getAsString() : "";
                for (int x = 0; x < 3; x++) {
                    char c = x < row.length() ? row.charAt(x) : ' ';
                    slots.add(c == ' ' ? List.of() : ingredient(key.get(String.valueOf(c))));
                }
            }
        } else if (json.has("ingredients")) {
            json.getAsJsonArray("ingredients").forEach(e -> slots.add(ingredient(e)));
        } else {
            for (String field : new String[]{"ingredient", "input", "material", "template", "base", "addition"}) {
                if (json.has(field)) slots.add(ingredient(json.get(field)));
            }
        }
        recipes.add(new Recipe(name, type, shaped, slots, item, count));
    }

    private void collectDrops(JsonElement e, String table) {
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(x -> collectDrops(x, table));
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("type") && o.has("name") && o.get("type").getAsString().endsWith("item")) {
                sources.computeIfAbsent(full(o.get("name").getAsString()), k -> new TreeSet<>()).add(table);
            }
            o.entrySet().forEach(x -> collectDrops(x.getValue(), table));
        }
    }

    public List<Recipe> recipesFor(String item) {
        return recipes.stream().filter(r -> r.result().equals(item)).toList();
    }

    public List<Recipe> usesOf(String item) {
        return recipes.stream().filter(r -> r.uses(item)).toList();
    }

    /** Rezepte, in denen alle genannten Zutaten gemeinsam vorkommen. */
    public List<Recipe> combine(List<String> items) {
        return recipes.stream().filter(r -> items.stream().allMatch(r::uses)).toList();
    }

    /** Beutetabellen wie "blocks/diamond_ore", "entities/blaze", "chests/end_city_treasure". */
    public List<String> sourcesOf(String item) {
        return List.copyOf(sources.getOrDefault(item, Set.of()));
    }

    public int recipeCount() {
        return recipes.size();
    }
}
