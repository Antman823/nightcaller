package nh;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Door;

/** Generates the whole map into an empty world. */
public class Builder {
    static final int[][] HOUSES = {{-33, 8}, {-11, 8}, {11, 8}, {-33, -18}, {-11, -18}, {11, -18}};
    private final World w;

    Builder(World w) { this.w = w; }

    private void set(int x, int y, int z, Material m) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(m, false);
        if (b.getBlockData() instanceof org.bukkit.block.data.type.Leaves leaves) {
            leaves.setPersistent(true);
            b.setBlockData(leaves, false);
        }
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, m);
    }

    private void door(int x, int y, int z, Material m, BlockFace facing) {
        for (int i = 0; i < 2; i++) {
            Block b = w.getBlockAt(x, y + i, z);
            Door d = (Door) m.createBlockData();
            d.setHalf(i == 0 ? Bisected.Half.BOTTOM : Bisected.Half.TOP);
            d.setFacing(facing);
            b.setBlockData(d, false);
        }
    }

    private void bed(int x, int y, int z) {
        for (Bed.Part part : Bed.Part.values()) {
            Bed b = (Bed) Material.RED_BED.createBlockData();
            b.setPart(part);
            b.setFacing(BlockFace.EAST);
            w.getBlockAt(part == Bed.Part.HEAD ? x + 1 : x, y, z).setBlockData(b, false);
        }
    }

    void build() {
        fill(-48, 63, -28, 48, 63, 72, Material.DIRT);
        fill(-48, 64, -28, 48, 64, 72, Material.GRASS_BLOCK);
        fill(-48, 65, -28, 48, 80, 72, Material.AIR);
        fill(-42, 64, -3, 42, 64, 3, Material.BLACK_CONCRETE);
        for (int x = -42; x <= 42; x += 4) fill(x, 64, 0, x + 1, 64, 0, Material.YELLOW_CONCRETE);
        fill(-42, 64, 4, 42, 64, 5, Material.SMOOTH_STONE);
        fill(-42, 64, -5, 42, 64, -4, Material.SMOOTH_STONE);
        for (int x = -38; x <= 40; x += 13) {
            fill(x, 65, 4, x, 68, 4, Material.IRON_BARS);
            set(x, 69, 4, Material.SEA_LANTERN);
        }
        for (int i = 0; i < HOUSES.length; i++) house(HOUSES[i][0], HOUSES[i][1], i < 3);
        forest();
        cabin();
        facility();
        graveyard();
        deadHouse();
        decorateFacility();
    }

    private void house(int x, int z, boolean north) {
        int front = north ? z : z + 10;
        int out = north ? -1 : 1;
        Material wall = (x + z) % 2 == 0 ? Material.WHITE_TERRACOTTA : Material.LIGHT_GRAY_TERRACOTTA;
        fill(x, 65, z, x + 10, 72, z + 10, wall);
        fill(x + 1, 65, z + 1, x + 9, 72, z + 9, Material.AIR);
        fill(x, 64, z, x + 10, 64, z + 10, Material.SPRUCE_PLANKS);
        fill(x + 1, 69, z + 1, x + 9, 69, z + 9, Material.OAK_PLANKS);
        fill(x - 1, 73, z - 1, x + 11, 73, z + 11, Material.DARK_OAK_SLAB);
        fill(x + 2, 66, front, x + 3, 67, front, Material.GLASS_PANE);
        fill(x + 7, 66, front, x + 8, 67, front, Material.GLASS_PANE);
        fill(x + 2, 70, front, x + 3, 71, front, Material.GLASS_PANE);
        fill(x + 7, 70, front, x + 8, 71, front, Material.GLASS_PANE);
        door(x + 5, 65, front, Material.DARK_OAK_DOOR, north ? BlockFace.SOUTH : BlockFace.NORTH);
        set(x + 4, 67, front + out, Material.LANTERN);
        set(x + 4, 68, front + out, Material.DARK_OAK_SLAB);
        for (int s = 0; s < 5; s++) {              // stairs up
            fill(x + 1, 65, z + 3 + s, x + 1, 65 + s, z + 3 + s, Material.OAK_PLANKS);
            if (s < 4) set(x + 1, 69, z + 3 + s, Material.AIR);
        }
        int back = north ? z + 9 : z + 1;
        set(x + 9, 65, back, Material.FURNACE);
        set(x + 8, 65, back, Material.CAULDRON);
        set(x + 7, 65, back, Material.CRAFTING_TABLE);
        set(x + 3, 65, back, Material.BOOKSHELF);
        set(x + 4, 65, back, Material.BOOKSHELF);
        fill(x + 7, 65, z + 4, x + 8, 65, z + 5, Material.RED_CARPET);
        set(x + 5, 68, z + 5, Material.SEA_LANTERN);
        set(x + 5, 72, z + 5, Material.SEA_LANTERN);
        bed(x + 6, 70, z + 5);
        set(x + 9, 70, z + 5, Material.BOOKSHELF);
        fill(x + 4, 64, front + out, x + 6, 64, front + out * 4, Material.COBBLESTONE);
        set(x + 2, 65, front + out * 2, Material.FLOWERING_AZALEA);
        set(x + 8, 65, front + out * 2, Material.AZALEA);
        fill(x, 65, front + out * 2, x + 1, 65, front + out * 3, Material.BLUE_CONCRETE); // parked car
        set(x, 66, front + out * 2, Material.TINTED_GLASS);
    }

    private void forest() {
        java.util.Random r = new java.util.Random(47);
        for (int i = 0; i < 260; i++) {
            int x = -45 + r.nextInt(91), z = 24 + r.nextInt(46);
            if ((x >= 2 && x <= 8) || (x >= -3 && x <= 13 && z >= 50 && z <= 67)) continue;
            if (x >= -32 && x <= -14 && z >= 33 && z <= 50) continue;
            if (x >= 16 && x <= 30 && z >= 35 && z <= 49) continue;
            if (z >= 40 && z <= 43 && x >= -15 && x <= 17) continue;
            int h = 5 + r.nextInt(4);
            fill(x, 65, z, x, 64 + h, z, Material.SPRUCE_LOG);
            for (int y = 3; y <= h + 1; y++) {
                int rad = y > h - 1 ? 1 : 2;
                for (int dx = -rad; dx <= rad; dx++)
                    for (int dz = -rad; dz <= rad; dz++)
                        if (Math.abs(dx) + Math.abs(dz) <= rad && (dx != 0 || dz != 0 || y > h))
                            set(x + dx, 64 + y, z + dz, Material.DARK_OAK_LEAVES);
            }
        }
        fill(4, 64, 6, 6, 64, 54, Material.COARSE_DIRT);
    }

    private void cabin() {
        fill(0, 65, 55, 10, 68, 63, Material.SPRUCE_LOG);
        fill(1, 65, 56, 9, 68, 62, Material.AIR);
        fill(0, 64, 55, 10, 64, 63, Material.SPRUCE_PLANKS);
        fill(0, 69, 55, 10, 69, 63, Material.DARK_OAK_PLANKS);
        door(5, 65, 55, Material.IRON_DOOR, BlockFace.SOUTH);
        set(2, 65, 62, Material.BARREL);
        set(8, 65, 61, Material.CRAFTING_TABLE);
        set(5, 64, 60, Material.IRON_TRAPDOOR);
        set(5, 68, 59, Material.LANTERN);
        set(1, 66, 58, Material.COBWEB);
    }

    private void graveyard() {
        fill(-31, 64, 34, -15, 64, 49, Material.PODZOL);
        for (int x = -29; x <= -17; x += 4)
            for (int z = 37; z <= 45; z += 4) {
                set(x, 65, z, Material.MOSSY_COBBLESTONE_WALL);
                fill(x, 64, z - 2, x, 64, z - 1, Material.COARSE_DIRT);
                if ((x + z) % 8 == 0) set(x + 1, 65, z, Material.SOUL_LANTERN);
            }
        set(-23, 65, 49, Material.SKELETON_SKULL);
        fill(-14, 64, 41, 3, 64, 41, Material.COARSE_DIRT);
    }

    private void deadHouse() {
        fill(18, 65, 37, 28, 68, 47, Material.DARK_OAK_PLANKS);
        fill(19, 65, 38, 27, 68, 46, Material.AIR);
        fill(18, 64, 37, 28, 64, 47, Material.SPRUCE_PLANKS);
        fill(18, 69, 37, 28, 69, 47, Material.SPRUCE_SLAB);
        fill(18, 65, 41, 18, 67, 43, Material.AIR);
        fill(22, 69, 40, 24, 69, 42, Material.AIR);
        for (int[] c : new int[][] {{19, 38}, {27, 46}, {27, 38}, {19, 46}}) set(c[0], 68, c[1], Material.COBWEB);
        set(26, 65, 42, Material.WITHER_SKELETON_SKULL);
        fill(21, 64, 40, 24, 64, 44, Material.NETHERRACK);
        set(27, 65, 44, Material.SOUL_LANTERN);
        fill(7, 64, 42, 17, 64, 42, Material.COARSE_DIRT);
    }

    private void decorateFacility() {
        java.util.Random r = new java.util.Random(9);
        for (int z = 99; z < 154; z++) {
            for (int x = -2; x <= 2; x++)
                if (r.nextInt(6) == 0) set(x, 40, z, r.nextBoolean() ? Material.SCULK : Material.CRACKED_STONE_BRICKS);
            if (r.nextInt(5) == 0) set(r.nextBoolean() ? -2 : 2, 44, z, Material.COBWEB);
        }
        for (int z = 120; z <= 124; z++) {            // holding cells
            set(3, 41, z, Material.IRON_BARS);
            set(3, 42, z, Material.IRON_BARS);
        }
        fill(4, 40, 120, 8, 45, 124, Material.DEEPSLATE_BRICKS);
        fill(4, 41, 121, 7, 43, 123, Material.AIR);
        set(7, 41, 121, Material.SKELETON_SKULL);
        set(6, 40, 122, Material.SCULK);
        set(8, 43, 124, Material.COBWEB);
    }

    private void room(int x1, int z1, int x2, int z2) {
        fill(x1, 40, z1, x2, 45, z2, Material.STONE_BRICKS);
        fill(x1 + 1, 41, z1 + 1, x2 - 1, 44, z2 - 1, Material.AIR);
        fill(x1, 40, z1, x2, 40, z2, Material.POLISHED_ANDESITE);
    }

    private void facility() {
        room(-3, 98, 3, 154);
        int[][] rooms = {{-11, 105}, {3, 105}, {3, 113}, {-11, 125}, {3, 132}};
        for (int[] q : rooms) {
            room(q[0], q[1], q[0] + 8, q[1] + 6);
            int wx = q[0] < 0 ? -3 : 3;
            fill(wx, 41, q[1] + 2, wx, 43, q[1] + 4, Material.AIR);
            set(q[0] + 4, 44, q[1] + 3, Material.SOUL_LANTERN);
            set(q[0] + 1, 41, q[1] + 1, Material.COBWEB);
        }
        for (int z = 102; z < 152; z += 8) set(0, 45, z, Material.REDSTONE_LAMP);
        fill(-2, 41, 142, 2, 44, 142, Material.IRON_BLOCK);
        set(-9, 41, 108, Material.BLAST_FURNACE);
        set(9, 41, 108, Material.BLAST_FURNACE);
        fill(-1, 41, 151, 1, 43, 152, Material.CRYING_OBSIDIAN);
    }
}
