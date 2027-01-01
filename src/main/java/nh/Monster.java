package nh;

import java.util.List;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** HOLLOW sees and hears sprinting. CRAWLER is blind, hears anyone not sneaking. STILL moves only when unwatched. */
public class Monster {
    enum Kind { HOLLOW, CRAWLER, STILL }

    private final Game game;
    private final Rig rig;
    private final Kind kind;
    private final List<Location> route;
    private final double speed;
    private int next, ticks, search;
    private Location lastKnown;

    Monster(Game game, Kind kind, List<Location> route, double speed) {
        this.game = game;
        this.kind = kind;
        this.route = route;
        this.speed = speed;
        String skin = kind.name().toLowerCase();
        this.rig = new Rig(route.get(0), skin, kind == Kind.HOLLOW ? 1.35f : 1.1f);
    }

    private boolean clear(Location from, Player p) {
        Vector to = p.getEyeLocation().toVector().subtract(from.toVector());
        double d = to.length();
        return d < 0.1 || from.getWorld().rayTraceBlocks(from, to.normalize(), d, FluidCollisionMode.NEVER, true) == null;
    }

    private boolean notices(Player p, double d) {
        if (kind == Kind.CRAWLER) return !p.isSneaking() && d < (p.isSprinting() ? 18 : 8);
        if (kind == Kind.STILL) return d < 40;
        if (p.isSprinting() && d < 16) return true;
        if (d > 14) return false;
        Location eye = rig.loc.clone().add(0, 2.2, 0);
        Vector to = p.getEyeLocation().toVector().subtract(eye.toVector()).normalize();
        return (d < 3 || rig.loc.getDirection().dot(to) > 0.4) && clear(eye, p);
    }

    private boolean watched() {
        for (Player p : game.players()) {
            if (game.isSafe(p)) continue;
            Location eye = p.getEyeLocation();
            Vector to = rig.loc.clone().add(0, 1.2, 0).toVector().subtract(eye.toVector());
            if (to.length() < 30 && eye.getDirection().dot(to.normalize()) > 0.55
                    && clear(rig.loc.clone().add(0, 1.6, 0), p)) return true;
        }
        return false;
    }

    void tick() {
        ticks++;
        if (kind == Kind.STILL && watched()) return;
        Player target = null;
        double best = 999;
        for (Player p : game.players()) {
            if (game.isSafe(p) || p.getWorld() != rig.loc.getWorld()) continue;
            double d = p.getLocation().distance(rig.loc);
            if (d < 1.3) { game.down(p, kind.name().toLowerCase()); return; }
            if (d < best && notices(p, d)) { best = d; target = p; }
        }
        boolean chasing = target != null;
        if (chasing) {
            if (lastKnown == null && kind != Kind.STILL) {
                game.sound("horror:scream", rig.loc, 2f, kind == Kind.CRAWLER ? 1.6f : 1f);
                for (Player p : game.players()) p.playSound(p.getLocation(), "horror:chase", SoundCategory.HOSTILE, 0.5f, 1f);
            }
            lastKnown = target.getLocation();
            search = 100;
        }
        Location goal;
        if (lastKnown != null && search-- > 0) goal = lastKnown;
        else { lastKnown = null; goal = route.get(next); }
        Vector step = goal.toVector().subtract(rig.loc.toVector()).setY(0);
        if (step.length() < 0.5) {
            if (lastKnown == null) next = (next + 1) % route.size();
            else lastKnown = null;
            return;
        }
        double factor = kind == Kind.STILL ? 1.2 : kind == Kind.CRAWLER ? (chasing ? 1.15 : 0.6) : (chasing ? 1.15 : 0.5);
        step.normalize().multiply(speed * factor);
        Location to = rig.loc.clone();
        to.setDirection(step);
        Location ahead = rig.loc.clone().add(step);
        if (ahead.clone().add(0, 0.5, 0).getBlock().isPassable()) {
            to.setX(ahead.getX());
            to.setZ(ahead.getZ());
        } else {                       // blocked: drift back to the corridor
            lastKnown = null;
            to.add(new Vector(Math.signum(0.5 - to.getX()) * speed, 0, 0));
        }
        rig.move(to, true);
        if (ticks % (chasing ? 7 : 18) == 0)
            game.sound("horror:step", rig.loc, 1.4f, kind == Kind.CRAWLER ? 1.7f : 0.7f);
        if (ticks % 110 == 0 && kind != Kind.STILL)
            game.sound(kind == Kind.CRAWLER ? "horror:breath" : "horror:growl", rig.loc, 1.5f, 1f);
        if (chasing && ticks % 20 == 0)
            for (Player p : game.players()) if (p.getLocation().distance(rig.loc) < 12)
                p.playSound(p.getLocation(), "horror:heartbeat", SoundCategory.HOSTILE, 1f, 1.2f);
    }

    void reset() {
        lastKnown = null;
        search = next = 0;
        rig.move(route.get(0), false);
    }

    void remove() { rig.remove(); }
}
