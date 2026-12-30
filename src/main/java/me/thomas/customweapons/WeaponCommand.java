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

/** {@code /weapon <list|shop|reload|setprice|weapon-id> [args]} */
public final class WeaponCommand implements CommandExecutor, TabCompleter {

    private final CustomWeapons plugin;
    private final WeaponItems items;
    private final ShopGui shop;

    WeaponCommand(CustomWeapons plugin, WeaponItems items, ShopGui shop) {
        this.plugin = plugin;
        this.items = items;
        this.shop = shop;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if(!sender.hasPermission("customweapons.command")&&!sender.hasPermission("skiesweapons.command")){sender.sendMessage(Text.message(plugin,"messages.no-permission","<red>No permission."));return true;}
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            list(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {

            case "shop", "gui" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Text.message(plugin, "messages.player-only",
                            "%prefix%<red>Only players can open the shop."));
                    return true;
                }
                shop.open(player);
                return true;
            }

            case "hud" -> {
                if(!(sender instanceof Player player)){sender.sendMessage(Text.parse("<red>Player only."));return true;}
                String mode=args.length>1?args[1].toLowerCase(Locale.ROOT):"status";
                if(mode.equals("on"))mode="auto";
                if(mode.equals("status")){player.sendMessage(Text.parse("<light_purple>Cooldown HUD: <white>"+plugin.hud().preference(player)+(plugin.hud().globallyEnabled()?"":" <red>(disabled in hud.yml)")));return true;}
                if(!plugin.hud().setMode(player,mode)){player.sendMessage(Component.text("/cw hud <auto|actionbar|bossbar|off|default|status>"));return true;}
                player.sendMessage(Text.parse("<light_purple>Cooldown HUD: <white>"+mode+(plugin.hud().globallyEnabled()?"":" <red>(disabled in hud.yml)")));return true;
            }
            case "cosmetics" -> {
                if(!(sender instanceof Player player))return true;
                plugin.progressionGui().open(player,"cosmetics",null);
                return true;
            }
            case "cosmetic" -> {
                if(!sender.hasPermission("customweapons.admin")&&!sender.hasPermission("skiesweapons.admin"))return true;
                if(args.length<3)return true;
                Player target=Bukkit.getPlayerExact(args[2]);if(target==null)return true;
                String id=args.length>3?args[3]:"";
                switch(args[1]){
                    case "grant","revoke" -> {if(plugin.cosmetics().ids().contains(id))plugin.progression().ownership(target.getUniqueId(),id,args[1].equals("grant"));}
                    case "apply" -> Threads.runOn(plugin,target,()->plugin.cosmetics().apply(target,id));
                    case "remove" -> Threads.runOn(plugin,target,()->plugin.cosmetics().remove(target));
                }
                return true;
            }
            case "xp" -> {
                if(!sender.hasPermission("skiesweapons.admin")&&!sender.hasPermission("customweapons.admin")){sender.sendMessage(Text.parse("<red>No permission."));return true;}
                if(args.length!=4){sender.sendMessage(Text.parse("<yellow>/sw xp <player> <weapon> <amount>"));return true;}
                Player target=Bukkit.getPlayerExact(args[1]); WeaponType type=WeaponType.byId(args[2]);
                long amount;try{amount=Long.parseLong(args[3]);}catch(NumberFormatException ex){amount=-1;}
                if(target==null||type==null||amount<0){sender.sendMessage(Text.parse("<red>Invalid player, weapon or XP."));return true;}
                plugin.progression().xp(target.getUniqueId(),type.id(),amount);
                sender.sendMessage(Text.parse("<green>Mastery XP awarded."));return true;
            }
            case "cooldown" -> {
                if(!sender.hasPermission("customweapons.admin")&&!sender.hasPermission("skiesweapons.admin"))return true;
                if(args.length<3)return true;
                Player target=Bukkit.getPlayerExact(args[2]);if(target==null)return true;
                WeaponType filter=args.length>3?WeaponType.byId(args[3]):null;
                if(args.length>3&&filter==null)return true;
                if(args[1].equals("reset"))plugin.cooldowns().reset(target.getUniqueId(),filter==null?null:filter.id());
                else if(args[1].equals("check"))for(WeaponType t:WeaponType.values())if(filter==null||filter==t)sender.sendMessage(Text.parse("<aqua>"+t.id()+": <white>"+plugin.cooldowns().remaining(target.getUniqueId(),t.id())+" ms"));
                return true;
            }
            case "give" -> {
                if(!sender.hasPermission("customweapons.give")&&!sender.hasPermission("skiesweapons.give"))return true;
                if(args.length<3)return true;Player target=Bukkit.getPlayerExact(args[1]);WeaponType type=WeaponType.byId(args[2]);if(target==null||type==null)return true;
                int amount=1;try{if(args.length>3)amount=Integer.parseInt(args[3]);}catch(NumberFormatException ex){return true;}
                int count=Math.min(64,Math.max(1,amount));
                Threads.runOn(plugin,target,()->{for(int i=0;i<count;i++)target.getInventory().addItem(items.create(type)).values().forEach(drop->target.getWorld().dropItemNaturally(target.getLocation(),drop));});
                return true;
            }
            case "stats", "mastery", "collection", "leaderboard" -> {
                if(!(sender instanceof Player player)){sender.sendMessage(Text.parse("<red>Player only."));return true;}
                WeaponType filter=args.length>1?WeaponType.byId(args[1]):null;
                if(args.length>1&&filter==null){sender.sendMessage(Text.parse("<red>Unknown weapon."));return true;}
                plugin.progressionGui().open(player,args[0],filter);
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("customweapons.reload")) {
                    sender.sendMessage(Text.message(plugin, "messages.no-permission",
                            "%prefix%<red>You do not have permission to do that."));
                    return true;
                }
                plugin.reload();
                sender.sendMessage(Text.message(plugin, "messages.reloaded",
                        "%prefix%<green>SkiesWeapons configuration reloaded."));
                return true;
            }

            case "setprice" -> {
                return setPrice(sender, args);
            }

            default -> {
                // Falls through to the give-a-weapon form below.
            }
        }

        WeaponType type = WeaponType.byId(args[0]);

        if (type == null) {
            sender.sendMessage(Text.message(plugin, "messages.unknown-weapon",
                    "%prefix%<red>Unknown weapon: <white>%input%", "%input%", args[0]));
            return true;
        }

        if (!sender.hasPermission("customweapons.give")) {
            sender.sendMessage(Text.message(plugin, "messages.no-permission",
                    "%prefix%<red>You do not have permission to hand out weapons."));
            return true;
        }

        Player target = resolveTarget(sender, args);
        if (target == null) return true;

        // The target may be online in another region, so its inventory is only touched
        // on the thread that owns it.
        Threads.runOn(plugin, target, () -> {

            ItemStack item = items.create(type);

            // Anything that will not fit is dropped rather than deleted.
            Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
            for (ItemStack drop : leftover.values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), drop);
            }

            target.sendMessage(Text.message(plugin, "messages.received",
                    "%prefix%<gray>You received %weapon%<gray>.", "%weapon%", items.rawName(type)));
        });

        if (!target.equals(sender)) {
            sender.sendMessage(Text.message(plugin, "messages.gave",
                    "%prefix%<gray>Gave %weapon% <gray>to <white>%player%<gray>.",
                    "%weapon%", items.rawName(type), "%player%", target.getName()));
        }

        return true;
    }

    private boolean setPrice(CommandSender sender, String[] args) {

        if (!sender.hasPermission("customweapons.admin")) {
            sender.sendMessage(Text.message(plugin, "messages.no-permission",
                    "%prefix%<red>You do not have permission to change shop prices."));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /weapon setprice <weapon> <price>", NamedTextColor.RED));
            return true;
        }

        WeaponType type = WeaponType.byId(args[1]);

        if (type == null) {
            sender.sendMessage(Text.message(plugin, "messages.unknown-weapon",
                    "%prefix%<red>Unknown weapon: <white>%input%", "%input%", args[1]));
            return true;
        }

        double price;

        try {
            price = Double.parseDouble(args[2]);
        } catch (NumberFormatException ex) {
            sender.sendMessage(Component.text("Price must be a number, for example 64 or 250.", NamedTextColor.RED));
            return true;
        }

        if (!Double.isFinite(price) || price < 0 || price > Integer.MAX_VALUE) {
            sender.sendMessage(Component.text("Price must be finite, nonnegative and within the supported range.", NamedTextColor.RED));
            return true;
        }

        synchronized(plugin) {
            java.io.File file=new java.io.File(plugin.getDataFolder(),"config.yml");
            var disk=new org.bukkit.configuration.file.YamlConfiguration();
            try {
                disk.load(file); disk.set("shop.items."+type.id()+".price",price);
                disk.save(file); plugin.reload();
            } catch (Exception ex){sender.sendMessage(Text.parse("<red>Unable to update config.yml: "+ex.getMessage()));return true;}
        }

        String formatted = price == Math.rint(price) ? String.valueOf((long) price) : String.valueOf(price);

        sender.sendMessage(Text.message(plugin, "messages.price-set",
                "%prefix%<green>%weapon% <green>now costs <gold>%price%<green>.",
                "%weapon%", items.rawName(type), "%price%", formatted));

        return true;
    }

    private Player resolveTarget(CommandSender sender, String[] args) {

        if (args.length >= 2) {

            Player target = Bukkit.getPlayerExact(args[1]);

            if (target == null) {
                sender.sendMessage(Text.message(plugin, "messages.no-target",
                        "%prefix%<red>Player not found: <white>%input%", "%input%", args[1]));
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

            int cooldown = items.cooldown(type);

            sender.sendMessage(Component.text("  /weapon " + type.id() + " ", NamedTextColor.YELLOW)
                    .append(Text.item(items.rawName(type)))
                    .append(Component.text(cooldown > 0
                            ? "  (" + type.keybind() + ", " + cooldown + "s cooldown)"
                            : "  (" + type.keybind() + ")", NamedTextColor.GRAY)));
        }

        sender.sendMessage(Component.text("  /weapon shop", NamedTextColor.YELLOW)
                .append(Component.text("  open the shop GUI", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("  /weapon setprice <weapon> <price>", NamedTextColor.YELLOW)
                .append(Component.text("  re-price a shop entry", NamedTextColor.GRAY)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {

            String prefix = args[0].toLowerCase(Locale.ROOT);

            for (WeaponType type : WeaponType.values()) {
                if (type.id().startsWith(prefix)) suggestions.add(type.id());
            }

            for (String sub : List.of("list", "shop", "reload", "setprice", "stats", "mastery", "collection", "leaderboard", "give", "cooldown", "cosmetics", "cosmetic", "xp", "hud")) {
                if (sub.startsWith(prefix)) suggestions.add(sub);
            }

            return suggestions;
        }

        if (args.length == 2) {

            String prefix = args[1].toLowerCase(Locale.ROOT);

            if(args[0].equalsIgnoreCase("hud"))return List.of("auto","actionbar","bossbar","off","default","status").stream().filter(x->x.startsWith(prefix)).toList();
            if (args[0].equalsIgnoreCase("setprice")) {
                for (WeaponType type : WeaponType.values()) {
                    if (type.id().startsWith(prefix)) suggestions.add(type.id());
                }
                return suggestions;
            }

            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    suggestions.add(player.getName());
                }
            }
        }

        return suggestions;
    }
}
