package de.bierrang.plugin;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class ArmorListener implements Listener {

    private static final List<String> EQUIPMENT_SUFFIXES = List.of(
            "_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS",
            "_SWORD", "_AXE", "_PICKAXE", "_SHOVEL", "_HOE");

    private final BierRuestung plugin;
    private final Set<UUID> exploding = new HashSet<>();

    public ArmorListener(BierRuestung plugin) {
        this.plugin = plugin;
    }

    // ---------- Amboss ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent e) {
        ItemStack base = e.getInventory().getFirstItem();
        ItemStack addition = e.getInventory().getSecondItem();
        if (base == null || addition == null) return;
        if (!(e.getView().getPlayer() instanceof Player p)) return;

        if (armors().isBeaconItem(base) && !p.hasPermission("bierarmor.admin")) {
            e.setResult(null);
            return;
        }

        if (addition.getType() != Material.ENCHANTED_BOOK || !isEquipment(base.getType())) return;

        ItemStack result = base.clone();
        boolean added = false;
        for (String id : ArmorManager.ENCHANTS.keySet()) {
            if (armors().hasEnchant(addition, id)) {
                added |= armors().applySpecialEnchant(result, id, 1);
            }
        }
        if (!added) return;

        e.setResult(result);
        e.getInventory().setRepairCost(5);
    }

    private boolean isEquipment(Material type) {
        return EQUIPMENT_SUFFIXES.stream().anyMatch(type.name()::endsWith);
    }

    // ---------- Kampf ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;

        ThreadLocalRandom random = ThreadLocalRandom.current();
        double baseDamage = e.getDamage();

        if (has(p, "giant")) {
            e.setDamage(e.getDamage() * 1.25);
        }
        if (has(p, "blitz") && random.nextDouble() < 0.15) {
            target.getWorld().strikeLightningEffect(target.getLocation());
            e.setDamage(e.getDamage() + 5.0);
        }
        if (has(p, "vampire") && p.getHealth() > 0) {
            double max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
            p.setHealth(Math.min(p.getHealth() + baseDamage * 0.25, max));
            p.spawnParticle(Particle.HEART, p.getLocation().add(0, 1, 0), 3);
        }
        if (has(p, "gift")) {
            target.addPotionEffect(new org.bukkit.potion.PotionEffect(
                    org.bukkit.potion.PotionEffectType.POISON, 100, 1, false, true, true));
        }
        if (has(p, "gier") && random.nextDouble() < 0.10) {
            int amount = random.nextInt(10, 31);
            if (Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "eco give " + p.getName() + " " + amount)) {
                p.sendMessage(ChatColor.GOLD + "+" + amount + " Coins (Gier)");
            }
        }
    }

    // ---------- Abbauen ----------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();

        if ((has(p, "telekinese") || has(p, "schmelzen")) && e.getExpToDrop() > 0) {
            p.giveExp(e.getExpToDrop(), true);
            e.setExpToDrop(0);
        }

        if (!has(p, "explosiv") || exploding.contains(p.getUniqueId())) return;

        Block center = e.getBlock();
        exploding.add(p.getUniqueId());
        try {
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        if (x == 0 && y == 0 && z == 0) continue;
                        Block block = center.getRelative(x, y, z);
                        if (block.getType().isAir() || block.isLiquid()) continue;
                        if (block.getType().getHardness() < 0) continue;
                        if (block.getState() instanceof TileState) continue;
                        // Löst ein eigenes BlockBreakEvent aus, Schutz-Plugins greifen also
                        p.breakBlock(block);
                    }
                }
            }
        } finally {
            exploding.remove(p.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent e) {
        Player p = e.getPlayer();
        boolean smelt = has(p, "schmelzen");
        boolean collect = smelt || has(p, "telekinese");
        if (!collect || e.getBlockState() instanceof org.bukkit.block.Container) return;

        Iterator<Item> items = e.getItems().iterator();
        while (items.hasNext()) {
            Item item = items.next();
            ItemStack stack = item.getItemStack();

            Material smelted = smelt ? smelted(stack.getType()) : null;
            if (smelted != null) {
                stack = new ItemStack(smelted, stack.getAmount());
                p.giveExp(2);
            }

            HashMap<Integer, ItemStack> leftover = p.getInventory().addItem(stack);
            if (leftover.isEmpty()) {
                items.remove();
            } else {
                item.setItemStack(leftover.values().iterator().next());
            }
        }
    }

    private Material smelted(Material type) {
        return switch (type) {
            case RAW_IRON -> Material.IRON_INGOT;
            case RAW_GOLD -> Material.GOLD_INGOT;
            case RAW_COPPER -> Material.COPPER_INGOT;
            case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
            default -> null;
        };
    }

    // ---------- XP ----------

    @EventHandler
    public void onXP(PlayerExpChangeEvent e) {
        for (ItemStack item : e.getPlayer().getInventory().getArmorContents()) {
            if (armors().hasEnchant(item, "erfolg")) {
                e.setAmount((int) (e.getAmount() * 1.5));
                return;
            }
        }
    }

    // ---------- Set-Bonus ----------

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent e) {
        refreshLater(e.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        for (ItemStack item : e.getPlayer().getInventory().getContents()) {
            armors().upgradeSpeed(item);
        }
        refreshLater(e.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        refreshLater(e.getPlayer());
    }

    private void refreshLater(Player p) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) refresh(p);
        });
    }

    public void refresh(Player p) {
        ItemStack[] armor = p.getInventory().getArmorContents();
        boolean changed = false;
        for (ItemStack item : armor) {
            changed |= armors().upgradeSpeed(item);
        }
        if (changed) p.getInventory().setArmorContents(armor);

        removeLegacyModifiers(p);

        boolean tank = hasFullSet(p, "tank");
        boolean giant = !tank && hasFullSet(p, "giant");

        boolean newGiant = setBonus(p, Attribute.GENERIC_SCALE, "set_giant_scale",
                0.4, AttributeModifier.Operation.ADD_SCALAR, giant);
        setBonus(p, Attribute.GENERIC_MAX_HEALTH, "set_giant_health",
                10, AttributeModifier.Operation.ADD_NUMBER, giant);
        boolean newTank = setBonus(p, Attribute.GENERIC_MOVEMENT_SPEED, "set_tank_speed",
                -0.3, AttributeModifier.Operation.ADD_SCALAR, tank);
        setBonus(p, Attribute.GENERIC_ARMOR, "set_tank_armor",
                10, AttributeModifier.Operation.ADD_NUMBER, tank);

        if (newGiant) p.sendMessage(ChatColor.DARK_GREEN + "Set-Bonus aktiviert: Riese");
        if (newTank) p.sendMessage(ChatColor.DARK_BLUE + "Set-Bonus aktiviert: Panzer");
    }

    public void removeBonuses(Player p) {
        setBonus(p, Attribute.GENERIC_SCALE, "set_giant_scale", 0, AttributeModifier.Operation.ADD_SCALAR, false);
        setBonus(p, Attribute.GENERIC_MAX_HEALTH, "set_giant_health", 0, AttributeModifier.Operation.ADD_NUMBER, false);
        setBonus(p, Attribute.GENERIC_MOVEMENT_SPEED, "set_tank_speed", 0, AttributeModifier.Operation.ADD_SCALAR, false);
        setBonus(p, Attribute.GENERIC_ARMOR, "set_tank_armor", 0, AttributeModifier.Operation.ADD_NUMBER, false);
    }

    /** Gibt true zurück, wenn der Bonus neu hinzugekommen ist. */
    private boolean setBonus(Player p, Attribute attribute, String name, double amount,
                             AttributeModifier.Operation operation, boolean active) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance == null) return false;

        NamespacedKey key = new NamespacedKey(plugin, name);
        boolean present = false;
        for (AttributeModifier modifier : new ArrayList<>(instance.getModifiers())) {
            if (!modifier.getKey().equals(key)) continue;
            if (active) present = true;
            else instance.removeModifier(modifier);
        }
        if (!active || present) return false;

        instance.addModifier(new AttributeModifier(key, amount, operation, EquipmentSlotGroup.ANY));
        return true;
    }

    /** Entfernt die aufgestapelten Boni der alten Plugin-Version (zufällige UUID als Schlüssel). */
    private void removeLegacyModifiers(Player p) {
        removeLegacy(p, Attribute.GENERIC_SCALE, 0.4, AttributeModifier.Operation.ADD_SCALAR);
        removeLegacy(p, Attribute.GENERIC_MAX_HEALTH, 10, AttributeModifier.Operation.ADD_NUMBER);
        removeLegacy(p, Attribute.GENERIC_MOVEMENT_SPEED, -0.3, AttributeModifier.Operation.ADD_SCALAR);
        removeLegacy(p, Attribute.GENERIC_ARMOR, 10, AttributeModifier.Operation.ADD_NUMBER);
    }

    private void removeLegacy(Player p, Attribute attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance == null) return;

        // Modifier von getragenen Items nicht anfassen
        Set<NamespacedKey> fromItems = new HashSet<>();
        List<ItemStack> equipped = new ArrayList<>(Arrays.asList(p.getInventory().getArmorContents()));
        equipped.add(p.getInventory().getItemInMainHand());
        equipped.add(p.getInventory().getItemInOffHand());
        for (ItemStack item : equipped) {
            if (item == null || !item.hasItemMeta()) continue;
            ItemMeta meta = item.getItemMeta();
            if (meta.getAttributeModifiers(attribute) == null) continue;
            meta.getAttributeModifiers(attribute).forEach(m -> fromItems.add(m.getKey()));
        }

        for (AttributeModifier modifier : new ArrayList<>(instance.getModifiers())) {
            if (modifier.getAmount() == amount && modifier.getOperation() == operation
                    && isUuid(modifier.getKey().getKey()) && !fromItems.contains(modifier.getKey())) {
                instance.removeModifier(modifier);
            }
        }
    }

    private boolean isUuid(String text) {
        return text.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    }

    // ---------- Hilfen ----------

    private ArmorManager armors() {
        return plugin.getArmorManager();
    }

    /** Effekt auf getragener Rüstung oder in der Haupthand, zählt nur einmal. */
    private boolean has(Player p, String id) {
        for (ItemStack item : p.getInventory().getArmorContents()) {
            if (armors().hasEnchant(item, id)) return true;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        return hand.getType() != Material.ENCHANTED_BOOK && armors().hasEnchant(hand, id);
    }

    private boolean hasFullSet(Player p, String id) {
        for (ItemStack item : p.getInventory().getArmorContents()) {
            if (!armors().hasEnchant(item, id)) return false;
        }
        return true;
    }
}
