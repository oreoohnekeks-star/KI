package de.mcki.data;

import java.util.*;

/** Ordnet Item-Namen (Spielsprache und Englisch) den IDs zu. Ohne Minecraft-Klassen. */
public final class Items {
    private final Map<String, String> byName = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();

    public void add(String id, String translated) {
        names.put(id, translated);
        byName.put(norm(translated), id);
        byName.putIfAbsent(norm(id.substring(id.indexOf(':') + 1)), id);
    }

    public String name(String id) {
        return names.getOrDefault(id, id);
    }

    static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ')
                .replaceAll("[^a-z0-9äöüß ]", " ").replaceAll(" +", " ").trim();
    }

    /** Exakter Name oder ID, sonst null. Einfache deutsche Mehrzahl wird mitgeprüft. */
    public String resolve(String text) {
        if (text.startsWith("minecraft:")) return names.containsKey(text) ? text : null;
        String n = norm(text);
        String hit = byName.get(n);
        for (String end : new String[]{"n", "en", "e", "s"}) {
            if (hit == null && n.endsWith(end) && n.length() > end.length() + 2) {
                hit = byName.get(n.substring(0, n.length() - end.length()));
            }
        }
        return hit;
    }

    /** Alle Items, die in einer Frage vorkommen (längster Name gewinnt). */
    public List<String> findIn(String question) {
        String[] words = norm(question).split(" ");
        List<String> found = new ArrayList<>();
        for (int i = 0; i < words.length; ) {
            int used = 1;
            for (int len = Math.min(5, words.length - i); len > 0; len--) {
                String id = resolve(String.join(" ", Arrays.copyOfRange(words, i, i + len)));
                if (id != null) {
                    if (!found.contains(id)) found.add(id);
                    used = len;
                    break;
                }
            }
            i += used;
        }
        return found;
    }

    public List<String> similar(String text) {
        String n = norm(text);
        return byName.entrySet().stream().filter(e -> !n.isEmpty() && e.getKey().contains(n))
                .map(Map.Entry::getValue).distinct().sorted().limit(12).toList();
    }
}
