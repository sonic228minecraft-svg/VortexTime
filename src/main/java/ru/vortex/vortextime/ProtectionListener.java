package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ProtectionListener implements Listener {

    private final VortexTimePlugin plugin;
    private final RegionManager regions;
    private final Map<UUID, Long> cooldown = new HashMap<>();

    public ProtectionListener(VortexTimePlugin plugin) {
        this.plugin = plugin;
        this.regions = plugin.getRegions();
    }

    private boolean bypass(Player player) {
        return player.hasPermission("vortextime.bypass");
    }

    private boolean denied(Player player, Location loc) {
        if (bypass(player)) {
            return false;
        }
        Region blocking = regions.getBlocking(loc, player.getUniqueId());
        if (blocking == null) {
            return false;
        }
        notifyDenied(player, blocking);
        return true;
    }

    private void notifyDenied(Player player, Region region) {
        long now = System.currentTimeMillis();
        Long last = cooldown.get(player.getUniqueId());
        if (last != null && now - last < 1200L) {
            return;
        }
        cooldown.put(player.getUniqueId(), now);
        String ownerName = Bukkit.getOfflinePlayer(region.getOwner()).getName();
        if (ownerName == null) {
            ownerName = "???";
        }
        Util.actionBar(player, "&c✖ Территория игрока &f" + ownerName + " &cзащищена");
    }

    private Player resolvePlayer(Entity entity) {
        if (entity instanceof Player) {
            return (Player) entity;
        }
        if (entity instanceof Projectile) {
            ProjectileSource source = ((Projectile) entity).getShooter();
            if (source instanceof Player) {
                return (Player) source;
            }
        }
        return null;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        cooldown.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player player = e.getPlayer();
        Block block = e.getBlockPlaced();
        ProtectionType type = regions.getType(e.getItemInHand());
        if (type != null) {
            createRegion(e, player, block, type);
            return;
        }
        if (denied(player, block.getLocation())) {
            e.setCancelled(true);
        }
    }

    private void createRegion(BlockPlaceEvent e, Player player, Block block, ProtectionType type) {
        String world = block.getWorld().getName();
        if (!bypass(player)) {
            for (Region other : regions.findOverlapping(world, block.getX(), block.getY(), block.getZ(), type.getRadius())) {
                if (!other.isMember(player.getUniqueId())) {
                    e.setCancelled(true);
                    Util.send(player, "&cЗдесь нельзя создать приват: он пересекается с чужой территорией.");
                    return;
                }
            }
        }
        Region region = new Region(UUID.randomUUID(), player.getUniqueId(), world,
                block.getX(), block.getY(), block.getZ(), type, type.getMaxHp());
        regions.add(region);

        Location c = region.getCenter();
        if (c != null) {
            c.getWorld().playSound(c, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1.5f, 1.2f);
            rings(c, Particle.END_ROD, false);
        }
        Util.send(player, "&aПриват создан! " + type.getDisplayName());
        Util.send(player, "&7Размер: &f" + type.getSizeLabel() + " &7| Прочность: &c" + type.getMaxHp()
                + " HP &7| Добавить друга: &e/vortex trust <ник>");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player player = e.getPlayer();
        Block block = e.getBlock();
        Region center = regions.getByCenter(block);
        if (center != null) {
            if (center.isOwner(player.getUniqueId()) || bypass(player)) {
                regions.remove(center);
                e.setDropItems(false);
                if (player.getGameMode() != GameMode.CREATIVE) {
                    block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5),
                            regions.createItem(center.getType()));
                }
                Util.send(player, "&eПриват удалён: " + center.getType().getDisplayName());
            } else {
                e.setCancelled(true);
                notifyDenied(player, center);
            }
            return;
        }
        if (denied(player, block.getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (block == null) {
            return;
        }
        Player player = e.getPlayer();
        if (denied(player, block.getLocation())) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (denied(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (denied(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Entity entity = e.getRightClicked();
        if (!(entity instanceof Hanging) && !(entity instanceof ArmorStand) && !(entity instanceof Vehicle)) {
            return;
        }
        if (denied(e.getPlayer(), entity.getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (denied(e.getPlayer(), e.getRightClicked().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakEvent e) {
        Location loc = e.getEntity().getLocation();
        if (e instanceof HangingBreakByEntityEvent) {
            Player player = resolvePlayer(((HangingBreakByEntityEvent) e).getRemover());
            if (player != null) {
                if (denied(player, loc)) {
                    e.setCancelled(true);
                }
                return;
            }
        }
        if (e.getCause() == HangingBreakEvent.RemoveCause.EXPLOSION && regions.getAt(loc) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageEntity(EntityDamageByEntityEvent e) {
        Entity victim = e.getEntity();
        if (!(victim instanceof ArmorStand) && !(victim instanceof Vehicle) && !(victim instanceof Hanging)) {
            return;
        }
        Player player = resolvePlayer(e.getDamager());
        if (player != null && denied(player, victim.getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        Entity source = e.getEntity();
        boolean raid = source instanceof TNTPrimed || source instanceof ExplosiveMinecart || source instanceof EnderCrystal;
        handleExplosion(e.getLocation(), e.blockList(), raid);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        handleExplosion(e.getBlock().getLocation(), e.blockList(), false);
    }

    private void handleExplosion(Location origin, List<Block> blocks, boolean raid) {
        Set<Region> hit = new LinkedHashSet<>();
        Region at = origin == null ? null : regions.getAt(origin);
        if (at != null) {
            hit.add(at);
        }
        Iterator<Block> it = blocks.iterator();
        while (it.hasNext()) {
            Region r = regions.getAt(it.next().getLocation());
            if (r != null) {
                hit.add(r);
                it.remove();
            }
        }
        if (!raid) {
            return;
        }
        for (Region region : hit) {
            damageRegion(region);
        }
    }

    private void damageRegion(Region region) {
        Location c = region.getCenter();
        if (c == null) {
            return;
        }
        World w = c.getWorld();
        region.setHp(region.getHp() - 1);
        regions.markDirty();

        w.playSound(c, Sound.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 6f, 0.6f);
        w.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 6f, 0.9f);

        String where = "X:" + region.getX() + " Y:" + region.getY() + " Z:" + region.getZ();
        if (region.getHp() <= 0) {
            regions.remove(region);
            c.getBlock().setType(Material.AIR);
            w.playSound(c, Sound.ENTITY_WITHER_BREAK_BLOCK, SoundCategory.BLOCKS, 6f, 0.8f);
            rings(c, Particle.SMOKE_LARGE, true);
            alert(region, "&4&l✖ ВАШ ПРИВАТ УНИЧТОЖЕН!", "&7" + region.getType().getTitle() + " &8(" + where + ")",
                    "&cВаш приват &f" + region.getType().getTitle() + " &c(" + where + ") уничтожен взрывом!");
        } else {
            rings(c, Particle.FLAME, true);
            int max = region.getType().getMaxHp();
            String hearts = "&c" + "❤".repeat(Math.max(0, region.getHp())) + "&8" + "❤".repeat(Math.max(0, max - region.getHp()));
            alert(region, "&c&l⚠ РЕЙД НА ВАШ ПРИВАТ ⚠", hearts + " &7(" + region.getHp() + "/" + max + ")",
                    "&cВаш приват &f" + region.getType().getTitle() + " &c(" + where + ") взрывают! Прочность: "
                            + hearts + " &7(" + region.getHp() + "/" + max + ")");
        }
    }

    private void alert(Region region, String title, String subtitle, String chat) {
        Set<UUID> recipients = new HashSet<>(region.getMembers());
        recipients.add(region.getOwner());
        for (UUID id : recipients) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) {
                continue;
            }
            Util.send(p, chat);
            p.sendTitle(Util.color(title), Util.color(subtitle), 5, 50, 10);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.MASTER, 2f, 0.5f);
        }
    }

    private void rings(Location c, Particle particle, boolean big) {
        World w = c.getWorld();
        if (w == null) {
            return;
        }
        for (int ring = 0; ring < 3; ring++) {
            double radius = 1.2 + ring * 0.9;
            for (int i = 0; i < 36; i++) {
                double a = Math.PI * 2 * i / 36;
                w.spawnParticle(particle, c.getX() + Math.cos(a) * radius, c.getY() + 0.2 + ring * 0.4,
                        c.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0.01);
            }
        }
        if (big) {
            w.spawnParticle(Particle.EXPLOSION_LARGE, c, 3, 0.4, 0.4, 0.4, 0);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (pistonBlocked(e.getBlock(), e.getBlocks(), e.getDirection())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (pistonBlocked(e.getBlock(), e.getBlocks(), e.getDirection(), e.getDirection().getOppositeFace())) {
            e.setCancelled(true);
        }
    }

    private boolean pistonBlocked(Block piston, List<Block> moved, BlockFace... faces) {
        Region home = regions.getAt(piston.getLocation());
        for (Block b : moved) {
            if (regions.getByCenter(b) != null) {
                return true;
            }
            Region own = regions.getAt(b.getLocation());
            if (own != null && own != home) {
                return true;
            }
            for (BlockFace face : faces) {
                Region dest = regions.getAt(b.getRelative(face).getLocation());
                if (dest != null && dest != home) {
                    return true;
                }
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        Region target = regions.getAt(e.getToBlock().getLocation());
        if (target != null && target != regions.getAt(e.getBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        Player player = e.getPlayer();
        if (player != null) {
            if (denied(player, e.getBlock().getLocation())) {
                e.setCancelled(true);
            }
            return;
        }
        if (regions.getAt(e.getBlock().getLocation()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (regions.getAt(e.getBlock().getLocation()) != null) {
            e.setCancelled(true);
        }
    }
}
