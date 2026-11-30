package me.thomas.customweapons;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * Every user-facing string in this plugin goes through MiniMessage, so names, lore,
 * the shop and chat messages all support colours, gradients, bold/italic and
 * {@code <font:...>} tags from config.yml.
 */
public final class Text {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    /** Item names and lore are not italic unless the template asks for it. */
    private static final Style NOT_ITALIC = Style.empty().decoration(TextDecoration.ITALIC, false);

    private Text() {
    }

    /**
     * Parses a MiniMessage template. A broken template falls back to literal text
     * instead of throwing inside an inventory or command.
     */
    public static Component parse(String template) {
        if (template == null) return Component.empty();
        try {
            return MINI.deserialize(template);
        } catch (RuntimeException ex) {
            return Component.text(template);
        }
    }

    /** Parses one item line, defaulting to non-italic like vanilla item text. */
    public static Component item(String template) {
        return parse(template).applyFallbackStyle(NOT_ITALIC);
    }

    public static List<Component> itemLines(List<String> templates) {
        List<Component> lines = new ArrayList<>(templates.size());
        for (String template : templates) lines.add(item(template));
        return lines;
    }

    /** Substitutes %placeholder% pairs; the value may itself contain MiniMessage. */
    public static String replace(String template, String... replacements) {
        if (template == null) return "";
        String result = template;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            result = result.replace(replacements[i], replacements[i + 1]);
        }
        return result;
    }

    /**
     * Builds a chat message from config.yml, substituting {@code %prefix%} and the
     * given placeholder pairs before parsing.
     */
    public static Component message(CustomWeapons plugin, String path, String fallback, String... replacements) {
        String raw = plugin.getConfig().getString(path, fallback);
        if (raw == null) raw = fallback;
        String withPrefix = raw.replace("%prefix%", plugin.getConfig().getString("messages.prefix", ""));
        return parse(replace(withPrefix, replacements));
    }
}
