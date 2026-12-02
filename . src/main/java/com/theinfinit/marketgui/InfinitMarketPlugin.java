
package com.theinfinit.marketgui;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class InfinitMarketPlugin extends JavaPlugin implements Listener {

    private static final int[] CATEGORY_SLOTS = {10, 12, 14, 16, 28, 30, 32, 34};

    private static final int[] OFFER_SLOTS = {
        10,11,12,13,14,15,16,
        19,20,21,22,23,24,25,
        28,29,30,31,32,33,34,
        37,38,39,40,41,42,43
    };

    private NamespacedKey actionKey;
    private NamespacedKey categoryKey;
    private NamespacedKey materialKey;
    private String title;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        actionKey = new NamespacedKey(this, "action");
        categoryKey = new NamespacedKey(this, "category");
        materialKey = new NamespacedKey(this, "material");

        title = color(getConfig().getString(
            "market.title", "&8INFINIT MARKET"
        ));

        getServer().getPluginManager().registerEvents(this, this);

        getLogger().info("INFINIT MARKET 1.0.0 habilitado!");
    }

    @Override
    public boolean onCommand(
        CommandSender sender,
        Command command,
        String label,
        String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando só pode ser usado por um jogador.");
            return true;
        }

        openCategories(player);
        return true;
    }

    private void openCategories(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, title);

        var categories = getConfig().getConfigurationSection(
            "market.categories"
        );

        if (categories == null) {
            player.sendMessage("§cNenhuma categoria configurada.");
            return;
        }

        int index = 0;

        for (String id : categories.getKeys(false)) {
            if (index >= CATEGORY_SLOTS.length) break;

            String path = "market.categories." + id + ".";

            Material icon = material(
                getConfig().getString(path + "icon", "CHEST"),
                Material.CHEST
            );

            ItemStack item = named(
                icon,
                getConfig().getString(path + "name", id)
            );

            ItemMeta meta = item.getItemMeta();

            meta.getPersistentDataContainer().set(
                actionKey,
                PersistentDataType.STRING,
                "category"
            );

            meta.getPersistentDataContainer().set(
                categoryKey,
                PersistentDataType.STRING,
                id
            );

            item.setItemMeta(meta);

            inv.setItem(CATEGORY_SLOTS[index++], item);
        }

        player.openInventory(inv);
    }

    private void openOffers(Player player, String category) {
        String path = "market.categories." + category + ".items";

        if (!getConfig().isConfigurationSection(path)) {
            player.sendMessage("§cEssa categoria não existe.");
            openCategories(player);
            return;
        }

        String catName = getConfig().getString(
            "market.categories." + category + ".name",
            category
        );

        Inventory inv = Bukkit.createInventory(
            null,
            54,
            title + " §8» " + ChatColor.stripColor(color(catName))
        );

        int index = 0;

        for (String materialName :
            getConfig().getConfigurationSection(path).getKeys(false)) {

            if (index >= OFFER_SLOTS.length) break;

            Material mat = material(materialName, null);

            if (mat == null || !mat.isItem()) continue;

            long price = Math.max(
                0,
                getConfig().getLong(path + "." + materialName, 0)
            );

            ItemStack offer = new ItemStack(mat, 1);
            ItemMeta meta = offer.getItemMeta();

            meta.setDisplayName("§fVender " + pretty(mat));

            List<String> lore = new ArrayList<>();
            lore.add("§7Você entrega: §f1x " + pretty(mat));
            lore.add("§7Você recebe: §6" + price + " IC");
            lore.add("§eClique: vender 1 unidade");
            lore.add("§eShift + clique: vender o máximo possível");

            meta.setLore(lore);

            meta.getPersistentDataContainer().set(
                actionKey,
                PersistentDataType.STRING,
                "sell"
            );

            meta.getPersistentDataContainer().set(
                materialKey,
                PersistentDataType.STRING,
                mat.name()
            );

            offer.setItemMeta(meta);

            inv.setItem(OFFER_SLOTS[index++], offer);
        }

        ItemStack back = named(
            Material.ARROW,
            "§cVoltar às categorias"
        );

        ItemMeta backMeta = back.getItemMeta();

        backMeta.getPersistentDataContainer().set(
            actionKey,
            PersistentDataType.STRING,
            "back"
        );

        back.setItemMeta(backMeta);
        inv.setItem(49, back);

        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        String viewTitle = event.getView().getTitle();

        if (!viewTitle.startsWith(title)) return;

        event.setCancelled(true);

        if (event.getClickedInventory() == null) return;

        if (event.getClickedInventory()
            != event.getView().getTopInventory()) return;

        ItemStack clicked = event.getCurrentItem();

        if (clicked == null || !clicked.hasItemMeta()) return;

        ItemMeta meta = clicked.getItemMeta();

        String action = meta.getPersistentDataContainer().get(
            actionKey,
            PersistentDataType.STRING
        );

        if (action == null) return;

        if (action.equals("category")) {
            String category = meta.getPersistentDataContainer().get(
                categoryKey,
                PersistentDataType.STRING
            );

            if (category != null) openOffers(player, category);

        } else if (action.equals("back")) {
            openCategories(player);

        } else if (action.equals("sell")) {
            String materialName = meta.getPersistentDataContainer().get(
                materialKey,
                PersistentDataType.STRING
            );

            if (materialName != null) {
                sell(player, materialName, event.isShiftClick());
            }
        }
    }

    private void sell(
        Player player,
        String materialName,
        boolean sellAll
    ) {
        Material mat = material(materialName, null);

        if (mat == null) return;

        long price = findPrice(mat);

        if (price <= 0) {
            player.sendMessage("§cEssa oferta está desativada.");
            return;
        }

        int available = count(player, mat);

        int amount = sellAll
            ? available
            : Math.min(1, available);

        if (amount <= 0) {
            player.sendMessage(
                "§cVocê não tem " + pretty(mat) + " no inventário."
            );
            return;
        }

        long reward;

        try {
            reward = Math.multiplyExact(price, amount);
        } catch (ArithmeticException ex) {
            player.sendMessage("§cValor da troca excede o limite.");
            return;
        }

        if (!remove(player, mat, amount)) {
            player.sendMessage(
                "§cNão foi possível retirar os itens. Tente novamente."
            );
            return;
        }

        try {
            EconomyBridge.deposit(player.getUniqueId(), reward);

            player.sendMessage(
                "§aVenda concluída! §f" + amount + "x "
                + pretty(mat) + " §7por §6" + reward + " IC§7."
            );

            player.sendMessage(
                "§7Saldo atualizado: §6"
                + EconomyBridge.balance(player.getUniqueId())
                + " IC"
            );

        } catch (Exception ex) {
            player.getInventory().addItem(new ItemStack(mat, amount));

            player.sendMessage(
                "§cNão foi possível atualizar sua carteira. "
                + "Seus itens foram devolvidos."
            );

            getLogger().severe(
                "Falha na integração com a economia: "
                + ex.getMessage()
            );
        }
    }

    private long findPrice(Material material) {
        var categories = getConfig().getConfigurationSection(
            "market.categories"
        );

        if (categories == null) return 0;

        for (String category : categories.getKeys(false)) {
            String path = "market.categories."
                + category + ".items." + material.name();

            if (getConfig().contains(path)) {
                return Math.max(0, getConfig().getLong(path));
            }
        }

        return 0;
    }

    private int count(Player player, Material material) {
        int total = 0;

        for (ItemStack stack :
            player.getInventory().getStorageContents()) {

            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }

        return total;
    }

    private boolean remove(
        Player player,
        Material material,
        int amount
    ) {
        if (count(player, material) < amount) return false;

        int remaining = amount;

        ItemStack[] contents =
            player.getInventory().getStorageContents();

        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack stack = contents[i];

            if (stack == null || stack.getType() != material) continue;

            int take = Math.min(remaining, stack.getAmount());
            int left = stack.getAmount() - take;

            if (left == 0) {
                contents[i] = null;
            } else {
                stack.setAmount(left);
            }

            remaining -= take;
        }

        player.getInventory().setStorageContents(contents);

        return remaining == 0;
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(color(name));

        item.setItemMeta(meta);

        return item;
    }

    private Material material(String name, Material fallback) {
        if (name == null) return fallback;

        try {
            return Material.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private String pretty(Material material) {
        String[] words = material.name().toLowerCase().split("_");

        StringBuilder result = new StringBuilder();

        for (String word : words) {
            if (result.length() > 0) result.append(" ");

            result.append(
                Character.toUpperCase(word.charAt(0))
            ).append(word.substring(1));
        }

        return result.toString();
    }

    private String color(String value) {
        return ChatColor.translateAlternateColorCodes(
            '&',
            value == null ? "" : value
        );
    }

    private static final class EconomyBridge {

        private static final String MAIN_CLASS =
            "com.theinfinit.market.MarketPlugin";

        private static Object instance;
        private static Field balancesField;
        private static Method getBalanceMethod;
        private static Method addBalanceMethod;
        private static Method saveMethod;

        private static Object plugin() throws Exception {
            Plugin plugin = Bukkit.getPluginManager().getPlugin(
                "TheInfinitMarket"
            );

            if (plugin == null || !plugin.isEnabled()
                || !plugin.getClass().getName().equals(MAIN_CLASS)) {

                throw new IllegalStateException(
                    "Plugin TheInfinitMarket 1.4.0 "
                    + "não encontrado/compatível."
                );
            }

            if (instance == null) {
                instance = plugin;

                Class<?> type = plugin.getClass();

                balancesField = type.getDeclaredField("balances");
                balancesField.setAccessible(true);

                getBalanceMethod =
                    type.getDeclaredMethod("getBalance", UUID.class);

                getBalanceMethod.setAccessible(true);

                addBalanceMethod =
                    type.getDeclaredMethod(
                        "addBalance",
                        UUID.class,
                        long.class
                    );

                addBalanceMethod.setAccessible(true);

                saveMethod =
                    type.getDeclaredMethod("saveEconomyAndBounties");

                saveMethod.setAccessible(true);
            }

            return instance;
        }

        static long balance(UUID uuid) throws Exception {
            Object plugin = plugin();

            return (long) getBalanceMethod.invoke(plugin, uuid);
        }

        @SuppressWarnings("unchecked")
        static void deposit(UUID uuid, long amount) throws Exception {
            if (amount <= 0) {
                throw new IllegalArgumentException("Valor inválido.");
            }

            Object plugin = plugin();

            Map<UUID, Long> balances =
                (Map<UUID, Long>) balancesField.get(plugin);

            long current =
                (long) getBalanceMethod.invoke(plugin, uuid);

            long next;

            try {
                next = Math.addExact(current, amount);
            } catch (ArithmeticException ex) {
                throw new IllegalStateException(
                    "Saldo excederia o limite."
                );
            }

            addBalanceMethod.invoke(plugin, uuid, amount);

            long updated =
                (long) getBalanceMethod.invoke(plugin, uuid);

            if (updated != next) {
                balances.put(uuid, next);

                throw new IllegalStateException(
                    "A carteira não confirmou o novo saldo."
                );
            }

            saveMethod.invoke(plugin);
        }
    }
}
