package nh;

import java.util.List;
import java.util.function.BiConsumer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Chest-screen UI used for dialogue choices, the menu and the keypad. */
public class Menu implements InventoryHolder {
    private final Inventory inv;
    final BiConsumer<Player, Integer> click;

    Menu(String title, int size, BiConsumer<Player, Integer> click) {
        this.click = click;
        this.inv = Bukkit.createInventory(this, size, title);
    }

    void set(int slot, Material m, String name, List<String> lore) {
        ItemStack s = new ItemStack(m);
        ItemMeta meta = s.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        s.setItemMeta(meta);
        inv.setItem(slot, s);
    }

    @Override public Inventory getInventory() { return inv; }
}
