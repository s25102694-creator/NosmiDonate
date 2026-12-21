package ru.nosmiworld.nosmidonate;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class NosmiDonate extends JavaPlugin implements Listener, TabCompleter {

    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})|#([A-Fa-f0-9]{6})");
    private static final String GUI_DON = "§8» §6§lДонат-услуги NosmiWorld";
    private static final String GUI_CASES = "§8» §6§lКейсы сервера";
    private static final String GUI_TITLES = "§8» §6§lВыбор титула";

    private NamespacedKey actionKey;
    private File dataFile;
    private FileConfiguration dataConfig;
    private boolean caseOpening = false;

    @Override
    public void onEnable() {
        actionKey = new NamespacedKey(this, "gui_action");
        saveDefaultConfig();
        loadData();

        Bukkit.getPluginManager().registerEvents(this, this);

        for (String cmdName : Arrays.asList("nosmiki", "case", "titles", "don", "cases")) {
            if (getCommand(cmdName) != null) {
                getCommand(cmdName).setTabCompleter(this);
            }
        }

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
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        String name = cmd.getName().toLowerCase();
        List<String> list = new ArrayList<>();

        if (name.equals("nosmiki")) {
            if (args.length == 1) {
                if (sender.hasPermission("nosmidonate.admin")) {
                    list.addAll(Arrays.asList("give", "set", "take", "clear", "дать", "поставить", "забрать", "очистить"));
                }
                for (Player p : Bukkit.getOnlinePlayers()) list.add(p.getName());
            } else if (args.length == 2 && sender.hasPermission("nosmidonate.admin")) {
                for (Player p : Bukkit.getOnlinePlayers()) list.add(p.getName());
            } else if (args.length == 3 && sender.hasPermission("nosmidonate.admin")) {
                if (!args[0].equalsIgnoreCase("clear") && !args[0].equalsIgnoreCase("очистить")) {
                    list.addAll(Arrays.asList("100", "500", "1000", "5000"));
                }
            }
        } else if (name.equals("case")) {
            if (args.length == 1 && sender.hasPermission("nosmidonate.admin")) {
                list.addAll(Arrays.asList("give", "setblock", "reload"));
            } else if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission("nosmidonate.admin")) {
                for (Player p : Bukkit.getOnlinePlayers()) list.add(p.getName());
            } else if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission("nosmidonate.admin")) {
                ConfigurationSection cases = getConfig().getConfigurationSection("cases");
                if (cases != null) list.addAll(cases.getKeys(false));
            } else if (args.length == 4 && args[0].equalsIgnoreCase("give") && sender.hasPermission("nosmidonate.admin")) {
                list.addAll(Arrays.asList("1", "3", "5", "10"));
            }
        } else if (name.equals("titles")) {
            if (args.length == 1 && sender.hasPermission("nosmidonate.admin")) {
                list.addAll(Arrays.asList("create", "delete"));
            } else if (args.length == 2 && sender.hasPermission("nosmidonate.admin")) {
                if (args[0].equalsIgnoreCase("delete")) {
                    ConfigurationSection titles = getConfig().getConfigurationSection("titles");
                    if (titles != null) list.addAll(titles.getKeys(false));
                } else if (args[0].equalsIgnoreCase("create")) {
                    list.add("<id>");
                }
            } else if (args.length == 3 && args[0].equalsIgnoreCase("create") && sender.hasPermission("nosmidonate.admin")) {
                list.addAll(Arrays.asList("500", "1000", "2500", "5000"));
            } else if (args.length == 4 && args[0].equalsIgnoreCase("create") && sender.hasPermission("nosmidonate.admin")) {
                list.add("&#FFD700[Титул]");
            }
        }

        String current = args[args.length - 1].toLowerCase();
        return list.stream()
                .filter(s -> s.toLowerCase().startsWith(current))
                .collect(Collectors.toList());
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

        if (name.equals("cases")) {
            sendCasesInfo(sender);
            return true;
        }

        if (name.equals("titles")) {
            if (args.length >= 1 && sender.hasPermission("nosmidonate.admin")) {
                if (args[0].equalsIgnoreCase("create")) {
                    if (args.length < 4) {
                        sender.sendMessage(color("&cИспользование: /titles create <id> <цена> <титул>"));
                        return true;
                    }
                    String id = args[1].toLowerCase().replaceAll("[^a-z0-9_-]", "");
                    if (id.isEmpty()) {
                        sender.sendMessage(color("&cID титула должен содержать латинские буквы или цифры!"));
                        return true;
                    }
                    long price;
                    try {
                        price = Long.parseLong(args[2]);
                        if (price < 0) throw new NumberFormatException();
                    } catch (NumberFormatException e) {
                        sender.sendMessage(color(getConfig().getString("messages.invalid-amount", "&cНеверная цена.")));
                        return true;
                    }
                    String display = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                    getConfig().set("titles." + id + ".display", display);
                    getConfig().set("titles." + id + ".price", price);
                    saveConfig();
                    reloadConfig();
                    sender.sendMessage(color(getConfig().getString("messages.title-created", "&aТитул &f{id} &7({title}&7) &aсоздан за &e{price} ✪")
                            .replace("{id}", id)
                            .replace("{title}", display)
                            .replace("{price}", formatNumber(price))));
                    return true;
                }
                if (args[0].equalsIgnoreCase("delete")) {
                    if (args.length < 2) {
                        sender.sendMessage(color("&cИспользование: /titles delete <id>"));
                        return true;
                    }
                    String id = args[1].toLowerCase();
                    if (!getConfig().isConfigurationSection("titles." + id)) {
                        sender.sendMessage(color("&cТитул с ID &e" + id + " &cне найден!"));
                        return true;
                    }
                    getConfig().set("titles." + id, null);
                    saveConfig();
                    reloadConfig();
                    sender.sendMessage(color(getConfig().getString("messages.title-deleted", "&cТитул &f{id} &cудалён.")
                            .replace("{id}", id)));
                    return true;
                }
                sender.sendMessage(color("&cИспользование: /titles create <id> <цена> <титул> | /titles delete <id>"));
                return true;
            }
            if (!(sender instanceof Player)) return true;
            openTitlesMenu((Player) sender);
            return true;
        }
        if (name.equals("nosmiki")) {
            if (args.length == 0) {
                if (!(sender instanceof Player)) return true;
                long bal = getNosmiki(sender.getName());
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-balance", "&7Ваш баланс: &#FFD700{amount} ✪")
                        .replace("{amount}", formatNumber(bal))));
                return true;
            }
            if (args.length == 1) {
                long bal = getNosmiki(args[0]);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-balance-other", "&7Баланс игрока &e{player}&7: &#FFD700{amount} ✪")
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
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-clear", "&aБаланс игрока &e{player} &aочищен.").replace("{player}", target)));
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-usage", "&cИспользование: /nosmiki <give|set|take|clear> <игрок> [кол-во]")));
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
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-give", "&aВыдано &e{amount} ✪ &aигроку &e{player}")
                        .replace("{player}", target).replace("{amount}", formatNumber(amount))));
            } else if (action.equals("поставить") || action.equals("set")) {
                setNosmiki(target, amount);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-set", "&aУстановлено &e{amount} ✪ &aигроку &e{player}")
                        .replace("{player}", target).replace("{amount}", formatNumber(amount))));
            } else if (action.equals("забрать") || action.equals("take")) {
                setNosmiki(target, current - amount);
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-take", "&aСнято &e{amount} ✪ &aу игрока &e{player}")
                        .replace("{player}", target).replace("{amount}", formatNumber(amount))));
            } else {
                sender.sendMessage(color(getConfig().getString("messages.nosmiki-usage", "&cИспользование: /nosmiki <give|set|take|clear> <игрок> [кол-во]")));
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
                loadData();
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
                String serialized = serializeLocation(loc);
                List<String> blocks = new ArrayList<>(dataConfig.getStringList("case-blocks"));

                if (blocks.contains(serialized)) {
                    blocks.remove(serialized);
                    dataConfig.set("case-blocks", blocks);
                    saveData();
                    sender.sendMessage(color("&eБлок кейсов удалён! Всего блоков: &f" + blocks.size()));
                } else {
                    blocks.add(serialized);
                    dataConfig.set("case-blocks", blocks);
                    saveData();
                    sender.sendMessage(color(getConfig().getString("messages.case-block-set", "&aБлок кейсов добавлен!") + " &7(Всего: " + blocks.size() + ")"));
                }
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
                sender.sendMessage(color(getConfig().getString("messages.case-given", "&aВыдано &e{amount} &aключей от {case} &aигроку &e{player}")
                        .replace("{player}", target)
                        .replace("{amount}", String.valueOf(count))
                        .replace("{case}", caseName)));
                return true;
            }
            sender.sendMessage(color("&cИспользование: /case give <ник> <кейс> <кол-во> | /case setblock | /case reload"));
            return true;
        }
        return false;
    }

    private void sendCasesInfo(CommandSender sender) {
        String site = getConfig().getString("site-url", "nosmiworld.easydonate.ru");
        sender.sendMessage(color("&8&m────────────────────────────────────────"));
        sender.sendMessage(color("&#FFD700&lИнформация о кейсах сервера NosmiWorld"));
        sender.sendMessage(color("&7Открыть кейсы можно на спавне (ПКМ по сундуку кейсов) или командой &#FF8C00/case"));
        sender.sendMessage(color("&7Приобрести ключи можно на сайте: &#FF8C00" + site));
        sender.sendMessage("");

        ConfigurationSection cases = getConfig().getConfigurationSection("cases");
        if (cases != null) {
            for (String caseId : cases.getKeys(false)) {
                String path = "cases." + caseId;
                String name = getConfig().getString(path + ".name", caseId);
                sender.sendMessage(color(" &6▸ " + name));
                for (Map<?, ?> map : getConfig().getMapList(path + ".rewards")) {
                    String type = String.valueOf(map.get("type"));
                    String val = String.valueOf(map.get("value"));
                    int chance = Integer.parseInt(String.valueOf(map.get("chance")));
                    if (type.equals("RANK")) {
                        String pref = getConfig().getString("ranks." + val + ".prefix", val);
                        sender.sendMessage(color("    &8• " + pref + " &7— шанс &f" + chance + "%"));
                    } else {
                        sender.sendMessage(color("    &8• &#FFD700" + formatNumber(Long.parseLong(val)) + " Носмиков &7— шанс &f" + chance + "%"));
                    }
                }
            }
        }
        sender.sendMessage(color("&8&m────────────────────────────────────────"));
    }

    private void openDonateMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 45, GUI_DON);
        fillGlass(inv, Material.BLACK_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE);
        String site = getConfig().getString("site-url", "nosmiworld.ru");
        inv.setItem(4, makeItem(Material.BOOK, "&#FFD700&lИнформация о покупке доната", Arrays.asList(
                "&7Привилегии покупаются только на нашем сайте!",
                "&7Официальный сайт: &#FF8C00" + site,
                "",
                "&eНажмите на привилегию ниже, чтобы узнать подробности."
        ), null));
        ConfigurationSection ranks = getConfig().getConfigurationSection("ranks");
        if (ranks != null) {
            for (String key : ranks.getKeys(false)) {
                String path = "ranks." + key;
                String prefix = getConfig().getString(path + ".prefix", key);
                int slot = getConfig().getInt(path + ".slot", 10);
                int rub = getConfig().getInt(path + ".rub-price", 10);
                Material mat = Material.matchMaterial(getConfig().getString(path + ".icon", "NETHER_STAR"));
                if (mat == null) mat = Material.NETHER_STAR;
                List<String> lore = new ArrayList<>();
                lore.add("&8&m────────────────────────");
                lore.addAll(getConfig().getStringList(path + ".lore"));
                lore.add("&8&m────────────────────────");
                lore.add("&7Стоимость: &#FFD700&l" + formatNumber(rub) + "₽");
                lore.add("&7Сайт: &#FF8C00" + site);
                lore.add("");
                lore.add("&#55FF55▶ Нажмите, чтобы получить ссылку в чат");
                inv.setItem(slot, makeItem(mat, prefix, lore, "rank:" + key));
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
                lore.add(keys > 0 ? "&#55FF55▶ Нажмите, чтобы открыть кейс!" : "&#FF5555✖ Нет ключей");
                inv.setItem(slot, makeItem(mat, name, lore, "case:" + caseId));
            }
        }
        p.openInventory(inv);
    }

    private void openTitlesMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 36, GUI_TITLES);
        fillGlass(inv, Material.BLACK_STAINED_GLASS_PANE, Material.PURPLE_STAINED_GLASS_PANE);
        long bal = getNosmiki(p.getName());
        String pPath = "players." + p.getName().toLowerCase();
        String active = dataConfig.getString(pPath + ".active-title", "");
        List<String> owned = dataConfig.getStringList(pPath + ".owned-titles");
        ConfigurationSection titles = getConfig().getConfigurationSection("titles");
        int slot = 10;
        if (titles != null) {
            for (String id : titles.getKeys(false)) {
                if (slot == 17) slot = 19;
                if (slot > 25) break;
                String display = getConfig().getString("titles." + id + ".display", id);
                long price = getConfig().getLong("titles." + id + ".price", 1000);
                boolean isOwned = owned.contains(id);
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
                inv.setItem(slot++, makeItem(isSelected ? Material.ENCHANTED_BOOK : Material.NAME_TAG, display, lore, "title:" + id));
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

        ItemMeta meta = clicked.getItemMeta();
        String tag = meta.getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
        if (tag == null || tag.isEmpty()) return;

        Player p = (Player) e.getWhoClicked();
        long bal = getNosmiki(p.getName());

        if (tag.startsWith("rank:")) {
            String rankKey = tag.substring(5);
            int rub = getConfig().getInt("ranks." + rankKey + ".rub-price", 10);
            String prefix = getConfig().getString("ranks." + rankKey + ".prefix", rankKey);
            p.closeInventory();
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
            p.sendMessage(color(getConfig().getString("messages.don-click", "&7Покупка {prefix} &7за &e{rub}₽ &7на сайте: &6{site}")
                    .replace("{prefix}", prefix)
                    .replace("{rub}", formatNumber(rub))
                    .replace("{site}", getConfig().getString("site-url", ""))));
            return;
        }

        if (tag.startsWith("case:")) {
            String caseId = tag.substring(5);
            if (caseOpening) {
                p.sendMessage(color(getConfig().getString("messages.case-busy", "&cКейс занят! Подождите окончания открытия.")));
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }
            int keys = getKeys(p.getName(), caseId);
            if (keys <= 0) {
                p.sendMessage(color(getConfig().getString("messages.case-no-keys", "&cУ вас нет ключей от кейса {case}&c!")
                        .replace("{case}", getConfig().getString("cases." + caseId + ".name", caseId))));
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }
            setKeys(p.getName(), caseId, keys - 1);
            p.closeInventory();
            startCaseAnimation(p, caseId);
            return;
        }

        if (tag.startsWith("title:")) {
            String titleId = tag.substring(6);
            String pPath = "players." + p.getName().toLowerCase();
            List<String> owned = new ArrayList<>(dataConfig.getStringList(pPath + ".owned-titles"));
            String active = dataConfig.getString(pPath + ".active-title", "");
            String display = getConfig().getString("titles." + titleId + ".display", titleId);

            if (titleId.equals(active)) {
                dataConfig.set(pPath + ".active-title", "");
                saveData();
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f);
                p.sendMessage(color(getConfig().getString("messages.title-cleared", "&eВы сняли активный титул.")));
                openTitlesMenu(p);
                return;
            }

            if (owned.contains(titleId)) {
                dataConfig.set(pPath + ".active-title", titleId);
                saveData();
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
                p.sendMessage(color(getConfig().getString("messages.title-selected", "&aВы установили титул: {title}").replace("{title}", display)));
                openTitlesMenu(p);
                return;
            }

            long price = getConfig().getLong("titles." + titleId + ".price", 1000);
            if (bal < price) {
                p.sendMessage(color(getConfig().getString("messages.not-enough-nosmiki", "&cНедостаточно Носмиков! Нужно: &e{price} ✪")
                        .replace("{price}", formatNumber(price))));
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }

            setNosmiki(p.getName(), bal - price);
            owned.add(titleId);
            dataConfig.set(pPath + ".owned-titles", owned);
            dataConfig.set(pPath + ".active-title", titleId);
            saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            p.sendMessage(color(getConfig().getString("messages.title-bought", "&aВы купили и надели титул: {title}").replace("{title}", display)));
            openTitlesMenu(p);
        }
    }

    private void startCaseAnimation(Player p, String caseId) {
        List<Map<?, ?>> rewards = getConfig().getMapList("cases." + caseId + ".rewards");
        if (rewards.isEmpty()) return;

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

        Location baseLoc = getNearestCaseBlock(p.getLocation());
        if (baseLoc == null) baseLoc = p.getLocation().getBlock().getLocation();
        final Location center = baseLoc.clone().add(0.5, 1.2, 0.5);
        final Map<?, ?> finalWon = won;
        caseOpening = true;

        ArmorStand holo = (ArmorStand) center.getWorld().spawnEntity(center, EntityType.ARMOR_STAND);
        holo.setVisible(false);
        holo.setGravity(false);
        holo.setMarker(true);
        holo.setCustomNameVisible(true);
        holo.setCustomName(color("&#FFD700&lОткрытие кейса..."));

        new BukkitRunnable() {
            int tick = 0;
            Item floatingItem = null;

            @Override
            public void run() {
                if (tick >= 50) {
                    if (floatingItem != null && !floatingItem.isDead()) floatingItem.remove();
                    String wonLabel = getRewardLabel(finalWon);
                    holo.setCustomName(color(wonLabel));
                    center.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, center, 60, 0.4, 0.4, 0.4, 0.2);
                    center.getWorld().spawnParticle(Particle.FIREWORK, center, 30, 0.3, 0.3, 0.3, 0.1);
                    center.getWorld().playSound(center, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.2f, 1f);
                    center.getWorld().playSound(center, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
                    giveCaseReward(p, caseId, finalWon);
                    Bukkit.getScheduler().runTaskLater(NosmiDonate.this, () -> {
                        if (!holo.isDead()) holo.remove();
                        caseOpening = false;
                    }, 40L);
                    cancel();
                    return;
                }
                double angle = tick * 0.35;
                Location pLoc1 = center.clone().add(Math.cos(angle) * 0.9, Math.sin(tick * 0.1) * 0.2, Math.sin(angle) * 0.9);
                Location pLoc2 = center.clone().add(-Math.cos(angle) * 0.9, Math.sin(tick * 0.1) * 0.2, -Math.sin(angle) * 0.9);
                center.getWorld().spawnParticle(Particle.FLAME, pLoc1, 1, 0, 0, 0, 0);
                center.getWorld().spawnParticle(Particle.END_ROD, pLoc2, 1, 0, 0, 0, 0);

                if (tick % 4 == 0) {
                    Map<?, ?> randomPreview = rewards.get(ThreadLocalRandom.current().nextInt(rewards.size()));
                    holo.setCustomName(color(getRewardLabel(randomPreview)));
                    center.getWorld().playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 0.8f + (tick * 0.02f));
                    if (floatingItem != null && !floatingItem.isDead()) floatingItem.remove();
                    Material m = Material.matchMaterial(String.valueOf(randomPreview.get("icon")));
                    if (m == null) m = Material.NETHER_STAR;
                    floatingItem = center.getWorld().dropItem(center.clone().add(0, 0.3, 0), new ItemStack(m));
                    floatingItem.setPickupDelay(Integer.MAX_VALUE);
                    floatingItem.setGravity(false);
                    floatingItem.setVelocity(new Vector(0, 0, 0));
                }
                tick += 2;
            }
        }.runTaskTimer(this, 0L, 2L);
    }


    private String getRewardLabel(Map<?, ?> map) {
        String type = String.valueOf(map.get("type"));
        String val = String.valueOf(map.get("value"));
        if (type.equals("RANK")) {
            return getConfig().getString("ranks." + val + ".prefix", val);
        }
        return "&#FFD700" + formatNumber(Long.parseLong(val)) + " Носмиков ✪";
    }

    private void giveCaseReward(Player p, String caseId, Map<?, ?> won) {
        String caseName = getConfig().getString("cases." + caseId + ".name", caseId);
        String type = String.valueOf(won.get("type"));
        String val = String.valueOf(won.get("value"));
        String rewardDisplay = getRewardLabel(won);

        if (type.equals("RANK")) {
            int wonWeight = getConfig().getInt("ranks." + val + ".weight", 0);
            int curWeight = dataConfig.getInt("players." + p.getName().toLowerCase() + ".weight", 0);
            if (curWeight >= wonWeight) {
                long comp = won.containsKey("comp") ? Long.parseLong(String.valueOf(won.get("comp"))) : 500L;
                setNosmiki(p.getName(), getNosmiki(p.getName()) + comp);
                p.sendMessage(color(getConfig().getString("messages.case-duplicate", "&eУ вас уже есть эта привилегия! Компенсация: &6{comp} ✪")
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
        }
        broadcastMultiline(getConfig().getString("messages.case-win", "")
                .replace("{case}", caseName)
                .replace("{player}", p.getName())
                .replace("{reward}", rewardDisplay));
    }

    private String serializeLocation(Location loc) {
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    private Location deserializeLocation(String str) {
        String[] parts = str.split(":");
        if (parts.length != 4) return null;
        World w = Bukkit.getWorld(parts[0]);
        if (w == null) return null;
        try {
            return new Location(w, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Location getNearestCaseBlock(Location origin) {
        List<String> list = dataConfig.getStringList("case-blocks");
        Location nearest = null;
        double minDist = Double.MAX_VALUE;
        for (String s : list) {
            Location loc = deserializeLocation(s);
            if (loc != null && loc.getWorld().equals(origin.getWorld())) {
                double dist = loc.distanceSquared(origin);
                if (dist < minDist) {
                    minDist = dist;
                    nearest = loc;
                }
            }
        }
        return nearest;
    }

    @EventHandler
    public void onBlockInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;

        Block b = e.getClickedBlock();
        String clickedStr = serializeLocation(b.getLocation());
        List<String> blocks = dataConfig.getStringList("case-blocks");

        if (blocks.contains(clickedStr)) {
            e.setCancelled(true);
            openCasesMenu(e.getPlayer());
        }
    }

    private void fillGlass(Inventory inv, Material filler, Material border) {
        ItemStack f = makeItem(filler, " ", Collections.emptyList(), null);
        ItemStack b = makeItem(border, " ", Collections.emptyList(), null);
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) inv.setItem(i, b);
            else inv.setItem(i, f);
        }
    }

    private ItemStack makeItem(Material mat, String name, List<String> lore, String actionTag) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color(name));
            List<String> colored = new ArrayList<>();
            for (String s : lore) colored.add(color(s));
            meta.setLore(colored);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            if (actionTag != null && !actionTag.isEmpty()) {
                meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, actionTag);
            }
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
