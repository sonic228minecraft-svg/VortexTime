package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Directional;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class AirdropManager implements Listener {

    private static final class Drop {
        final World world;
        final int x;
        final int gy;
        final int z;
        final List<BlockState> saved = new ArrayList<>();
        final List<Chunk> chunks = new ArrayList<>();
        Block beacon;
        Block chest;
        BossBar bar;
        BukkitTask task;
        boolean unlocked;
        boolean opened;
        boolean done;
        boolean cleanupScheduled;
        int ticks;

        Drop(World world, int x, int gy, int z) {
            this.world = world;
            this.x = x;
            this.gy = gy;
            this.z = z;
        }
    }

    private final VortexTimePlugin plugin;
    private final Random random = new Random();
    private Drop active;
    private BukkitTask periodic;
    private long nextSpawnMillis;

    public AirdropManager(VortexTimePlugin plugin) {
        this.plugin = plugin;
    }

    private int unlockTicks() {
        return Math.max(1, plugin.getConfig().getInt("airdrop.unlock-seconds", 60)) * 20;
    }

    private int despawnTicks() {
        return Math.max(1, plugin.getConfig().getInt("airdrop.despawn-minutes", 10)) * 60 * 20;
    }

    public void start() {
        long interval = Math.max(1L, plugin.getConfig().getLong("airdrop.interval-minutes", 30L)) * 60L * 20L;
        nextSpawnMillis = System.currentTimeMillis() + interval * 50L;
        periodic = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            nextSpawnMillis = System.currentTimeMillis() + interval * 50L;
            spawn();
        }, interval, interval);
    }

    public void shutdown() {
        if (periodic != null) {
            periodic.cancel();
            periodic = null;
        }
        if (active != null) {
            cleanup(active);
        }
    }

    public boolean isActive() {
        return active != null;
    }

    public boolean cancel() {
        if (active == null) {
            return false;
        }
        cleanup(active);
        return true;
    }

    public List<String> statusLines() {
        List<String> lines = new ArrayList<>();
        Drop d = active;
        if (d == null) {
            long left = Math.max(0L, nextSpawnMillis - System.currentTimeMillis());
            long minutes = left / 60000L;
            long seconds = (left / 1000L) % 60L;
            lines.add("&7Активного сундука нет.");
            lines.add("&7Следующий мистический сундук через &e" + minutes + " мин " + seconds + " сек");
        } else {
            lines.add("&7Мистический сундук: &fмир " + d.world.getName() + " &7| &eX: " + d.x + " Y: " + (d.gy + 1) + " Z: " + d.z);
            if (d.unlocked) {
                lines.add("&aСундук открыт! &7Исчезнет через &e" + remainingOpenSeconds(d) + " сек");
            } else {
                lines.add("&dСундук откроется через &e" + ((unlockTicks() - d.ticks) / 20) + " сек");
            }
        }
        return lines;
    }

    private int remainingOpenSeconds(Drop d) {
        return Math.max(0, (despawnTicks() - (d.ticks - unlockTicks())) / 20);
    }

    public boolean spawn() {
        if (active != null) {
            return false;
        }
        World world = resolveWorld();
        if (world == null) {
            return false;
        }
        int range = Math.max(50, plugin.getConfig().getInt("airdrop.range", 1500));
        Block ground = findGround(world, range);
        if (ground == null) {
            return false;
        }
        build(world, ground);
        return true;
    }

    private World resolveWorld() {
        String name = plugin.getConfig().getString("airdrop.world", "");
        if (name != null && !name.isEmpty()) {
            World w = Bukkit.getWorld(name);
            if (w != null) {
                return w;
            }
        }
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() == World.Environment.NORMAL) {
                return w;
            }
        }
        return null;
    }

    private boolean isSafeGround(Block block) {
        Material m = block.getType();
        if (!m.isSolid() || Tag.LEAVES.isTagged(m) || Tag.LOGS.isTagged(m)) {
            return false;
        }
        switch (m) {
            case MAGMA_BLOCK:
            case CACTUS:
            case ICE:
            case PACKED_ICE:
            case BLUE_ICE:
            case FROSTED_ICE:
            case BEDROCK:
            case BARRIER:
                return false;
            default:
                break;
        }
        return !(block.getState() instanceof InventoryHolder);
    }

    private Block findGround(World world, int range) {
        for (int i = 0; i < 80; i++) {
            int x = random.nextInt(range * 2 + 1) - range;
            int z = random.nextInt(range * 2 + 1) - range;
            if (!world.getWorldBorder().isInside(new Location(world, x, 64, z))) {
                continue;
            }
            Block ground = world.getHighestBlockAt(x, z);
            if (!isSafeGround(ground)) {
                continue;
            }
            int gy = ground.getY();
            if (gy < 45 || gy > world.getMaxHeight() - 20) {
                continue;
            }
            boolean ok = true;
            for (int dx = -2; dx <= 2 && ok; dx++) {
                for (int dz = -2; dz <= 2 && ok; dz++) {
                    Block n = world.getHighestBlockAt(x + dx, z + dz);
                    if (!isSafeGround(n) || Math.abs(n.getY() - gy) > 3) {
                        ok = false;
                    }
                }
            }
            if (!ok) {
                continue;
            }
            if (!plugin.getRegions().findOverlapping(world.getName(), x, gy, z, 3).isEmpty()) {
                continue;
            }
            return ground;
        }
        return null;
    }

    private void build(World world, Block ground) {
        int x = ground.getX();
        int gy = ground.getY();
        int z = ground.getZ();
        Drop d = new Drop(world, x, gy, z);

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Chunk ch = world.getBlockAt(x + dx, gy, z + dz).getChunk();
                if (!ch.isForceLoaded()) {
                    ch.setForceLoaded(true);
                    d.chunks.add(ch);
                }
                for (int dy = 0; dy <= 2; dy++) {
                    d.saved.add(world.getBlockAt(x + dx, gy + dy, z + dz).getState());
                }
            }
        }

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getBlockAt(x + dx, gy, z + dz).setType(Material.IRON_BLOCK, false);
                world.getBlockAt(x + dx, gy + 1, z + dz).setType(Material.AIR, false);
                world.getBlockAt(x + dx, gy + 2, z + dz).setType(Material.AIR, false);
            }
        }
        for (int y = gy + 3; y < world.getMaxHeight(); y++) {
            Block above = world.getBlockAt(x, y, z);
            if (!above.isEmpty() && above.getType() != Material.BEDROCK) {
                above.setType(Material.AIR, false);
            }
        }

        d.beacon = world.getBlockAt(x, gy + 1, z);
        d.beacon.setType(Material.BEACON, false);
        d.chest = world.getBlockAt(x + 1, gy + 1, z);
        d.chest.setType(Material.CHEST, false);
        Directional facing = (Directional) d.chest.getBlockData();
        facing.setFacing(BlockFace.EAST);
        d.chest.setBlockData(facing, false);

        d.bar = Bukkit.createBossBar(Util.color("&d&l✦ Мистический сундук &7— &fоткрытие через &e" + (unlockTicks() / 20) + " сек"),
                BarColor.PURPLE, BarStyle.SEGMENTED_20);
        d.bar.setProgress(0.0);
        for (Player p : Bukkit.getOnlinePlayers()) {
            d.bar.addPlayer(p);
        }
        active = d;

        world.playSound(d.chest.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, 4f, 1f);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.MASTER, 1f, 1f);
        }
        Util.broadcast("&5&l✦ &dМистический сундук VortexTime приземлился!");
        Util.broadcast("&7Мир: &f" + world.getName() + " &7| &eX: " + d.chest.getX() + " Y: " + d.chest.getY() + " Z: " + d.chest.getZ());
        Util.broadcast("&7Сундук откроется через &e" + (unlockTicks() / 20) + " сек&7. Успейте первыми!");

        d.task = new BukkitRunnable() {
            @Override
            public void run() {
                tick(d);
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    private void tick(Drop d) {
        if (d.done) {
            return;
        }
        d.ticks += 2;
        Location base = d.chest.getLocation().add(0.5, 0.2, 0.5);
        int unlock = unlockTicks();

        if (!d.unlocked) {
            int remain = unlock - d.ticks;
            if (remain <= 0) {
                unlockChest(d);
                return;
            }
            spiral(d, base);
            if (d.ticks % 20 == 0) {
                int sec = remain / 20;
                double progress = Math.min(1.0, Math.max(0.0, d.ticks / (double) unlock));
                d.bar.setTitle(Util.color("&d&l✦ Мистический сундук &7— &fоткрытие через &e" + sec + " сек"));
                d.bar.setProgress(progress);
                for (Player p : d.world.getPlayers()) {
                    if (p.getLocation().distanceSquared(base) <= 3600.0) {
                        Util.actionBar(p, "&d✦ Открытие: " + Util.progressBar(progress, 20) + " &e" + sec + "с");
                    }
                }
                if (sec == 30 || sec == 10 || sec == 5 || sec == 3 || sec == 2 || sec == 1) {
                    Util.broadcast("&dМистический сундук откроется через &e" + sec + " сек &7(" + Util.coords(d.chest) + ")");
                }
            }
        } else {
            int remain = despawnTicks() - (d.ticks - unlock);
            if (remain <= 0) {
                Util.broadcast("&7Мистический сундук VortexTime исчез...");
                cleanup(d);
                return;
            }
            if (d.ticks % 10 == 0) {
                d.world.spawnParticle(Particle.TOTEM, base.clone().add(0, 1, 0), 6, 0.4, 0.6, 0.4, 0.05);
            }
            if (d.ticks % 20 == 0) {
                int sec = remain / 20;
                d.bar.setTitle(Util.color("&a&l✦ Сундук открыт! &7Исчезнет через &e" + (sec / 60) + ":" + String.format("%02d", sec % 60)));
                d.bar.setProgress(Math.min(1.0, Math.max(0.0, remain / (double) despawnTicks())));
            }
        }
    }

    private void spiral(Drop d, Location base) {
        double angle = d.ticks * 0.25;
        double h = ((d.ticks % 60) / 60.0) * 4.0;
        double r = 1.6 - h * 0.25;
        for (int k = 0; k < 3; k++) {
            double a = angle + k * (Math.PI * 2 / 3);
            d.world.spawnParticle(Particle.END_ROD, base.getX() + Math.cos(a) * r, base.getY() + h,
                    base.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
            d.world.spawnParticle(Particle.SPELL_WITCH, base.getX() + Math.cos(-a) * r, base.getY() + (4.0 - h),
                    base.getZ() + Math.sin(-a) * r, 1, 0, 0, 0, 0);
        }
        if (d.ticks % 10 == 0) {
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                d.world.spawnParticle(Particle.PORTAL, base.getX() + Math.cos(a) * 2.2, base.getY() + 0.1,
                        base.getZ() + Math.sin(a) * 2.2, 1, 0, 0, 0, 0);
            }
        }
    }

    private void unlockChest(Drop d) {
        d.unlocked = true;
        BlockState state = d.chest.getState();
        if (state instanceof Chest) {
            Inventory inv = ((Chest) state).getBlockInventory();
            inv.clear();
            List<ItemStack> loot = generateLoot();
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < inv.getSize(); i++) {
                slots.add(i);
            }
            Collections.shuffle(slots, random);
            for (int i = 0; i < loot.size() && i < slots.size(); i++) {
                inv.setItem(slots.get(i), loot.get(i));
            }
        }
        d.bar.setColor(BarColor.GREEN);
        d.bar.setProgress(1.0);
        d.bar.setTitle(Util.color("&a&l✦ Сундук открыт!"));

        Location loc = d.chest.getLocation().add(0.5, 1.0, 0.5);
        d.world.playSound(loc, Sound.BLOCK_END_PORTAL_SPAWN, SoundCategory.MASTER, 2f, 1.2f);
        d.world.playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 2f, 1f);
        d.world.spawnParticle(Particle.EXPLOSION_LARGE, loc, 3, 0.5, 0.5, 0.5, 0);
        Firework fw = d.world.spawn(loc, Firework.class);
        FireworkMeta meta = fw.getFireworkMeta();
        meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                .withColor(Color.PURPLE, Color.FUCHSIA).withFade(Color.AQUA).flicker(true).trail(true).build());
        meta.setPower(1);
        fw.setFireworkMeta(meta);

        Util.broadcast("&a&l✦ Мистический сундук ОТКРЫТ! &7Забирайте лут!");
        Util.broadcast("&7Мир: &f" + d.world.getName() + " &7| &eX: " + d.chest.getX() + " Y: " + d.chest.getY() + " Z: " + d.chest.getZ());
    }

    private List<ItemStack> generateLoot() {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(Material.NETHERITE_INGOT, 2 + random.nextInt(4)));
        loot.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2 + random.nextInt(5)));
        int totems = 1 + random.nextInt(3);
        for (int i = 0; i < totems; i++) {
            loot.add(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
        }

        List<Material> pieces = new ArrayList<>(Arrays.asList(Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE,
                Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS));
        Collections.shuffle(pieces, random);
        int armorCount = 2 + random.nextInt(3);
        for (int i = 0; i < armorCount && i < pieces.size(); i++) {
            ItemStack armor = new ItemStack(pieces.get(i));
            armor.addUnsafeEnchantment(Enchantment.PROTECTION_ENVIRONMENTAL, 4);
            armor.addUnsafeEnchantment(Enchantment.DURABILITY, 3);
            if (random.nextBoolean()) {
                armor.addUnsafeEnchantment(Enchantment.MENDING, 1);
            }
            loot.add(armor);
        }

        TalismanType[] talismanTypes = TalismanType.values();
        int talismanCount = 1 + random.nextInt(2);
        for (int i = 0; i < talismanCount; i++) {
            loot.add(plugin.getTalismans().create(talismanTypes[random.nextInt(talismanTypes.length)]));
        }

        List<ItemStack> extras = new ArrayList<>();
        extras.add(new ItemStack(Material.DIAMOND, 8 + random.nextInt(13)));
        extras.add(new ItemStack(Material.ENDER_PEARL, 8 + random.nextInt(9)));
        extras.add(new ItemStack(Material.GOLDEN_CARROT, 32));
        extras.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 16 + random.nextInt(33)));
        extras.add(new ItemStack(Material.NETHERITE_SCRAP, 4 + random.nextInt(5)));
        extras.add(new ItemStack(Material.END_CRYSTAL, 2 + random.nextInt(3)));
        extras.add(new ItemStack(Material.TNT, 16 + random.nextInt(17)));
        extras.add(new ItemStack(Material.OBSIDIAN, 16 + random.nextInt(17)));
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(Enchantment.DAMAGE_ALL, 5);
        sword.addUnsafeEnchantment(Enchantment.DURABILITY, 3);
        sword.addUnsafeEnchantment(Enchantment.MENDING, 1);
        extras.add(sword);
        extras.add(plugin.getRegions().createItem(random.nextBoolean() ? ProtectionType.IRON : ProtectionType.DIAMOND));
        Collections.shuffle(extras, random);
        int extraCount = 4 + random.nextInt(3);
        for (int i = 0; i < extraCount && i < extras.size(); i++) {
            loot.add(extras.get(i));
        }
        return loot;
    }

    private boolean isInside(Drop d, Block b) {
        return b.getWorld().equals(d.world)
                && Math.abs(b.getX() - d.x) <= 1
                && Math.abs(b.getZ() - d.z) <= 1
                && b.getY() >= d.gy && b.getY() <= d.gy + 2;
    }

    private boolean isChestInventory(Drop d, Inventory inv) {
        Location l = inv.getLocation();
        return l != null && l.getWorld() != null && l.getWorld().equals(d.world)
                && l.getBlockX() == d.chest.getX() && l.getBlockY() == d.chest.getY() && l.getBlockZ() == d.chest.getZ();
    }

    private void cleanup(Drop d) {
        if (d.done) {
            return;
        }
        d.done = true;
        if (d.task != null) {
            d.task.cancel();
        }
        if (d.bar != null) {
            d.bar.removeAll();
        }
        BlockState chestState = d.chest.getState();
        if (chestState instanceof Chest) {
            ((Chest) chestState).getBlockInventory().clear();
        }
        for (BlockState s : d.saved) {
            s.update(true, false);
        }
        for (Chunk c : d.chunks) {
            c.setForceLoaded(false);
        }
        if (active == d) {
            active = null;
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (active != null && active.bar != null) {
            active.bar.addPlayer(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        Drop d = active;
        if (d == null || !isChestInventory(d, e.getInventory())) {
            return;
        }
        if (!d.unlocked) {
            e.setCancelled(true);
            if (e.getPlayer() instanceof Player) {
                Util.send((Player) e.getPlayer(), "&cСундук заблокирован! Откроется через &e" + Math.max(0, (unlockTicks() - d.ticks) / 20) + " сек");
            }
            return;
        }
        if (!d.opened) {
            d.opened = true;
            Util.broadcast("&e" + e.getPlayer().getName() + " &7первым открыл мистический сундук!");
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        Drop d = active;
        if (d == null || !d.unlocked || d.cleanupScheduled || !isChestInventory(d, e.getInventory())) {
            return;
        }
        for (ItemStack item : e.getInventory().getContents()) {
            if (item != null && item.getType() != Material.AIR) {
                return;
            }
        }
        d.cleanupScheduled = true;
        Util.broadcast("&7Мистический сундук опустошён и скоро исчезнет.");
        Bukkit.getScheduler().runTaskLater(plugin, () -> cleanup(d), 60L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (active != null && isInside(active, e.getBlock())) {
            e.setCancelled(true);
            Util.actionBar(e.getPlayer(), "&c✖ Структура мистического сундука неразрушима");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (active != null && isInside(active, e.getBlockPlaced())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (active != null) {
            Drop d = active;
            e.blockList().removeIf(b -> isInside(d, b));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (active != null) {
            Drop d = active;
            e.blockList().removeIf(b -> isInside(d, b));
        }
    }
}
