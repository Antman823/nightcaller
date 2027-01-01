package nh;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

public class Main extends JavaPlugin implements Listener {
    World world;
    Game game;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        world = new WorldCreator("nightcaller").generator(new ChunkGenerator() {}).createWorld();
        world.setDifficulty(Difficulty.NORMAL);
        if (getConfig().getInt("map-version", 0) < 2) rebuild();
        game = new Game(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, () -> game.tick(), 1L, 1L);
    }

    void rebuild() {
        new Builder(world).build();
        getConfig().set("map-version", 2);
        saveConfig();
    }

    @Override
    public void onDisable() {
        if (game != null) game.stop();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        String sub = args.length == 0 ? "menu" : args[0].toLowerCase();
        switch (sub) {
            case "join" -> game.join(p);
            case "leave" -> game.leave(p);
            case "start" -> game.start(p);
            case "menu" -> game.menu(p);
            case "stop" -> { if (p.isOp()) game.stop(); }
            case "rebuild" -> { if (p.isOp()) { game.stop(); rebuild(); p.sendMessage("Map rebuilt."); } }
            default -> p.sendMessage("/horror <join|start|leave|menu>");
        }
        return true;
    }

    @EventHandler public void quit(PlayerQuitEvent e) { game.leave(e.getPlayer()); }

    @EventHandler public void use(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof Interaction i && game.isMember(e.getPlayer())) {
            e.setCancelled(true);
            game.interact(e.getPlayer(), i);
        }
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof Menu m) {
            e.setCancelled(true);
            if (e.getRawSlot() >= 0 && e.getRawSlot() < e.getInventory().getSize())
                m.click.accept((Player) e.getWhoClicked(), e.getRawSlot());
        } else if (e.getWhoClicked() instanceof Player p && game.isMember(p)) e.setCancelled(true);
    }

    private boolean mine(Entity e) { return e instanceof Player p && game.isMember(p); }

    @EventHandler public void damage(EntityDamageEvent e) { if (mine(e.getEntity())) e.setCancelled(true); }
    @EventHandler public void hunger(FoodLevelChangeEvent e) { if (mine(e.getEntity())) e.setCancelled(true); }
    @EventHandler public void drop(PlayerDropItemEvent e) { if (mine(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void brk(BlockBreakEvent e) { if (mine(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void place(BlockPlaceEvent e) { if (mine(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void spawn(CreatureSpawnEvent e) {
        if (e.getLocation().getWorld() == world && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) e.setCancelled(true);
    }
}
