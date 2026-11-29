package me.thomas.customweapons;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** {@code /weapon <list|reload|weapon-id> [player]} */
public final class WeaponCommand implements CommandExecutor, TabCompleter {

    private final CustomWeapons plugin;
    private final WeaponItems items;

    WeaponCommand(CustomWeapons plugin, WeaponItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            list(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {

            if (!sender.hasPermission("customweapons.reload")) {
                sender.sendMessage(Component.text("You do not have permission to do that.", NamedTextColor.RED));
                return true;
            }

            plugin.reloadConfig();
            sender.sendMessage(Component.text("CustomWeapons configuration reloaded.", NamedTextColor.GREEN));
            return true;
        }

        WeaponType type = WeaponType.byId(args[0]);

        if (type == null) {
            sender.sendMessage(Component.text("Unknown weapon: " + args[0], NamedTextColor.RED));
            return true;
        }

        Player target = resolveTarget(sender, args);
        if (target == null) return true;

        ItemStack item = items.create(type);

        // Anything that will not fit is dropped rather than deleted.
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
        for (ItemStack drop : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), drop);
        }

        target.sendMessage(Component.text("You received a ", NamedTextColor.GRAY).append(type.displayName()));

        if (!target.equals(sender)) {
            sender.sendMessage(Component.text("Gave ", NamedTextColor.GRAY)
                    .append(type.displayName())
                    .append(Component.text(" to " + target.getName(), NamedTextColor.GRAY)));
        }

        return true;
    }

    private Player resolveTarget(CommandSender sender, String[] args) {

        if (args.length >= 2) {

            Player target = Bukkit.getPlayerExact(args[1]);

            if (target == null) {
                sender.sendMessage(Component.text("Player not found: " + args[1], NamedTextColor.RED));
            }

            return target;
        }

        if (sender instanceof Player player) return player;

        sender.sendMessage(Component.text("Console must name a player: /weapon <weapon> <player>",
                NamedTextColor.RED));
        return null;
    }

    private void list(CommandSender sender) {

        sender.sendMessage(Component.text("Custom weapons:", NamedTextColor.GOLD));

        for (WeaponType type : WeaponType.values()) {

            int cooldown = plugin.getConfig().getInt("cooldowns." + type.id(), type.defaultCooldown());

            sender.sendMessage(Component.text("  /weapon " + type.id() + " ", NamedTextColor.YELLOW)
                    .append(type.displayName())
                    .append(Component.text(cooldown > 0 ? " (" + cooldown + "s cooldown)" : "", NamedTextColor.GRAY)));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {

            String prefix = args[0].toLowerCase(Locale.ROOT);

            for (WeaponType type : WeaponType.values()) {
                if (type.id().startsWith(prefix)) suggestions.add(type.id());
            }

            if ("list".startsWith(prefix)) suggestions.add("list");
            if ("reload".startsWith(prefix)) suggestions.add("reload");

            return suggestions;
        }

        if (args.length == 2) {

            String prefix = args[1].toLowerCase(Locale.ROOT);

            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    suggestions.add(player.getName());
                }
            }
        }

        return suggestions;
    }
}
