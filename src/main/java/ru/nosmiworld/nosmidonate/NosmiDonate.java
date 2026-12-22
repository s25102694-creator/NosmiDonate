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

        for (String cmdName : Arrays.asList("nosmiki", "case", "titles", "don", "cases", "nosmipay")) {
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

        if (name.equals("nosmipay")) {
            if (args.length == 1 && (sender.hasPermission("nosmidonate.pay") || sender.hasPermission("nosmidonate.admin"))) {
                for (Player p : Bukkit.getOnlinePlayers()) list.add(p.getName());
            } else if (args.length == 2 && (sender.hasPermission("nosmidonate.pay") || sender.hasPermission("nosmidonate.admin"))) {
                list.addAll(Arrays.asList("10", "50", "100", "500", "1000"));
            }
        } else if (name.equals("nosmiki")) {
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
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Только для игроков!");
                return true;
            }
            openDonMenu(p);
            return true;
        }

        if (name.equals("nosmipay")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Только для игроков!");
                return true;
            }
            if (!p.hasPermission("nosmidonate.pay") && !p.hasPermission("nosmidonate.admin")) {
                p.sendMessage(color("&cПеревод носмиков доступен только от привилегии &f\uE00A &cи выше!"));
                return true;
            }
            if (args.length < 2) {
                p.sendMessage(color("&#FFB700Использование: &f/nosmipay <ник> <количество>"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                p.sendMessage(color("&cИгрок &f" + args[0] + " &cдолжен быть в сети!"));
                return true;
            }
            if (target.getUniqueId().equals(p.getUniqueId())) {
                p.sendMessage(color("&cНельзя перевести носмики самому себе!"));
                return true;
            }
            long amount;
            try {
                amount = Long.parseLong(args[1]);
                if (amount <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                p.sendMessage(color("&cУкажите корректное количество носмиков!"));
                return true;
            }
            long senderBal = getNosmiki(p.getName());
            if (senderBal < amount) {
                p.sendMessage(color("&cНедостаточно носмиков! Ваш баланс: &#FFD700" + formatNumber(senderBal) + " ✪"));
                return true;
            }
            setNosmiki(p.getName(), senderBal - amount);
            setNosmiki(target.getName(), getNosmiki(target.getName()) + amount);

            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);

            p.sendMessage(color("&#55FF55✔ Вы перевели &#FFD700" + formatNumber(amount) + " ✪ &aигроку &f" + target.getName() + "&a!"));
            target.sendMessage(color("&#FFB700[NosmiWorld] &fИгрок &#55FF55" + p.getName() + " &fперевёл вам &#FFD700" + formatNumber(amount) + " ✪&f!"));
            return true;
        }

        if (name.equals("cases")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Только для игроков!");
                return true;
            }
            openCasesMenu(p);
            return true;
        }

        if (name.equals("titles")) {
            if (args.length == 0) {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("Только для игроков!");
                    return true;
                }
                openTitlesMenu(p);
                return true;
            }
            if (!sender.hasPermission("nosmidonate.admin")) {
                sender.sendMessage(msg("no-perm"));
                return true;
            }
            if (args[0].equalsIgnoreCase("create") && args.length >= 4) {
                String id = args[1].toLowerCase();
                long price;
                try {
                    price = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(msg("invalid-amount"));
                    return true;
                }
                String titleText = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                getConfig().set("titles." + id + ".display", titleText);
                getConfig().set("titles." + id + ".price", price);
                saveConfig();
                sender.sendMessage(msg("title-created")
                        .replace("{id}", id)
                        .replace("{title}", color(titleText))
                        .replace("{price}", formatNumber(price)));
                return true;
            }
            if (args[0].equalsIgnoreCase("delete") && args.length >= 2) {
                String id = args[1].toLowerCase();
                getConfig().set("titles." + id, null);
                saveConfig();
                sender.sendMessage(msg("title-deleted").replace("{id}", id));
                return true;
            }
            return true;
        }

        if (name.equals("nosmiki")) {
            if (args.length == 0) {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("Укажите ник игрока!");
                    return true;
                }
                sender.sendMessage(msg("nosmiki-balance").replace("{amount}", formatNumber(getNosmiki(p.getName()))));
                return true;
            }
            if (args.length == 1) {
                sender.sendMessage(msg("nosmiki-balance-other")
                        .replace("{player}", args[0])
                        .replace("{amount}", formatNumber(getNosmiki(args[0]))));
                return true;
            }
            if (!sender.hasPermission("nosmidonate.admin")) {
                sender.sendMessage(msg("no-perm"));
                return true;
            }
            String action = args[0].toLowerCase();
            String targetName = args[1];

            if (action.equals("clear") || action.equals("очистить")) {
                setNosmiki(targetName, 0L);
                sender.sendMessage(msg("nosmiki-clear").replace("{player}", targetName));
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(msg("nosmiki-usage"));
                return true;
            }
            long amount;
            try {
                amount = Long.parseLong(args[2]);
                if (amount < 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                sender.sendMessage(msg("invalid-amount"));
                return true;
            }

            long current = getNosmiki(targetName);
            if (action.equals("give") || action.equals("дать")) {
                setNosmiki(targetName, current + amount);
                sender.sendMessage(msg("nosmiki-give").replace("{player}", targetName).replace("{amount}", formatNumber(amount)));
            } else if (action.equals("set") || action.equals("поставить")) {
                setNosmiki(targetName, amount);
                sender.sendMessage(msg("nosmiki-set").replace("{player}", targetName).replace("{amount}", formatNumber(amount)));
            } else if (action.equals("take") || action.equals("забрать")) {
                setNosmiki(targetName, current - amount);
                sender.sendMessage(msg("nosmiki-take").replace("{player}", targetName).replace("{amount}", formatNumber(amount)));
            } else {
                sender.sendMessage(msg("nosmiki-usage"));
            }
            return true;
        }

        if (name.equals("case")) {
            if (args.length == 0) {
                if (sender instanceof Player p) openCasesMenu(p);
                return true;
            }
            if (!sender.hasPermission("nosmidonate.admin")) {
                sender.sendMessage(msg("no-perm"));
                return true;
            }
            if (args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                sender.sendMessage(msg("reloaded"));
                return true;
            }
            if (args[0].equalsIgnoreCase("setblock") && sender instanceof Player p) {
                Block target = p.getTargetBlockExact(5);
                if (target == null) {
                    p.sendMessage(color("&cПосмотрите на блок (не дальше 5 блоков)!"));
                    return true;
                }
                Location loc = target.getLocation();
                getConfig().set("case-block.world", loc.getWorld().getName());
                getConfig().set("case-block.x", loc.getBlockX());
                getConfig().set("case-block.y", loc.getBlockY());
                getConfig().set("case-block.z", loc.getBlockZ());
                saveConfig();
                p.sendMessage(msg("case-block-set"));
                return true;
            }
            if (args[0].equalsIgnoreCase("give") && args.length >= 4) {
                String targetName = args[1];
                String caseId = args[2].toLowerCase();
                if (!getConfig().contains("cases." + caseId)) {
                    sender.sendMessage(color("&cКейс &e" + caseId + " &cне найден в config.yml!"));
                    return true;
                }
                int amount;
                try {
                    amount = Integer.parseInt(args[3]);
                    if (amount <= 0) throw new NumberFormatException();
                } catch (NumberFormatException e) {
                    sender.sendMessage(msg("invalid-amount"));
                    return true;
                }
                setKeys(targetName, caseId, getKeys(targetName, caseId) + amount);
                String caseName = color(getConfig().getString("cases." + caseId + ".display", caseId));
                sender.sendMessage(msg("case-given")
                        .replace("{player}", targetName)
                        .replace("{case}", caseName)
                        .replace("{amount}", String.valueOf(amount)));
                return true;
            }
        }
        return true;
    }

    private void openDonMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 36, GUI_DON);
        fillGlass(inv);

        ConfigurationSection ranks = getConfig().getConfigurationSection("ranks");
        if (ranks != null) {
            for (String key : ranks.getKeys(false)) {
                ConfigurationSection sec = ranks.getConfigurationSection(key);
                if (sec == null) continue;
                int slot = sec.getInt("slot", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;

                String prefix = color(sec.getString("prefix", key));
                int price = sec.getInt("rub-price", 0);
                Material mat = Material.matchMaterial(sec.getString("icon", "NETHER_STAR"));
                if (mat == null) mat = Material.NETHER_STAR;

                List<String> lore = new ArrayList<>();
                lore.add("");
                for (String line : sec.getStringList("lore")) {
                    lore.add(color(line));
                }
                lore.add("");
                lore.add(color("&#FFB700╔════════════════════════════╗"));
                lore.add(color("&#FFD700║ &fЦена на сайте: &#55FF55&l" + price + "₽ &7(Навсегда)"));
                lore.add(color("&#FFB700╚════════════════════════════╝"));
                lore.add(color("&e▶ Нажмите, чтобы получить ссылку на покупку"));

                inv.setItem(slot, createGuiItem(mat, prefix, lore, "don:" + key));
            }
        }
        p.openInventory(inv);
    }

    private void openCasesMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, GUI_CASES);
        fillGlass(inv);

        ConfigurationSection cases = getConfig().getConfigurationSection("cases");
        if (cases != null) {
            for (String key : cases.getKeys(false)) {
                ConfigurationSection sec = cases.getConfigurationSection(key);
                if (sec == null) continue;
                int slot = sec.getInt("slot", 13);
                String display = color(sec.getString("display", key));
                Material mat = Material.matchMaterial(sec.getString("icon", "ENDER_CHEST"));
                if (mat == null) mat = Material.ENDER_CHEST;
                int keysCount = getKeys(p.getName(), key);

                List<String> lore = new ArrayList<>();
                lore.add("");
                for (String line : sec.getStringList("lore")) {
                    lore.add(color(line));
                }
                lore.add("");
                lore.add(color("&7Ваши ключи: &#FFD700" + keysCount + " шт."));
                lore.add(keysCount > 0 ? color("&a▶ Нажмите, чтобы открыть кейс!") : color("&c✖ У вас нет ключей от этого кейса"));

                inv.setItem(slot, createGuiItem(mat, display, lore, "opencase:" + key));
            }
        }
        p.openInventory(inv);
    }

    private void openTitlesMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 54, GUI_TITLES);
        fillGlass(inv);

        ConfigurationSection titles = getConfig().getConfigurationSection("titles");
        List<String> owned = dataConfig.getStringList("players." + p.getName().toLowerCase() + ".owned-titles");
        String active = dataConfig.getString("players." + p.getName().toLowerCase() + ".active-title", "");

        int slot = 10;
        if (titles != null) {
            for (String id : titles.getKeys(false)) {
                if (slot >= 44) break;
                if (slot % 9 == 8) slot += 2;
                String display = color(titles.getString(id + ".display", id));
                long price = titles.getLong(id + ".price", 100L);
                boolean isOwned = owned.contains(id) || p.hasPermission("nosmidonate.admin");
                boolean isActive = id.equals(active);

                List<String> lore = new ArrayList<>();
                lore.add("");
                lore.add(color("&7Вид в чате и табе: " + display));
                lore.add("");
                if (isActive) {
                    lore.add(color("&a✔ Сейчас выбран"));
                    lore.add(color("&e▶ Нажмите, чтобы снять титул"));
                } else if (isOwned) {
                    lore.add(color("&a✔ Куплено"));
                    lore.add(color("&e▶ Нажмите, чтобы надеть"));
                } else {
                    lore.add(color("&7Цена: &#FFD700" + formatNumber(price) + " ✪"));
                    lore.add(color("&e▶ Нажмите, чтобы купить за носмики"));
                }

                inv.setItem(slot++, createGuiItem(isActive ? Material.ENCHANTED_BOOK : Material.NAME_TAG, display, lore, "title:" + id));
            }
        }

        inv.setItem(49, createGuiItem(Material.BARRIER, "&c✖ Снять текущий титул",
                Collections.singletonList("&7Нажмите, чтобы убрать титул"), "title:clear"));
        p.openInventory(inv);
    }

    @EventHandler
    public void onBlockInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null || !getConfig().contains("case-block.world")) return;

        String w = getConfig().getString("case-block.world", "");
        int x = getConfig().getInt("case-block.x");
        int y = getConfig().getInt("case-block.y");
        int z = getConfig().getInt("case-block.z");

        if (b.getWorld().getName().equals(w) && b.getX() == x && b.getY() == y && b.getZ() == z) {
            e.setCancelled(true);
            openCasesMenu(e.getPlayer());
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = e.getView().getTitle();
        if (!title.equals(GUI_DON) && !title.equals(GUI_CASES) && !title.equals(GUI_TITLES)) return;

        e.setCancelled(true);
        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR || !clicked.hasItemMeta()) return;

        String action = clicked.getItemMeta().getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
        if (action == null) return;

        if (action.startsWith("don:")) {
            String rankKey = action.substring(4);
            String prefix = color(getConfig().getString("ranks." + rankKey + ".prefix", rankKey));
            int price = getConfig().getInt("ranks." + rankKey + ".rub-price", 0);
            String site = getConfig().getString("site-url", "nosmiworld.easydonate.ru");
            p.closeInventory();
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            p.sendMessage(msg("don-click")
                    .replace("{prefix}", prefix)
                    .replace("{rub}", String.valueOf(price))
                    .replace("{site}", site));
            return;
        }

        if (action.startsWith("opencase:")) {
            String caseId = action.substring(9);
            p.closeInventory();
            startCaseAnimation(p, caseId);
            return;
        }

        if (action.startsWith("title:")) {
            String titleId = action.substring(6);
            String path = "players." + p.getName().toLowerCase();
            if (titleId.equals("clear")) {
                dataConfig.set(path + ".active-title", "");
                saveData();
                p.sendMessage(msg("title-cleared"));
                openTitlesMenu(p);
                return;
            }
            List<String> owned = dataConfig.getStringList(path + ".owned-titles");
            String active = dataConfig.getString(path + ".active-title", "");
            String display = color(getConfig().getString("titles." + titleId + ".display", titleId));

            if (owned.contains(titleId) || p.hasPermission("nosmidonate.admin")) {
                if (titleId.equals(active)) {
                    dataConfig.set(path + ".active-title", "");
                    p.sendMessage(msg("title-cleared"));
                } else {
                    dataConfig.set(path + ".active-title", titleId);
                    p.sendMessage(msg("title-selected").replace("{title}", display));
                }
                saveData();
                openTitlesMenu(p);
                return;
            }

            long price = getConfig().getLong("titles." + titleId + ".price", 100L);
            long bal = getNosmiki(p.getName());
            if (bal < price) {
                p.sendMessage(msg("not-enough-nosmiki").replace("{price}", formatNumber(price)));
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }
            setNosmiki(p.getName(), bal - price);
            owned.add(titleId);
            dataConfig.set(path + ".owned-titles", owned);
            dataConfig.set(path + ".active-title", titleId);
            saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
            p.sendMessage(msg("title-bought").replace("{title}", display));
            openTitlesMenu(p);
        }
    }

    private void startCaseAnimation(Player p, String caseId) {
        if (caseOpening) {
            p.sendMessage(msg("case-busy"));
            return;
        }
        int keys = getKeys(p.getName(), caseId);
        if (keys <= 0) {
            String cName = color(getConfig().getString("cases." + caseId + ".display", caseId));
            p.sendMessage(msg("case-no-keys").replace("{case}", cName));
            return;
        }

        ConfigurationSection rewardsSec = getConfig().getConfigurationSection("cases." + caseId + ".rewards");
        if (rewardsSec == null || rewardsSec.getKeys(false).isEmpty()) {
            p.sendMessage(color("&cВ этом кейсе пока нет наград!"));
            return;
        }

        setKeys(p.getName(), caseId, keys - 1);
        caseOpening = true;

        World w = p.getWorld();
        Location baseLoc = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(2.0));
        if (getConfig().contains("case-block.world")) {
            World bw = Bukkit.getWorld(getConfig().getString("case-block.world", ""));
            if (bw != null) {
                baseLoc = new Location(bw,
                        getConfig().getInt("case-block.x") + 0.5,
                        getConfig().getInt("case-block.y") + 1.0,
                        getConfig().getInt("case-block.z") + 0.5);
            }
        }

        List<String> rewardKeys = new ArrayList<>(rewardsSec.getKeys(false));
        String wonKey = pickWeightedReward(rewardsSec, rewardKeys);
        String wonType = rewardsSec.getString(wonKey + ".type", "nosmiki");
        String wonValue = rewardsSec.getString(wonKey + ".value", "100");
        String wonDisplay = color(rewardsSec.getString(wonKey + ".display", wonKey));
        Material wonMat = Material.matchMaterial(rewardsSec.getString(wonKey + ".icon", "NETHER_STAR"));
        if (wonMat == null) wonMat = Material.NETHER_STAR;

        final Location center = baseLoc.clone();
        final Material finalIcon = wonMat;

        ArmorStand holo = (ArmorStand) w.spawnEntity(center.clone().add(0, 0.8, 0), EntityType.ARMOR_STAND);
        holo.setVisible(false);
        holo.setGravity(false);
        holo.setCustomNameVisible(true);
        holo.setMarker(true);

        Item dropItem = w.dropItem(center.clone().add(0, 0.5, 0), new ItemStack(wonMat));
        dropItem.setPickupDelay(Integer.MAX_VALUE);
        dropItem.setVelocity(new Vector(0, 0, 0));
        dropItem.setGravity(false);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                ticks += 2;
                if (ticks < 60) {
                    String rndKey = rewardKeys.get(ThreadLocalRandom.current().nextInt(rewardKeys.size()));
                    String rndName = color(rewardsSec.getString(rndKey + ".display", rndKey));
                    Material rndMat = Material.matchMaterial(rewardsSec.getString(rndKey + ".icon", "NETHER_STAR"));
                    if (rndMat != null) dropItem.setItemStack(new ItemStack(rndMat));

                    holo.setCustomName(rndName);
                    w.playSound(center, Sound.UI_BUTTON_CLICK, 0.8f, 0.8f + (ticks / 60.0f));
                    w.spawnParticle(Particle.END_ROD, center.clone().add(0, 0.7, 0), 4, 0.3, 0.3, 0.3, 0.02);
                } else if (ticks == 60) {
                    dropItem.setItemStack(new ItemStack(finalIcon));
                    holo.setCustomName(wonDisplay);
                    w.playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
                    w.spawnParticle(Particle.TOTEM_OF_UNDYING, center.clone().add(0, 0.8, 0), 25, 0.4, 0.4, 0.4, 0.1);
                    giveCaseReward(p, caseId, wonType, wonValue, wonDisplay);
                } else if (ticks >= 100) {
                    holo.remove();
                    dropItem.remove();
                    caseOpening = false;
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    private void giveCaseReward(Player p, String caseId, String type, String value, String display) {
        String caseName = color(getConfig().getString("cases." + caseId + ".display", caseId));
        Bukkit.broadcastMessage(msg("case-win")
                .replace("{player}", p.getName())
                .replace("{case}", caseName)
                .replace("{reward}", display));

        if (type.equalsIgnoreCase("nosmiki")) {
            long amount = Long.parseLong(value);
            setNosmiki(p.getName(), getNosmiki(p.getName()) + amount);
        } else if (type.equalsIgnoreCase("command")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), value.replace("{player}", p.getName()));
        } else if (type.equalsIgnoreCase("rank")) {
            int newWeight = getConfig().getInt("ranks." + value + ".weight", 10);
            int curWeight = getPlayerMaxRankWeight(p);
            if (curWeight >= newWeight) {
                long comp = getConfig().getLong("ranks." + value + ".rub-price", 50) * 10L;
                setNosmiki(p.getName(), getNosmiki(p.getName()) + comp);
                p.sendMessage(msg("case-duplicate").replace("{comp}", formatNumber(comp)));
            } else {
                String cmd = getConfig().getString("give-rank-command", "rp setrank {player} {rank}")
                        .replace("{player}", p.getName())
                        .replace("{rank}", value);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            }
        }
    }

    private int getPlayerMaxRankWeight(Player p) {
        if (p.isOp()) return 999;
        int max = 10;
        ConfigurationSection ranks = getConfig().getConfigurationSection("ranks");
        if (ranks != null) {
            for (String key : ranks.getKeys(false)) {
                if (p.hasPermission("essentials.kits." + key.toLowerCase())) {
                    max = Math.max(max, ranks.getInt(key + ".weight", 10));
                }
            }
        }
        return max;
    }

    private String pickWeightedReward(ConfigurationSection sec, List<String> keys) {
        int total = 0;
        for (String k : keys) total += Math.max(1, sec.getInt(k + ".chance", 10));
        int roll = ThreadLocalRandom.current().nextInt(total);
        int cur = 0;
        for (String k : keys) {
            cur += Math.max(1, sec.getInt(k + ".chance", 10));
            if (roll < cur) return k;
        }
        return keys.get(0);
    }

    private void fillGlass(Inventory inv) {
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            pane.setItemMeta(meta);
        }
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
    }

    private ItemStack createGuiItem(Material mat, String name, List<String> lore, String action) {
        ItemStack is = new ItemStack(mat);
        ItemMeta meta = is.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, action);
            is.setItemMeta(meta);
        }
        return is;
    }

    private String msg(String key) {
        return color(getConfig().getString("messages." + key, ""));
    }

    private String formatNumber(long val) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        sym.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", sym).format(val);
    }

    private void loadData() {
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            dataFile.getParentFile().mkdirs();
            try {
                dataFile.createNewFile();
            } catch (IOException ignored) {
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    private synchronized void saveData() {
        if (dataFile == null) return;
        try {
            dataConfig.save(dataFile);
        } catch (IOException ignored) {
        }
    }

    private String color(String text) {
        if (text == null) return "";
        Matcher matcher = HEX.matcher(text);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String hex = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            matcher.appendReplacement(buffer, ChatColor.of("#" + hex).toString());
        }
        matcher.appendTail(buffer);
        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }

    private class NosmiDonateExpansion extends PlaceholderExpansion {
        @Override public String getIdentifier() { return "nosmidonate"; }
        @Override public String getAuthor() { return "NosmiWorld"; }
        @Override public String getVersion() { return "1.0"; }
        @Override public boolean persist() { return true; }

        @Override
        public String onPlaceholderRequest(Player p, String params) {
            if (p == null) return "";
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
            if (params.equalsIgnoreCase("title")) {
                String t = getActiveTitle(p.getName());
                return t.isEmpty() ? color("&7Нет") : t;
            }
            return null;
        }
    }
}
