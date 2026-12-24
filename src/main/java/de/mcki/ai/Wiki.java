package de.mcki.ai;

import com.google.gson.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;

/** Live-Zugriff auf das Minecraft Wiki über die MediaWiki-API. */
public final class Wiki {
    public record Page(String title, String text, String imageUrl, String url) {}

    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final String AGENT = "MinecraftKI-Mod/1.0";

    public static String base(String lang) {
        return lang.equals("de") ? "https://de.minecraft.wiki" : "https://minecraft.wiki";
    }

    private static <T> T get(String url, HttpResponse.BodyHandler<T> handler) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", AGENT)
                .timeout(Duration.ofSeconds(20)).build();
        HttpResponse<T> res = HTTP.send(req, handler);
        if (res.statusCode() != 200) throw new RuntimeException("Wiki antwortet mit Status " + res.statusCode());
        return res.body();
    }

    private static JsonObject api(String lang, String query) throws Exception {
        return JsonParser.parseString(get(base(lang) + "/api.php?format=json&formatversion=2&" + query,
                HttpResponse.BodyHandlers.ofString())).getAsJsonObject();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public static List<String> search(String lang, String query) throws Exception {
        JsonObject o = api(lang, "action=query&list=search&srlimit=6&srsearch=" + enc(query));
        List<String> out = new ArrayList<>();
        o.getAsJsonObject("query").getAsJsonArray("search")
                .forEach(e -> out.add(e.getAsJsonObject().get("title").getAsString()));
        return out;
    }

    public static Page read(String lang, String title) throws Exception {
        JsonObject o = api(lang, "action=parse&prop=text&redirects=1&page=" + enc(title));
        if (!o.has("parse")) throw new RuntimeException("Seite nicht gefunden: " + title);
        JsonObject parse = o.getAsJsonObject("parse");
        String html = parse.get("text").getAsString();
        String real = parse.get("title").getAsString();
        return new Page(real, toText(html), image(lang, html),
                base(lang) + "/w/" + enc(real.replace(' ', '_')));
    }

    static String toText(String html) {
        return html.replaceAll("(?s)<(script|style)[^>]*>.*?</\\1>", "")
                .replaceAll("(?s)<!--.*?-->", "")
                .replaceAll("</(p|li|h[1-6]|tr|div)>", "\n")
                .replaceAll("</t[dh]>", " | ")
                .replaceAll("<[^>]+>", "")
                .replace("&nbsp;", " ").replace("&#160;", " ").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
                .replaceAll("[ \\t]+", " ").replaceAll("\\s*\\n\\s*", "\n").trim();
    }

    private static final Pattern IMG = Pattern.compile("<img [^>]*>");

    private static String attr(String tag, String name) {
        Matcher m = Pattern.compile(" " + name + "=\"([^\"]*)\"").matcher(tag);
        return m.find() ? m.group(1) : null;
    }

    /** Erstes größeres Bild der Seite (keine kleinen Symbole). */
    static String image(String lang, String html) {
        Matcher m = IMG.matcher(html);
        while (m.find()) {
            String src = attr(m.group(), "src");
            String width = attr(m.group(), "width");
            if (src != null && width != null && width.matches("\\d+") && Integer.parseInt(width) >= 100) {
                return src.startsWith("http") ? src : base(lang) + src.replace("&amp;", "&");
            }
        }
        return null;
    }

    public static byte[] download(String url) throws Exception {
        return get(url, HttpResponse.BodyHandlers.ofByteArray());
    }

    /** Einleitung für die Anzeige ohne KI: die ersten längeren Absätze. */
    public static String summary(String text) {
        StringBuilder sb = new StringBuilder();
        for (String line : text.split("\n")) {
            if (line.length() < 60 || line.contains("|")) continue;
            sb.append(line).append('\n');
            if (sb.length() > 600) break;
        }
        return sb.toString().trim();
    }
}
