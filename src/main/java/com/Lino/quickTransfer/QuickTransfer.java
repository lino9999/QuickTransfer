package com.Lino.quickTransfer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;

import java.util.HashSet;
import java.util.Set;

public class QuickTransfer extends JavaPlugin implements Listener, CommandExecutor {

    private Set<Material> allowedContainers;
    private boolean enabledByDefault;
    private double maxDistance;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadConfiguration();

        Bukkit.getPluginManager().registerEvents(this, this);
        getCommand("quicktransfer").setExecutor(this);

        getLogger().info("QuickTransfer has been enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("QuickTransfer has been disabled!");
    }

    private void loadConfiguration() {
        FileConfiguration config = getConfig();

        enabledByDefault = config.getBoolean("enabled", true);
        maxDistance = config.getDouble("max-distance", 10.0);

        allowedContainers = new HashSet<>();
        for (String containerType : config.getStringList("allowed-containers")) {
            try {
                Material material = Material.valueOf(containerType.toUpperCase());
                allowedContainers.add(material);
            } catch (IllegalArgumentException e) {
                getLogger().warning("Invalid container type in config: " + containerType);
            }
        }

        if (allowedContainers.isEmpty()) {
            allowedContainers.add(Material.CHEST);
            allowedContainers.add(Material.TRAPPED_CHEST);
            allowedContainers.add(Material.BARREL);
            allowedContainers.add(Material.SHULKER_BOX);
            allowedContainers.add(Material.HOPPER);
            allowedContainers.add(Material.DROPPER);
            allowedContainers.add(Material.DISPENSER);
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!enabledByDefault) return;

        Player player = event.getPlayer();

        if (!player.hasPermission("quicktransfer.use")) return;

        if (!player.isSneaking()) return;

        if (event.getAction() != org.bukkit.event.block.Action.LEFT_CLICK_AIR &&
                event.getAction() != org.bukkit.event.block.Action.LEFT_CLICK_BLOCK) return;

        ItemStack itemInHand = player.getInventory().getItemInMainHand();
        if (itemInHand == null || itemInHand.getType() == Material.AIR) return;

        RayTraceResult rayTrace = player.rayTraceBlocks(maxDistance);
        if (rayTrace == null || rayTrace.getHitBlock() == null) return;

        Block targetBlock = rayTrace.getHitBlock();

        if (!allowedContainers.contains(targetBlock.getType())) return;

        if (!(targetBlock.getState() instanceof Container)) return;

        Container container = (Container) targetBlock.getState();
        Inventory inventory = container.getInventory();

        event.setCancelled(true);

        ItemStack toTransfer = itemInHand.clone();
        int originalAmount = toTransfer.getAmount();

        int remainingSpace = getRemainingSpace(inventory, toTransfer);
        if (remainingSpace <= 0) return;

        int transferAmount = Math.min(originalAmount, remainingSpace);
        toTransfer.setAmount(transferAmount);

        inventory.addItem(toTransfer);

        if (transferAmount == originalAmount) {
            player.getInventory().setItemInMainHand(null);
        } else {
            itemInHand.setAmount(originalAmount - transferAmount);
        }

        player.updateInventory();
    }

    private int getRemainingSpace(Inventory inventory, ItemStack item) {
        int space = 0;

        for (ItemStack slot : inventory.getStorageContents()) {
            if (slot == null || slot.getType() == Material.AIR) {
                space += item.getMaxStackSize();
            } else if (slot.isSimilar(item)) {
                space += Math.max(0, item.getMaxStackSize() - slot.getAmount());
            }
        }

        return space;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("quicktransfer")) return false;

        if (!sender.hasPermission("quicktransfer.admin")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }

        if (args.length == 0 || !args[0].equalsIgnoreCase("reload")) {
            sender.sendMessage("§eUsage: /quicktransfer reload");
            return true;
        }

        reloadConfig();
        loadConfiguration();
        sender.sendMessage("§aQuickTransfer configuration reloaded successfully!");

        return true;
    }
}