# Minecraft-KI (Fabric 1.21.11)

Taste **K** öffnet den Assistenten (änderbar unter Optionen > Steuerung).

## Bauen
Die Mod wurde noch NICHT kompiliert oder im Spiel getestet.

**Am PC:** JDK 21 installieren (adoptium.net), ZIP entpacken, im Ordner ein Terminal öffnen:
- Windows: `.\gradlew build`
- Mac/Linux: `sh gradlew build`

Die fertige Datei ist `build/libs/minecraft-ki-1.0.0.jar` (nicht die mit `-sources`).

**Über GitHub (ohne Installation):** Inhalt des Ordners in ein neues Repository laden
(inklusive `.github`), Tab "Actions", den Lauf öffnen, unter "Artifacts" die JAR laden.

## Installieren
Fabric Loader für 1.21.11 installieren, dann diese JAR und die Fabric API in den Ordner `mods` legen.

## Benutzen
- "Rezept Amboss", "Wofür verwende ich Kupferbarren", "Stock und Kohle", "Wie bekomme ich Lohenrute"
- Klick auf ein Item in einem Rezept zeigt dessen Rezept
- `/key sk-ant-...` schaltet die KI ein, `/key` schaltet sie aus
- `/model claude-haiku-5-5` wechselt auf das günstigere Modell
- `/neu` startet den Chat neu

## Woher die Antworten kommen
- Rezepte und Drops: aus den Spieldaten von 1.21.11 (Vanilla, ohne Datapacks/Mods)
- Alles andere: minecraft.wiki (braucht Internet)
- Mit API-Key: Claude formuliert die Antwort und soll nur diese Quellen nutzen. Fehler sind trotzdem möglich.
- Ohne Key versteht die Mod nur einfache Fragen.
- Nicht enthalten: Spezialrezepte (z. B. Feuerwerk) und Dorfbewohner-Handel in den Spieldaten; dafür das Wiki.

Der API-Key kostet Geld (console.anthropic.com, getrennt vom claude.ai-Konto). Er liegt unverschlüsselt in
`config/minecraft-ki.json`. Nicht weitergeben.
Auf Servern vorher die Regeln prüfen.
