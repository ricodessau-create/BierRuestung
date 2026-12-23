package de.bierrang.plugin;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ArmorManager {

    public static final Map<String, String> ENCHANTS = new LinkedHashMap<>();

    static {
        ENCHANTS.put("vampire", "Vampir");
        ENCHANTS.put("giant", "Riese");
        ENCHANTS.put("tank", "Panzer");
        ENCHANTS.put("telekinese", "Telekinese");
        ENCHANTS.put("blitz", "Blitz");
        ENCHANTS.put("gift", "Gift");
        ENCHANTS.put("erfolg", "Erfolg");
        ENCHANTS.put("gier", "Gier");
        ENCHANTS.put("schmelzen", "Schmelzen");
        ENCHANTS.put("explosiv", "Explosiv");
    }

    private final BierRuestung plugin;

    public ArmorManager(BierRuestung plugin) {
        this.plugin = plugin;
    }

    public ItemStack createBeaconArmor(Material baseMat) {
        ItemStack item = new ItemStack(baseMat);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName("§6Beacon " + baseMat.name().replace("DIAMOND_", ""));
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(key("beacon_armor"), PersistentDataType.BYTE, (byte) 1);

        addAttribute(meta, baseMat, Attribute.GENERIC_ARMOR, "armor",
                getArmorValue(baseMat, 25), AttributeModifier.Operation.ADD_NUMBER);
        addAttribute(meta, baseMat, Attribute.GENERIC_ARMOR_TOUGHNESS, "toughness",
                getArmorValue(baseMat, 15), AttributeModifier.Operation.ADD_NUMBER);
        addAttribute(meta, baseMat, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "knockback",
                0.2, AttributeModifier.Operation.ADD_NUMBER);
        addAttribute(meta, baseMat, Attribute.GENERIC_MOVEMENT_SPEED, "speed",
                0.05, AttributeModifier.Operation.ADD_SCALAR);

        item.setItemMeta(meta);
        return item;
    }

    /** Ersetzt auf alter Beacon-Rüstung den festen Speed-Wert durch 5 %. */
    public boolean upgradeSpeed(ItemStack item) {
        if (!isBeaconItem(item)) return false;
        ItemMeta meta = item.getItemMeta();
        Collection<AttributeModifier> modifiers = meta.getAttributeModifiers(Attribute.GENERIC_MOVEMENT_SPEED);
        if (modifiers == null) return false;

        boolean changed = false;
        for (AttributeModifier modifier : new ArrayList<>(modifiers)) {
            if (modifier.getOperation() == AttributeModifier.Operation.ADD_NUMBER && modifier.getAmount() == 0.05) {
                meta.removeAttributeModifier(Attribute.GENERIC_MOVEMENT_SPEED, modifier);
                changed = true;
            }
        }
        if (changed) {
            addAttribute(meta, item.getType(), Attribute.GENERIC_MOVEMENT_SPEED, "speed",
                    0.05, AttributeModifier.Operation.ADD_SCALAR);
            item.setItemMeta(meta);
        }
        return changed;
    }

    public boolean applySpecialEnchant(ItemStack item, String id, int level) {
        String enchant = id.toLowerCase(Locale.ROOT);
        if (item == null || !ENCHANTS.containsKey(enchant) || hasEnchant(item, enchant)) return false;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;

        List<String> lore = meta.hasLore() ? meta.getLore() : new ArrayList<>();
        lore.add("§d§l" + ENCHANTS.get(enchant) + " " + toRoman(level));
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(key("custom_enchant_" + enchant), PersistentDataType.INTEGER, level);
        item.setItemMeta(meta);
        return true;
    }

    public boolean hasEnchant(ItemStack item, String id) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(key("custom_enchant_" + id), PersistentDataType.INTEGER);
    }

    public boolean isBeaconItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(key("beacon_armor"), PersistentDataType.BYTE);
    }

    private NamespacedKey key(String name) {
        return new NamespacedKey(plugin, name);
    }

    private void addAttribute(ItemMeta meta, Material type, Attribute attribute, String name,
                              double amount, AttributeModifier.Operation operation) {
        NamespacedKey modifierKey = key(name + "_" + type.name().toLowerCase(Locale.ROOT));
        meta.addAttributeModifier(attribute,
                new AttributeModifier(modifierKey, amount, operation, EquipmentSlotGroup.ARMOR));
    }

    private double getArmorValue(Material type, int total) {
        return switch (type) {
            case DIAMOND_HELMET, DIAMOND_BOOTS -> Math.round(total * 0.15);
            case DIAMOND_CHESTPLATE -> Math.round(total * 0.40);
            case DIAMOND_LEGGINGS -> Math.round(total * 0.30);
            default -> 1;
        };
    }

    private String toRoman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(n);
        };
    }
}
