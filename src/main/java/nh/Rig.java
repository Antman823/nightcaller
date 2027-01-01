package nh;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A custom-modelled character made of six animated item displays. */
public class Rig {
    private record Part(ItemDisplay d, double side, double up, double front, float swing) {}
    private final List<Part> parts = new ArrayList<>();
    private final float scale;
    Location loc;
    private double phase;

    Rig(Location at, String skin, float scale) {
        this.loc = at.clone();
        this.scale = scale;
        if (skin.equals("crawler")) {
            add("crawler_head", 0, 0.65, 0.65, 0f);
            add("crawler_body", 0, 0.65, 0, 0f);
            add("crawler_limb", -0.45, 0.65, 0.35, 1f);
            add("crawler_limb", 0.45, 0.65, 0.35, -1f);
            add("crawler_limb", -0.45, 0.65, -0.4, -1f);
            add("crawler_limb", 0.45, 0.65, -0.4, 1f);
        } else {
            add(skin + "_head", 0, 1.5, 0, 0f);
            add(skin + "_torso", 0, 1.5, 0, 0f);
            add(skin + "_arm", -0.375, 1.45, 0, 1f);
            add(skin + "_arm", 0.375, 1.45, 0, -1f);
            add(skin + "_leg", -0.125, 0.75, 0, -1f);
            add(skin + "_leg", 0.125, 0.75, 0, 1f);
        }
        move(at, false);
    }

    private void add(String model, double side, double up, double front, float swing) {
        ItemStack s = new ItemStack(Material.PAPER);
        ItemMeta m = s.getItemMeta();
        m.setItemModel(new NamespacedKey("horror", model));
        s.setItemMeta(m);
        ItemDisplay d = loc.getWorld().spawn(loc, ItemDisplay.class, e -> {
            e.setItemStack(s);
            e.setPersistent(false);
            e.setTeleportDuration(2);
        });
        parts.add(new Part(d, side * scale, up * scale, front * scale, swing));
    }

    void move(Location to, boolean walking) {
        loc = to.clone();
        phase = walking ? phase + 0.35 : 0;
        double yaw = Math.toRadians(loc.getYaw());
        Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vector ahead = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        float breathe = (float) Math.sin(System.currentTimeMillis() / 600.0) * 0.04f;
        for (Part p : parts) {
            Location l = loc.clone().add(right.clone().multiply(p.side())).add(ahead.clone().multiply(p.front())).add(0, p.up(), 0);
            l.setPitch(0);
            p.d().teleport(l);
            float angle = p.swing() == 0 ? 0 : (float) Math.sin(phase) * 0.7f * p.swing();
            if (p.swing() != 0 && !walking) angle = breathe * p.swing();
            p.d().setInterpolationDelay(0);
            p.d().setInterpolationDuration(2);
            p.d().setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotationX(angle),
                    new Vector3f(scale, scale, scale), new Quaternionf()));
        }
    }

    /** Turn to face a point. */
    void face(Location target) {
        Location l = loc.clone();
        l.setDirection(target.toVector().subtract(l.toVector()).setY(0));
        move(l, false);
    }

    void remove() {
        for (Part p : parts) p.d().remove();
        parts.clear();
    }
}
