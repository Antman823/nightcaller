package nh;

import java.util.*;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Random and location-triggered scares. */
public class Horror {
    private final Game game;
    private final World w;
    private final Random random = new Random();
    private final List<Rig> ghosts = new ArrayList<>();
    private final Set<String> fired = new HashSet<>();
    private int cooldown = 900;

    Horror(Game game, World w) { this.game = game; this.w = w; }

    static void jumpscare(Player p, String who) {
        char face = who.equals("crawler") ? '\uE001' : who.equals("still") ? '\uE002' : '\uE000';
        p.sendTitle(String.valueOf(face), "", 0, 16, 6);
        p.playSound(p.getLocation(), "horror:jumpscare", SoundCategory.MASTER, 1f, 1f);
        p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0));
    }

    private void play(Player p, String sound, Location from, float volume, float pitch) {
        p.playSound(from, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    /** A figure that stands still for a moment, then is gone. */
    void ghost(Location at, String skin, int life, Location face) {
        Rig r = new Rig(at, skin, 1.15f);
        r.face(face);
        ghosts.add(r);
        game.after(life, () -> { r.remove(); ghosts.remove(r); });
    }

    private Location offset(Player p, double forward) {
        Location l = p.getLocation();
        var dir = l.getDirection().setY(0);
        if (dir.lengthSquared() < 0.01) dir.setX(1);
        return l.add(dir.normalize().multiply(forward));
    }

    private boolean open(Location l) {
        return l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable();
    }

    private void footsteps(Player p) {
        for (int i = 0; i < 7; i++) {
            int n = i;
            game.after(i * 8, () -> play(p, "horror:step", offset(p, -8 + n), 1f, 0.8f));
        }
        game.after(70, () -> play(p, "horror:breath", offset(p, -1), 1f, 1f));
    }

    private void dontTurnAround(Player p) {
        p.sendTitle(" ", "§4Don't turn around.", 5, 50, 10);
        play(p, "horror:breath", offset(p, -1), 1f, 0.7f);
        float yaw = p.getLocation().getYaw();
        boolean[] done = {false};
        for (int t = 10; t <= 90; t += 5)
            game.after(t, () -> {
                float turned = Math.abs(((p.getLocation().getYaw() - yaw) % 360 + 540) % 360 - 180);
                if (!done[0] && turned > 120 && !game.isSafe(p)) { done[0] = true; jumpscare(p, "still"); }
            });
    }

    private void blackout(Player p) {
        p.stopAllSounds();
        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 70, 0));
        game.after(55, () -> {
            Location l = offset(p, 3);
            if (open(l)) ghost(l, "still", 25, p.getLocation());
            play(p, "horror:bang", p.getLocation(), 1f, 1f);
        });
    }

    private void mimic(Player p) {
        List<Player> others = game.players().stream().filter(o -> o != p).toList();
        if (others.isEmpty()) { play(p, "horror:giggle", offset(p, -5), 1f, 0.8f); return; }
        Player o = others.get(random.nextInt(others.size()));
        p.sendMessage("<" + o.getName() + "> where are you? come here. alone.");
        play(p, "horror:whisper", offset(p, -3), 1f, 0.8f);
    }

    private void random(Player p) {
        switch (random.nextInt(8)) {
            case 0 -> footsteps(p);
            case 1 -> dontTurnAround(p);
            case 2 -> blackout(p);
            case 3 -> mimic(p);
            case 4 -> play(p, "horror:musicbox", offset(p, -7), 1.2f, 1f);
            case 5 -> play(p, "horror:bang", offset(p, -6), 1.2f, 0.7f);
            case 6 -> play(p, "horror:giggle", offset(p, 8), 1f, 1f);
            default -> {
                Location l = offset(p, 12);
                if (open(l)) ghost(l, "still", 30, p.getLocation());
                play(p, "horror:sting", p.getLocation(), 0.4f, 1.2f);
            }
        }
    }

    private void zone(Player p, String id, double x, double z, double y, double radius, Runnable r) {
        Location l = p.getLocation();
        if (Math.abs(l.getY() - y) < 4 && Math.hypot(l.getX() - x, l.getZ() - z) < radius && fired.add(id)) r.run();
    }

    void tick() {
        List<Player> list = game.players();
        if (list.isEmpty()) return;
        for (Player p : list) {
            if (game.isSafe(p)) continue;
            zone(p, "grave", -23, 41, 65, 8, () -> {
                play(p, "horror:musicbox", p.getLocation(), 1f, 0.8f);
                for (int i = 0; i < 4; i++)
                    ghost(new Location(w, -29 + i * 4, 65, 47), "still", 70, p.getLocation());
            });
            zone(p, "deadhouse", 23, 42, 65, 3, () -> {
                play(p, "horror:bang", p.getLocation(), 1.5f, 0.6f);
                game.after(20, () -> jumpscare(p, "crawler"));
            });
            zone(p, "corridor", 0.5, 120, 41, 3, () -> {
                ghost(new Location(w, 0.5, 41, 138), "hollow", 35, p.getLocation());
                play(p, "horror:sting", p.getLocation(), 1f, 0.8f);
            });
            zone(p, "cells", 6, 122, 41, 4, () -> jumpscare(p, "hollow"));
        }
        if (--cooldown > 0) return;
        cooldown = 300 + random.nextInt(400);
        random(list.get(random.nextInt(list.size())));
    }

    void reset() {
        ghosts.forEach(Rig::remove);
        ghosts.clear();
        fired.clear();
        cooldown = 900;
    }
}
