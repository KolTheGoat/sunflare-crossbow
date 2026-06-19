package com.modforge.sunflare;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class SunflareCrossbowPlugin extends JavaPlugin implements Listener, CommandExecutor {
    private static final long COOLDOWN_MS = 4_500;

    private NamespacedKey itemKey;
    private NamespacedKey recipeKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        itemKey = new NamespacedKey(this, "sunflare_crossbow");
        recipeKey = new NamespacedKey(this, "sunflare_crossbow_recipe");

        Bukkit.getPluginManager().registerEvents(this, this);
        registerRecipe();

        if (getCommand("sunflarecrossbow") != null) {
            getCommand("sunflarecrossbow").setExecutor(this);
        }
    }

    @Override
    public void onDisable() {
        cooldowns.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can receive Sunflare Crossbow.");
            return true;
        }

        player.getInventory().addItem(createItem());
        player.sendMessage(ChatColor.GOLD + "Sunflare Crossbow added to your inventory.");
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        if (!isCustomItem(player.getInventory().getItemInMainHand())) {
            return;
        }

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        long lastUse = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        long remaining = COOLDOWN_MS - (now - lastUse);

        if (remaining > 0) {
            player.sendActionBar(ChatColor.RED + "Ability recharging: " + String.format("%.1f", remaining / 1000.0) + "s");
            return;
        }

        cooldowns.put(player.getUniqueId(), now);
        solarBurst(player);
    }

    private void solarBurst(Player player) {
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1.0f, 0.75f);
        player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 1.0, 0), 120, 2.6, 0.55, 2.6, 0.08);
        damageNearby(player, player.getLocation(), 5.0, 8.0, true, 1.0);
    }

    private int damageNearby(Player player, Location center, double radius, double damage, boolean ignite, double knockbackStrength) {
        int hits = 0;
        for (Entity nearby : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (!(nearby instanceof LivingEntity target) || target.equals(player)) {
                continue;
            }

            hits++;
            target.damage(damage, player);
            if (ignite) {
                target.setFireTicks(Math.max(target.getFireTicks(), 80));
            }
            Vector knockback = target.getLocation().toVector().subtract(center.toVector());
            if (knockback.lengthSquared() > 0.01) {
                target.setVelocity(knockback.normalize().multiply(knockbackStrength).setY(0.45));
            }
        }
        return hits;
    }

    private void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, createItem());
        recipe.shape("ABA", " C ", " D ");
        recipe.setIngredient('A', Material.FIRE_CHARGE);
        recipe.setIngredient('B', Material.GOLD_INGOT);
        recipe.setIngredient('C', Material.DIAMOND);
        recipe.setIngredient('D', Material.CROSSBOW);
        Bukkit.addRecipe(recipe);
    }

    private ItemStack createItem() {
        ItemStack item = new ItemStack(Material.CROSSBOW);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Sunflare Crossbow");
        meta.setLore(java.util.List.of(
                ChatColor.GRAY + "Right-click to release a solar burst around you.",
                ChatColor.DARK_GRAY + "Craftable ModForge item"));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isCustomItem(ItemStack item) {
        if (item == null || item.getType() != Material.CROSSBOW || !item.hasItemMeta()) {
            return false;
        }

        Byte marker = item.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }
}
