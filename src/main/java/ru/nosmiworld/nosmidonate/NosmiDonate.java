package ru.nosmiworld.nosmidonate;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NosmiDonate extends JavaPlugin implements Listener {
    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})|#([A-Fa-f0-9]{6})");
    private static final String GUI_DON = "§8» §6§lДонат-услуги NosmiWorld";
    private static final String GUI_CASES = "§8» §6§lКейсы сервера";
    private static final String GUI_TITLES = "§8» §6§lВыбор титула";

    private File dataFile;
    private FileConfiguration dataConfig;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadData();
        Bukkit.getPluginManager().registerEvents(this, this);

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new NosmiDonateExpansion().register();
            new NosmiTitlesExpansion().register();
        }
    }

    @Override
    public void onDisable() {
        saveData();
    }

    public long getNosmiki(String playerName) {
        return dataConfig.getLong("players." + playerName.toLowerCase() + ".nosmiki", 0L);
    }

    public void setNosmiki(String playerName, long amount) {
        dataConfig.set("players." + playerName.toLowerCase() + ".nosmiki", Math.max(0L, amount));
        saveData();
    }

    public int getKeys(String playerName, String caseId) {
        return dataConfig.getInt("players." + playerName.toLowerCase() + ".keys." + caseId, 0);
    }

    public void setKeys(String playerName, String caseId, int amount) {
        dataConfig.set("players." + playerName.toLowerCase() + ".keys." + caseId, Math.max(0, amount));
        saveData();
    }

    public String getActiveTitle(String playerName) {
        String titleId = dataConfig.getString("players." + playerName.toLowerCase() + ".active-title", "");
        if (titleId == null || titleId.isEmpty()) return "";
        return color(getConfig().getString("titles." + titleId + ".display", ""));
    }
    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase();

        if (name.equals("don")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Только для игроков!");
                return true;
            }
            openDonateMenu((Player) sender);
            return true;
        }

        if (name.equals("titles")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Только для игроков!");
                return true;
            }
            openTitlesMenu((Player) sender);
            return true;
        }

        if (name.equals("nosmiki")) {
            if (args.length == 0) {
                if (!(sender instanceof Player)) return true;
                long bal = getNosmiki(sender.getName());
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-balance", "")
                        .replace("{amount}", formatNumber(bal))));
                return true;
            }
            if (args.length == 1) {
                long bal = getNosmiki(args[0]);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-balance-other", "")
                        .replace("{player}", args[0])
                        .replace("{amount}", formatNumber(bal))));
                return true;
            }
            if (!sender.hasPermission("nosmidonate.admin")) {
                sender.sendMessage(color(getConfig().getString("messages.no-perm", "&cНет прав.")));
                return true;
            }
            String action = args[0].toLowerCase();
            String target = args[1];

            if (action.equals("очистить") || action.equals("clear")) {
                setNosmiki(target, 0);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-clear", "")
                        .replace("{player}", target)));
                return true;
            }

            if (args.length < 3) {
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-usage", "")));
                return true;
            }

            long amount;
            try {
                amount = Long.parseLong(args[2]);
                if (amount <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                sender.sendMessage(color(getConfig().getString("messages.invalid-amount", "&cНеверное число.")));
                return true;
            }

            long current = getNosmiki(target);
            if (action.equals("дать") || action.equals("give")) {
                setNosmiki(target, current + amount);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-give", "")
                        .replace("{player}", target).replace("{amount}", formatNumber(amount))));
            } else if (action.equals("поставить") || action.equals("set")) {
                setNosmiki(target, amount);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-set", "")
                        .replace("{player}", target).replace("{amount}", formatNumber(amount))));
            } else if (action.equals("забрать") || action.equals("take")) {
                setNosmiki(target, current - amount);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-take", "")
                        .replace("{player}", target).replace("{amount}", formatNumber(amount))));
            } else {
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-usage", "")));
            }
            return true;
        }

        if (name.equals("case")) {
            if (args.length == 0) {
                if (!(sender instanceof Player)) return true;
                openCasesMenu((Player) sender);
                return true;
            }
            if (!sender.hasPermission("nosmidonate.admin")) {
                sender.sendMessage(color(getConfig().getString("messages.no-perm", "&cНет прав.")));
                return true;
            }
            if (args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                sender.sendMessage(color(getConfig().getString("messages.reloaded", "&aПерезагружено!")));
                return true;
            }
            if (args[0].equalsIgnoreCase("setblock") && sender instanceof Player) {
                Block b = ((Player) sender).getTargetBlockExact(5);
                if (b == null || b.getType() == Material.AIR) {
                    sender.sendMessage(color("&cПосмотрите на блок (сундук/маяк) в пределах 5 блоков!"));
                    return true;
                }
                Location loc = b.getLocation();
                dataConfig.set("case-block.world", loc.getWorld().getName());
                dataConfig.set("case-block.x", loc.getBlockX());
                dataConfig.set("case-block.y", loc.getBlockY());
                dataConfig.set("case-block.z", loc.getBlockZ());
                saveData();
                sender.sendMessage(color(getConfig().getString("messages.case-block-set", "&aБлок установлен!")));
                return true;
            }
            if (args[0].equalsIgnoreCase("give") && args.length >= 4) {
                String target = args[1];
                String caseId = args[2].toLowerCase();
                if (!getConfig().isConfigurationSection("cases." + caseId)) {
                    sender.sendMessage(color("&cДоступные кейсы: free, superdk, nosmiki"));
                    return true;
                }
                int count;
                try {
                    count = Integer.parseInt(args[3]);
                    if (count <= 0) throw new NumberFormatException();
                } catch (NumberFormatException e) {
                    sender.sendMessage(color(getConfig().getString("messages.invalid-amount", "&cНеверное число.")));
                    return true;
                }
                setKeys(target, caseId, getKeys(target, caseId) + count);
                String caseName = getConfig().getString("cases." + caseId + ".name", caseId);
                sender.sendMessage(color(getConfig().getString("messages.case-given", "")
                        .replace("{player}", target)
                        .replace("{amount}", String.valueOf(count))
                        .replace("{case}", caseName)));
                return true;
            }
            sender.sendMessage(color("&cИспользование: /case give <ник> <free|superdk|nosmiki> <кол-во> | /case setblock"));
            return true;
        }
        return false;
    }
    private void openDonateMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 45, GUI_DON);
        fillGlass(inv, Material.BLACK_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE);

        long bal = getNosmiki(p.getName());
        String site = getConfig().getString("site-url", "nosmiworld.ru");
        inv.setItem(4, makeItem(Material.SUNFLOWER, "&#FFD700&lВаш баланс: &#55FF55" + formatNumber(bal) + " ✪", Arrays.asList(
                "&7Курс донат-валюты: &#FFD7001₽ = 100 Носмиков",
                "&7Пополнить баланс: &#FF8C00" + site,
                "",
                "&eНажмите на привилегию ниже, чтобы купить за Носмики!"
        )));

        ConfigurationSection ranks = getConfig().getConfigurationSection("ranks");
        if (ranks != null) {
            for (String key : ranks.getKeys(false)) {
                String path = "ranks." + key;
                String prefix = getConfig().getString(path + ".prefix", key);
                int slot = getConfig().getInt(path + ".slot", 10);
                int rub = getConfig().getInt(path + ".rub-price", 10);
                long price = getConfig().getLong(path + ".nosmiki-price", 1000);
                Material mat = Material.matchMaterial(getConfig().getString(path + ".icon", "NETHER_STAR"));
                if (mat == null) mat = Material.NETHER_STAR;

                List<String> lore = new ArrayList<>();
                lore.add("&8&m────────────────────────");
                for (String line : getConfig().getStringList(path + ".lore")) {
                    lore.add(line);
                }
                lore.add("&8&m────────────────────────");
                lore.add("&7Цена на сайте: &#FFD700" + formatNumber(rub) + "₽");
                lore.add("&7Цена в Носмиках: &#55FF55" + formatNumber(price) + " ✪");
                lore.add("");
                lore.add(bal >= price ? "&#55FF55▶ Нажмите, чтобы купить!" : "&#FF5555✖ Недостаточно Носмиков");

                ItemStack item = makeItem(mat, prefix, lore);
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.setLocalizedName("rank:" + key);
                    item.setItemMeta(meta);
                }
                inv.setItem(slot, item);
            }
        }
        p.openInventory(inv);
    }

    private void openCasesMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, GUI_CASES);
        fillGlass(inv, Material.BLACK_STAINED_GLASS_PANE, Material.YELLOW_STAINED_GLASS_PANE);

        ConfigurationSection cases = getConfig().getConfigurationSection("cases");
        if (cases != null) {
            for (String caseId : cases.getKeys(false)) {
                String path = "cases." + caseId;
                String name = getConfig().getString(path + ".name", caseId);
                int slot = getConfig().getInt(path + ".slot", 13);
                int keys = getKeys(p.getName(), caseId);
                Material mat = Material.matchMaterial(getConfig().getString(path + ".icon", "CHEST"));
                if (mat == null) mat = Material.CHEST;

                List<String> lore = new ArrayList<>();
                lore.add("&7Ваши ключи: &#FFD700" + keys + " шт.");
                lore.add("");
                lore.add("&fВозможный дроп:");
                for (Map<?, ?> map : getConfig().getMapList(path + ".rewards")) {
                    String type = String.valueOf(map.get("type"));
                    String val = String.valueOf(map.get("value"));
                    int chance = Integer.parseInt(String.valueOf(map.get("chance")));
                    if (type.equals("RANK")) {
                        String pref = getConfig().getString("ranks." + val + ".prefix", val);
                        lore.add(" &8• " + pref + " &7(" + chance + "%)");
                    } else {
                        lore.add(" &8• &#FFD700" + formatNumber(Long.parseLong(val)) + " Носмиков &7(" + chance + "%)");
                    }
                }
                lore.add("");
                lore.add(keys > 0 ? "&#55FF55▶ Нажмите, чтобы открыть кейс!" : "&#FF5555✖ Нет ключей (купить на сайте)");

                ItemStack item = makeItem(mat, name, lore);
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.setLocalizedName("case:" + caseId);
                    item.setItemMeta(meta);
                }
                inv.setItem(slot, item);
            }
        }
        p.openInventory(inv);
    }

    private void openTitlesMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 36, GUI_TITLES);
        fillGlass(inv, Material.BLACK_STAINED_GLASS_PANE, Material.PURPLE_STAINED_GLASS_PANE);

        long bal = getNosmiki(p.getName());
        String active = dataConfig.getString("players." + p.getName().toLowerCase() + ".active-title", "");
        List<String> owned = dataConfig.getStringList("players." + p.getName().toLowerCase() + ".owned-titles");

        ConfigurationSection titles = getConfig().getConfigurationSection("titles");
        int slot = 10;
        if (titles != null) {
            for (String id : titles.getKeys(false)) {
                if (slot == 17) slot = 19;
                if (slot > 25) break;

                String display = getConfig().getString("titles." + id + ".display", id);
                long price = getConfig().getLong("titles." + id + ".price", 1000);
                boolean isOwned = owned.contains(id) || p.hasPermission("nosmititles.all");
                boolean isSelected = id.equals(active);

                List<String> lore = new ArrayList<>();
                lore.add("&7Вид в чате: " + display + " &f" + p.getName());
                lore.add("");
                if (isSelected) {
                    lore.add("&#55FF55✔ Установлен сейчас (нажмите, чтобы снять)");
                } else if (isOwned) {
                    lore.add("&#FFD700▶ Куплен! Нажмите, чтобы надеть");
                } else {
                    lore.add("&7Цена: &#55FF55" + formatNumber(price) + " ✪ &7(Ваш баланс: &#FFD700" + formatNumber(bal) + " ✪&7)");
                    lore.add(bal >= price ? "&#55FF55▶ Нажмите, чтобы купить!" : "&#FF5555✖ Недостаточно Носмиков");
                }

                ItemStack item = makeItem(isSelected ? Material.ENCHANTED_BOOK : Material.NAME_TAG, display, lore);
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.setLocalizedName("title:" + id);
                    item.setItemMeta(meta);
                }
                inv.setItem(slot++, item);
            }
        }
        p.openInventory(inv);
    }
    @EventHandler
    public void onInvClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        String title = e.getView().getTitle();
        if (!title.equals(GUI_DON) && !title.equals(GUI_CASES) && !title.equals(GUI_TITLES)) return;

        e.setCancelled(true);
        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        String tag = clicked.getItemMeta().getLocalizedName();
        if (tag == null || tag.isEmpty()) return;

        Player p = (Player) e.getWhoClicked();
        long bal = getNosmiki(p.getName());

        if (tag.startsWith("rank:")) {
            String rankKey = tag.substring(5);
            long price = getConfig().getLong("ranks." + rankKey + ".nosmiki-price", 999999);
            String prefix = getConfig().getString("ranks." + rankKey + ".prefix", rankKey);

            if (bal < price) {
                p.sendMessage(color(getConfig().getString("messages.not-enough-nosmiki", "")
                        .replace("{price}", formatNumber(price))
                        .replace("{site}", getConfig().getString("site-url", ""))));
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }

            setNosmiki(p.getName(), bal - price);
            int weight = getConfig().getInt("ranks." + rankKey + ".weight", 0);
            dataConfig.set("players." + p.getName().toLowerCase() + ".weight", weight);
            saveData();

            String cmd = getConfig().getString("give-rank-command", "rp setrank {player} {rank}")
                    .replace("{player}", p.getName())
                    .replace("{rank}", rankKey);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);

            p.closeInventory();
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            broadcastMultiline(getConfig().getString("messages.rank-bought", "")
                    .replace("{player}", p.getName())
                    .replace("{prefix}", prefix));
            return;
        }

        if (tag.startsWith("case:")) {
            String caseId = tag.substring(5);
            int keys = getKeys(p.getName(), caseId);
            if (keys <= 0) {
                p.sendMessage(color(getConfig().getString("messages.case-no-keys", "")
                        .replace("{case}", getConfig().getString("cases." + caseId + ".name", caseId))));
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }

            setKeys(p.getName(), caseId, keys - 1);
            p.closeInventory();
            rollCase(p, caseId);
            return;
        }

        if (tag.startsWith("title:")) {
            String titleId = tag.substring(6);
            String pPath = "players." + p.getName().toLowerCase();
            List<String> owned = dataConfig.getStringList(pPath + ".owned-titles");
            String active = dataConfig.getString(pPath + ".active-title", "");
            String display = getConfig().getString("titles." + titleId + ".display", titleId);

            if (titleId.equals(active)) {
                dataConfig.set(pPath + ".active-title", "");
                saveData();
                p.sendMessage(color(getConfig().getString("messages.title-cleared", "")));
                openTitlesMenu(p);
                return;
            }

            if (owned.contains(titleId) || p.hasPermission("nosmititles.all")) {
                dataConfig.set(pPath + ".active-title", titleId);
                saveData();
                p.sendMessage(color(getConfig().getString("messages.title-selected", "").replace("{title}", display)));
                openTitlesMenu(p);
                return;
            }

            long price = getConfig().getLong("titles." + titleId + ".price", 1000);
            if (bal < price) {
                p.sendMessage(color(getConfig().getString("messages.not-enough-nosmiki", "")
                        .replace("{price}", formatNumber(price))
                        .replace("{site}", getConfig().getString("site-url", ""))));
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }

            setNosmiki(p.getName(), bal - price);
            owned.add(titleId);
            dataConfig.set(pPath + ".owned-titles", owned);
            dataConfig.set(pPath + ".active-title", titleId);
            saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            p.sendMessage(color(getConfig().getString("messages.title-bought", "").replace("{title}", display)));
            openTitlesMenu(p);
        }
    }
    private void rollCase(Player p, String caseId) {
        List<Map<?, ?>> rewards = getConfig().getMapList("cases." + caseId + ".rewards");
        int totalWeight = 0;
        for (Map<?, ?> m : rewards) {
            totalWeight += Integer.parseInt(String.valueOf(m.get("chance")));
        }

        int rnd = ThreadLocalRandom.current().nextInt(totalWeight);
        int cur = 0;
        Map<?, ?> won = rewards.get(0);
        for (Map<?, ?> m : rewards) {
            cur += Integer.parseInt(String.valueOf(m.get("chance")));
            if (rnd < cur) {
                won = m;
                break;
            }
        }

        String caseName = getConfig().getString("cases." + caseId + ".name", caseId);
        String type = String.valueOf(won.get("type"));
        String val = String.valueOf(won.get("value"));
        String rewardDisplay;

        if (type.equals("RANK")) {
            rewardDisplay = getConfig().getString("ranks." + val + ".prefix", val);
            int wonWeight = getConfig().getInt("ranks." + val + ".weight", 0);
            int curWeight = dataConfig.getInt("players." + p.getName().toLowerCase() + ".weight", 0);

            if (curWeight >= wonWeight) {
                long comp = won.containsKey("comp") ? Long.parseLong(String.valueOf(won.get("comp"))) : 500L;
                setNosmiki(p.getName(), getNosmiki(p.getName()) + comp);
                p.sendMessage(color(getConfig().getString("messages.case-duplicate", "")
                        .replace("{comp}", formatNumber(comp))));
            } else {
                dataConfig.set("players." + p.getName().toLowerCase() + ".weight", wonWeight);
                saveData();
                String cmd = getConfig().getString("give-rank-command", "rp setrank {player} {rank}")
                        .replace("{player}", p.getName())
                        .replace("{rank}", val);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            }
        } else {
            long amount = Long.parseLong(val);
            setNosmiki(p.getName(), getNosmiki(p.getName()) + amount);
            rewardDisplay = "&#FFD700" + formatNumber(amount) + " Носмиков ✪";
        }

        p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1f);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 40);
        broadcastMultiline(getConfig().getString("messages.case-win", "")
                .replace("{case}", caseName)
                .replace("{player}", p.getName())
                .replace("{reward}", rewardDisplay));
    }

    @EventHandler
    public void onBlockInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        if (!dataConfig.contains("case-block.world")) return;

        Block b = e.getClickedBlock();
        String w = dataConfig.getString("case-block.world", "");
        int x = dataConfig.getInt("case-block.x");
        int y = dataConfig.getInt("case-block.y");
        int z = dataConfig.getInt("case-block.z");

        if (b.getWorld().getName().equals(w) && b.getX() == x && b.getY() == y && b.getZ() == z) {
            e.setCancelled(true);
            openCasesMenu(e.getPlayer());
        }
    }

    private void fillGlass(Inventory inv, Material filler, Material border) {
        ItemStack f = makeItem(filler, " ", Collections.emptyList());
        ItemStack b = makeItem(border, " ", Collections.emptyList());
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) inv.setItem(i, b);
            else inv.setItem(i, f);
        }
    }

    private ItemStack makeItem(Material mat, String name, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color(name));
            List<String> colored = new ArrayList<>();
            for (String s : lore) colored.add(color(s));
            meta.setLore(colored);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void broadcastMultiline(String text) {
        if (text == null || text.isEmpty()) return;
        for (String line : text.split("\n")) {
            String c = color(line);
            for (Player online : Bukkit.getOnlinePlayers()) online.sendMessage(c);
        }
    }

    private String formatNumber(long value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator('.');
        return new DecimalFormat("#,##0", symbols).format(value);
    }

    private void loadData() {
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                getDataFolder().mkdirs();
                dataFile.createNewFile();
            } catch (IOException ignored) {}
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void saveData() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException ignored) {}
    }

    private String color(String text) {
        if (text == null || text.isEmpty()) return "";
        Matcher m = HEX.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String hex = m.group(1) != null ? m.group(1) : m.group(2);
            m.appendReplacement(sb, ChatColor.of("#" + hex).toString());
        }
        m.appendTail(sb);
        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }

    private class NosmiDonateExpansion extends PlaceholderExpansion {
        @Override public String getIdentifier() { return "nosmidonate"; }
        @Override public String getAuthor() { return "NosmiWorld"; }
        @Override public String getVersion() { return "1.0"; }
        @Override public boolean persist() { return true; }

        @Override
        public String onPlaceholderRequest(Player p, String params) {
            if (p == null) return "0";
            if (params.equalsIgnoreCase("nosmiki")) return String.valueOf(getNosmiki(p.getName()));
            if (params.equalsIgnoreCase("nosmiki_formatted")) return formatNumber(getNosmiki(p.getName()));
            return null;
        }
    }

    private class NosmiTitlesExpansion extends PlaceholderExpansion {
        @Override public String getIdentifier() { return "nosmititles"; }
        @Override public String getAuthor() { return "NosmiWorld"; }
        @Override public String getVersion() { return "1.0"; }
        @Override public boolean persist() { return true; }

        @Override
        public String onPlaceholderRequest(Player p, String params) {
            if (p == null) return "";
            if (params.equalsIgnoreCase("title")) return getActiveTitle(p.getName());
            return null;
        }
    }
}
