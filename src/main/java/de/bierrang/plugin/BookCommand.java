package de.bierrang.plugin;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Locale;

public class BookCommand implements CommandExecutor {

    private final BierRuestung plugin;

    public BookCommand(BierRuestung plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("bierarmor.admin")) {
            sender.sendMessage(ChatColor.RED + "Keine Rechte.");
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage(ChatColor.RED + "Nur im Spiel nutzbar.");
            return true;
        }

        String id = args.length == 1 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (!ArmorManager.ENCHANTS.containsKey(id)) {
            p.sendMessage(ChatColor.RED + "Nutze: /beaconbook <name>");
            p.sendMessage(ChatColor.GRAY + "Verfügbar: " + String.join(", ", ArmorManager.ENCHANTS.keySet()));
            return true;
        }

        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        plugin.getArmorManager().applySpecialEnchant(book, id, 1);

        ItemMeta meta = book.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "Spezial-Buch: " + ArmorManager.ENCHANTS.get(id));
        book.setItemMeta(meta);

        p.getInventory().addItem(book).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        p.sendMessage(ChatColor.GREEN + "Buch '" + id + "' erhalten!");
        return true;
    }
}
