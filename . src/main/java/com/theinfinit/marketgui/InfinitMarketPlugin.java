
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
        10,11,12,13,14,15,16, 19,20,21,22,23,24,25,
        28,29,30,31,32,33,34, 37,38,39,40,41,42,43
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
        title = color(getConfig().getString("market.title", "&8INFINIT MARKET"));
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("INFINIT MARKET 2.0.0 habilitado.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("infinitmarket.admin")) {
                sender.sendMessage("§cVocê não tem permissão.");
                return true;
            }
            reloadConfig();
            sender.sendMessage("§aINFINIT MARKET recarregado.");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando só pode ser usado por um jogador.");
            return true;
        }
        openCategories(player);
        return true;
    }

    private void openCategories(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, title);
        var categories = getConfig().getConfigurationSection("market.categories");
        if (categories == null) {
            player.sendMessage("§cNenhuma categoria configurada.");
            return;
        }
        int index = 0;
        for (String id : categories.getKeys(false)) {
            if (index >= CATEGORY_SLOTS.length) break;
            String path = "market.categories." + id + ".";
            Material icon = parseMaterial(getConfig().getString(path + "icon", "CHEST"), Material.CHEST);
            ItemStack item = named(icon, getConfig().getString(path + "name", id));
            ItemMeta meta = item.getItemMeta();
            meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "category");
            meta.getPersistentDataContainer().set(categoryKey, PersistentDataType.STRING, id);
            item.setItemMeta(meta);
            inv.setItem(CATEGORY_SLOTS[index++], item);
        }
        player.openInventory(inv);
    }

    private void openOffers(Player player, String category) {
        String path = "market.categories." + category + ".items";
        if (!getConfig().isConfigurationSection(path)) {
            openCategories(player);
            return;
        }
        String categoryName = getConfig().getString("market.categories." + category + ".name", category);
        Inventory inv = Bukkit.createInventory(null, 54, title + " §8» " + ChatColor.stripColor(color(categoryName)));
        int index = 0;
        for (String materialName : getConfig().getConfigurationSection(path).getKeys(false)) {
            if (index >= OFFER_SLOTS.length) break;
            Material material = parseMaterial(materialName, null);
            if (material == null || !material.isItem()) continue;
            long buyPrice = Math.max(0, getConfig().getLong(path + "." + materialName + ".buy", 0));
            long sellPrice = Math.max(0, getConfig().getLong(path + "." + materialName + ".sell", 0));
            ItemStack offer = new ItemStack(material);
            ItemMeta meta = offer.getItemMeta();
            meta.setDisplayName("§f" + pretty(material));
            List<String> lore = new ArrayList<>();
            lore.add("§7Market compra de você: §a" + sellPrice + " IC");
            lore.add("§7Você compra do Market: §6" + buyPrice + " IC");
            lore.add(" ");
            lore.add("§aClique esquerdo: vender 1");
            lore.add("§aShift + esquerdo: vender tudo");
            lore.add("§6Clique direito: comprar 1");
            lore.add("§6Shift + direito: comprar o máximo");
            meta.setLore(lore);
            meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "offer");
            meta.getPersistentDataContainer().set(materialKey, PersistentDataType.STRING, material.name());
            offer.setItemMeta(meta);
            inv.setItem(OFFER_SLOTS[index++], offer);
        }
        ItemStack back = named(Material.ARROW, "§cVoltar às categorias");
        ItemMeta backMeta = back.getItemMeta();
        backMeta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "back");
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
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        ItemMeta meta = clicked.getItemMeta();
        String action = meta.getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
        if (action == null) return;
        if (action.equals("category")) {
            String category = meta.getPersistentDataContainer().get(categoryKey, PersistentDataType.STRING);
            if (category != null) openOffers(player, category);
            return;
        }
        if (action.equals("back")) {
            openCategories(player);
            return;
        }
        if (action.equals("offer")) {
            String materialName = meta.getPersistentDataContainer().get(materialKey, PersistentDataType.STRING);
            if (materialName != null) trade(player, materialName, event.isRightClick(), event.isShiftClick());
        }
    }

    private void trade(Player player, String materialName, boolean buying, boolean all) {
        Material material = parseMaterial(materialName, null);
        if (material == null) return;
        String pricePath = findPricePath(material);
        if (pricePath == null) {
            player.sendMessage("§cOferta não encontrada.");
            return;
        }
        long price = getConfig().getLong(pricePath + (buying ? ".buy" : ".sell"), 0);
        if (price <= 0) {
            player.sendMessage("§cEssa oferta está desativada.");
            return;
        }
        try {
            if (buying) buy(player, material, price, all);
            else sell(player, material, price, all);
        } catch (Exception ex) {
            getLogger().severe("Erro em troca de " + player.getName() + ": " + ex.getMessage());
            player.sendMessage("§cNão foi possível concluir a troca. Nenhum item deve ser perdido; avise a administração.");
        }
    }

    private void sell(Player player, Material material, long unitPrice, boolean all) throws Exception {
        int available = count(player, material);
        int amount = all ? available : Math.min(1, available);
        if (amount <= 0) {
            player.sendMessage("§cVocê não possui " + pretty(material) + ".");
            return;
        }
        long reward = Math.multiplyExact(unitPrice, amount);
        if (!remove(player, material, amount)) {
            player.sendMessage("§cNão foi possível retirar os itens.");
            return;
        }
        try {
            EconomyBridge.add(player.getUniqueId(), reward);
        } catch (Exception ex) {
            player.getInventory().addItem(new ItemStack(material, amount));
            throw ex;
        }
        player.sendMessage("§aVocê vendeu §f" + amount + "x " + pretty(material) + " §apor §6" + reward + " IC§a.");
    }

    private void buy(Player player, Material material, long unitPrice, boolean all) throws Exception {
        int maxStack = material.getMaxStackSize();
        int space = countFreeSpace(player, material);
        int affordable = (int) Math.min(Integer.MAX_VALUE, EconomyBridge.balance(player.getUniqueId()) / unitPrice);
        int amount = Math.min(space, affordable);
        if (!all) amount = Math.min(1, amount);
        amount = Math.min(amount, maxStack * 36);
        if (amount <= 0) {
            player.sendMessage("§cVocê não tem IC suficiente ou espaço no inventário.");
            return;
        }
        long cost = Math.multiplyExact(unitPrice, amount);
        EconomyBridge.withdraw(player.getUniqueId(), cost);
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(new ItemStack(material, amount));
        if (!leftovers.isEmpty()) {
            int notDelivered = leftovers.values().stream().mapToInt(ItemStack::getAmount).sum();
            int delivered = amount - notDelivered;
            long refund = Math.multiplyExact(unitPrice, notDelivered);
            if (refund > 0) EconomyBridge.add(player.getUniqueId(), refund);
            if (delivered <= 0) {
                player.sendMessage("§cNão foi possível entregar os itens. IC devolvido.");
                return;
            }
            long actualCost = Math.multiplyExact(unitPrice, delivered);
            player.sendMessage("§eInventário cheio: compra parcial de " + delivered + " itens por " + actualCost + " IC.");
            return;
        }
        player.sendMessage("§aVocê comprou §f" + amount + "x " + pretty(material) + " §apor §6" + cost + " IC§a.");
    }

    private String findPricePath(Material material) {
        var categories = getConfig().getConfigurationSection("market.categories");
        if (categories == null) return null;
        for (String category : categories.getKeys(false)) {
            String path = "market.categories." + category + ".items." + material.name();
            if (getConfig().isConfigurationSection(path)) return path;
        }
        return null;
    }

    private int count(Player player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && stack.getType() == material) total += stack.getAmount();
        }
        return total;
    }

    private int countFreeSpace(Player player, Material material) {
        int space = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack == null || stack.getType() == Material.AIR) space += material.getMaxStackSize();
            else if (stack.getType() == material) space += material.getMaxStackSize() - stack.getAmount();
        }
        return space;
    }

    private boolean remove(Player player, Material material, int amount) {
        if (count(player, material) < amount) return false;
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack stack = contents[i];
            if (stack == null || stack.getType() != material) continue;
            int take = Math.min(remaining, stack.getAmount());
            int left = stack.getAmount() - take;
            if (left == 0) contents[i] = null;
            else stack.setAmount(left);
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

    private Material parseMaterial(String name, Material fallback) {
        if (name == null) return fallback;
        try { return Material.valueOf(name.toUpperCase()); }
        catch (IllegalArgumentException ex) { return fallback; }
    }

    private String pretty(Material material) {
        String[] words = material.name().toLowerCase().split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (result.length() > 0) result.append(' ');
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    private static final class EconomyBridge {
        private static final String PLUGIN_NAME = "TheInfinitMarket";
        private static final String MAIN_CLASS = "com.theinfinit.market.MarketPlugin";
        private static Object instance;
        private static Field balancesField;
        private static Method getBalanceMethod;
        private static Method addBalanceMethod;
        private static Method saveMethod;

        private static Object plugin() throws Exception {
            Plugin plugin = Bukkit.getPluginManager().getPlugin(PLUGIN_NAME);
            if (plugin == null || !plugin.isEnabled() || !plugin.getClass().getName().equals(MAIN_CLASS)) {
                throw new IllegalStateException("TheInfinitMarket 1.4.0 não encontrado ou incompatível.");
            }
            if (instance == null) {
                instance = plugin;
                Class<?> type = plugin.getClass();
                balancesField = type.getDeclaredField("balances");
                balancesField.setAccessible(true);
                getBalanceMethod = type.getDeclaredMethod("getBalance", UUID.class);
                getBalanceMethod.setAccessible(true);
                addBalanceMethod = type.getDeclaredMethod("addBalance", UUID.class, long.class);
                addBalanceMethod.setAccessible(true);
                saveMethod = type.getDeclaredMethod("saveEconomyAndBounties");
                saveMethod.setAccessible(true);
            }
            return instance;
        }

        static long balance(UUID uuid) throws Exception {
            Object plugin = plugin();
            return (long) getBalanceMethod.invoke(plugin, uuid);
        }

        static void add(UUID uuid, long amount) throws Exception {
            if (amount <= 0) throw new IllegalArgumentException("Crédito precisa ser positivo.");
            Object plugin = plugin();
            addBalanceMethod.invoke(plugin, uuid, amount);
            saveMethod.invoke(plugin);
        }

        static void withdraw(UUID uuid, long amount) throws Exception {
            if (amount <= 0) throw new IllegalArgumentException("Débito precisa ser positivo.");
            Object plugin = plugin();
            Map<UUID, Long> balances = (Map<UUID, Long>) balancesField.get(plugin);
            long current = (long) getBalanceMethod.invoke(plugin, uuid);
            if (current < amount) throw new IllegalStateException("Saldo insuficiente.");
            balances.put(uuid, current - amount);
            saveMethod.invoke(plugin);
        }
    }
}
