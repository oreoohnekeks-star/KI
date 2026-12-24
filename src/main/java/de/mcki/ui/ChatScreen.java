package de.mcki.ui;

import de.mcki.data.GameData.Recipe;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public final class ChatScreen extends Screen {
    private static final int BG = 0xF2101418, HEADER = 0xFF17301F, ACCENT = 0xFF4ADE80,
            BOT = 0xFF1D252D, USER = 0xFF1F5C3A, SLOT = 0xFF2C3742, TEXT = 0xFFE8EDF2, DIM = 0xFF8D9AA8;

    private EditBox input;
    private int left, top, w, h;
    private double scroll; // Abstand vom unteren Ende
    private int contentHeight, lastSize;
    private String hovered, clickable;

    public ChatScreen() {
        super(Component.literal("Minecraft-KI"));
    }

    @Override
    protected void init() {
        Session.init();
        w = Math.min(width - 20, 380);
        h = height - 20;
        left = (width - w) / 2;
        top = 10;
        String old = input == null ? "" : input.getValue();
        input = new EditBox(font, left + 14, top + h - 19, w - 54, 12, Component.literal("Frage"));
        input.setMaxLength(300);
        input.setBordered(false);
        input.setHint(Component.literal("Frag mich etwas ... z. B. Rezept Amboss"));
        input.setValue(old);
        addRenderableWidget(input);
        setInitialFocus(input);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void round(GuiGraphics g, int x, int y, int width, int height, int color) {
        g.fill(x + 2, y, x + width - 2, y + height, color);
        g.fill(x, y + 2, x + 2, y + height - 2, color);
        g.fill(x + width - 2, y + 2, x + width, y + height - 2, color);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        round(g, left, top, w, h, BG);
        g.fill(left, top + 24, left + w, top + 25, ACCENT);
        round(g, left, top, w, 24, HEADER);
        g.renderItem(Session.stack("minecraft:knowledge_book"), left + 6, top + 4);
        g.drawString(font, "Minecraft-KI", left + 27, top + 8, TEXT, true);
        String mode = Session.CONFIG.apiKey.isBlank() ? "Daten + Wiki" : "KI aktiv";
        g.drawString(font, mode, left + w - 8 - font.width(mode), top + 8, ACCENT, false);

        round(g, left + 6, top + h - 25, w - 12, 20, SLOT);
        g.drawString(font, "➤", left + w - 24, top + h - 19, ACCENT, false);

        if (Session.LOG.size() != lastSize) {
            lastSize = Session.LOG.size();
            scroll = 0;
        }
        int viewTop = top + 29, viewBottom = top + h - 30;
        hovered = null;
        g.enableScissor(left, viewTop, left + w, viewBottom);
        int start = viewTop - (int) Math.max(0, contentHeight - (viewBottom - viewTop) - scroll);
        int y = start;
        boolean mouseIn = mouseY >= viewTop && mouseY < viewBottom;
        for (Session.Entry e : Session.LOG) {
            y += draw(g, e, y, mouseIn ? mouseX : -1, mouseY) + 5;
        }
        if (Session.busy) {
            String dots = ".".repeat((int) (System.currentTimeMillis() / 350 % 3) + 1);
            g.drawString(font, "Suche" + dots, left + 12, y + 2, DIM, false);
            y += 14;
        }
        contentHeight = y - start;
        g.disableScissor();

        super.render(g, mouseX, mouseY, delta);
        clickable = hovered;
        if (hovered != null) g.setTooltipForNextFrame(font, Session.stack(hovered), mouseX, mouseY);
    }

    private int draw(GuiGraphics g, Session.Entry entry, int y, int mx, int my) {
        if (entry instanceof Session.Text t) {
            List<FormattedCharSequence> lines = font.split(Component.literal(t.text()), w - 60);
            int bw = lines.stream().mapToInt(font::width).max().orElse(0) + 14;
            int bh = lines.size() * 10 + 9;
            int x = t.user() ? left + w - 8 - bw : left + 8;
            round(g, x, y, bw, bh, t.user() ? USER : BOT);
            for (int i = 0; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), x + 7, y + 5 + i * 10, TEXT, false);
            }
            return bh;
        }
        if (entry instanceof Session.Title t) {
            List<FormattedCharSequence> lines = font.split(Component.literal(t.text()), w - 20);
            for (int i = 0; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), left + 10, y + 2 + i * 10, ACCENT, false);
            }
            return lines.size() * 10 + 2;
        }
        if (entry instanceof Session.Picture p) {
            float scale = Math.min(1f, Math.min((w - 40f) / p.width(), 110f / p.height()));
            int pw = Math.max(1, (int) (p.width() * scale)), ph = Math.max(1, (int) (p.height() * scale));
            round(g, left + 8, y, pw + 10, ph + 10, BOT);
            // Ganze Textur auf pw x ph skaliert
            g.blit(RenderPipelines.GUI_TEXTURED, p.texture(), left + 13, y + 5, 0, 0, pw, ph, pw, ph);
            return ph + 10;
        }
        return card(g, ((Session.Card) entry).recipe(), y, mx, my);
    }

    private static String station(String type) {
        return switch (type) {
            case "crafting_shaped" -> "Werkbank";
            case "crafting_shapeless", "crafting_transmute" -> "Werkbank (Anordnung egal)";
            case "smelting" -> "Ofen";
            case "blasting" -> "Schmelzofen";
            case "smoking" -> "Räucherofen";
            case "campfire_cooking" -> "Lagerfeuer";
            case "stonecutting" -> "Steinsäge";
            case "smithing_transform", "smithing_trim" -> "Schmiedetisch";
            default -> type;
        };
    }

    private int card(GuiGraphics g, Recipe r, int y, int mx, int my) {
        boolean table = r.type().startsWith("crafting");
        int rows = table ? 3 : 1;
        int ch = rows * 20 + 20;
        round(g, left + 8, y, Math.min(w - 16, 230), ch, BOT);
        g.drawString(font, station(r.type()), left + 15, y + 5, DIM, false);
        int slots = table ? 9 : r.slots().size();
        for (int i = 0; i < slots; i++) {
            List<String> options = i < r.slots().size() ? r.slots().get(i) : List.of();
            // Bei mehreren erlaubten Zutaten jede Sekunde die nächste zeigen
            String id = options.isEmpty() ? null
                    : options.get((int) (System.currentTimeMillis() / 1000 % options.size()));
            slot(g, id, left + 15 + (table ? i % 3 : i) * 20, y + 16 + (table ? i / 3 : 0) * 20, mx, my, 1);
        }
        int arrowX = left + 15 + (table ? 3 : slots) * 20 + 6;
        int midY = y + 16 + (rows - 1) * 10;
        g.drawString(font, "➜", arrowX, midY + 5, ACCENT, false);
        slot(g, r.result(), arrowX + 16, midY, mx, my, r.count());
        return ch;
    }

    private void slot(GuiGraphics g, String id, int x, int y, int mx, int my, int count) {
        boolean over = mx >= x && mx < x + 18 && my >= y && my < y + 18;
        g.fill(x, y, x + 18, y + 18, over && id != null ? 0xFF4B5E6E : SLOT);
        if (id == null) return;
        ItemStack stack = Session.stack(id);
        stack.setCount(count);
        g.renderItem(stack, x + 1, y + 1);
        g.renderItemDecorations(font, stack, x + 1, y + 1);
        if (over) hovered = id;
    }

    private void send() {
        Session.ask(input.getValue());
        input.setValue("");
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (!Session.busy) send();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double x = event.x(), y = event.y();
        if (x >= left + w - 30 && x < left + w - 6 && y >= top + h - 25 && y < top + h - 5) {
            if (!Session.busy) send();
            return true;
        }
        // Klick auf ein Item im Rezept zeigt dessen Rezept
        if (clickable != null && !Session.busy && Session.items != null) {
            Session.ask("Rezept " + Session.items.name(clickable));
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        int view = h - 59;
        scroll = Math.max(0, Math.min(Math.max(0, contentHeight - view), scroll + vertical * 20));
        return true;
    }
}
