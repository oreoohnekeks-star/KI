package de.mcki.ai;

import de.mcki.data.GameData.Recipe;
import java.util.List;

/** Was der Assistent in den Chat legen kann. */
public interface Output {
    void text(String text);
    void recipes(String title, List<Recipe> recipes);
    void image(String url);
}
