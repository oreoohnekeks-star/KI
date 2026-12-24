package de.mcki;

import com.mojang.blaze3d.platform.InputConstants;
import de.mcki.ui.ChatScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class McKiMod implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("mcki");

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("mcki", "main"));
        KeyMapping open = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.mcki.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.consumeClick()) {
                if (client.screen == null) client.setScreen(new ChatScreen());
            }
        });
    }
}
