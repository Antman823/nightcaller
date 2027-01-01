package nh;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.*;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Openable;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

/** One shared game session for 1-6 players. */
public class Game {
    private record Task(long at, Runnable run) {}
    private record Spot(String label, Consumer<Player> action, ItemDisplay icon) {}
    private record Shot(Location a, Location b) {}

    private final Main plugin;
    private final World w;
    private final Set<UUID> members = new LinkedHashSet<>();
    private final Map<UUID, Integer> downed = new HashMap<>();
    private final Map<Interaction, Spot> spots = new HashMap<>();
    private final Map<UUID, ItemDisplay> cameras = new HashMap<>();
    private final Map<UUID, Shot> shots = new HashMap<>();
    private final List<Task> tasks = new ArrayList<>();
    private final BossBar objective, timer;
    private final Random random = new Random();

    private boolean running, trusted, hasKey, power;
    private long now, shotStart, shotLength, leverA = -999, leverB = -999;
    private int cards;
    private Rig stranger, watcher;
    private final List<Monster> monsters = new ArrayList<>();
    private final Map<UUID, Long> grace = new HashMap<>();
    private final Horror horror;
    private Location checkpoint;

    // active vote
    private Menu voteMenu;
    private final Map<UUID, Integer> votes = new HashMap<>();
    private long voteEnd;
    private Consumer<Integer> voteDone;
    private List<String> voteOptions;
    private String voteTitle;
    private boolean revoted;

    Game(Main plugin) {
        this.plugin = plugin;
        this.w = plugin.world;
        this.horror = new Horror(this, plugin.world);
        objective = Bukkit.createBossBar("", BarColor.WHITE, BarStyle.SOLID);
        timer = Bukkit.createBossBar("Vote", BarColor.RED, BarStyle.SOLID);
    }

    // ---------- helpers ----------
    private Location at(double x, double y, double z) { return new Location(w, x, y, z); }
    private Location at(double x, double y, double z, float yaw) { return new Location(w, x, y, z, yaw, 0); }
    private Location look(Location from, Location to) {
        Location l = from.clone();
        l.setDirection(to.toVector().subtract(from.toVector()));
        return l;
    }
    List<Player> players() {
        List<Player> out = new ArrayList<>();
        for (UUID id : members) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }
    boolean isMember(Player p) { return members.contains(p.getUniqueId()); }
    boolean isDowned(Player p) { return downed.containsKey(p.getUniqueId()); }
    void after(int ticks, Runnable r) { tasks.add(new Task(now + ticks, r)); }
    void sound(String name, Location l, float volume, float pitch) { w.playSound(l, name, SoundCategory.HOSTILE, volume, pitch); }
    private void soundAll(String name, float pitch) {
        for (Player p : players()) p.playSound(p.getLocation(), name, SoundCategory.MASTER, 1f, pitch);
    }
    private void sub(String text) {
        for (Player p : players()) p.sendTitle(" ", "§f" + text, 5, 60, 10);
    }
    private void say(String who, String text) {
        for (Player p : players()) p.sendMessage("§c" + who + "§7: §f" + text);
        sub(text.length() > 60 ? "§7" + who + " is speaking (see chat)" : text);
        soundAll("horror:voice", who.equals("Elias") ? 0.8f : 1.1f);
    }
    private void objective(String text) {
        objective.setTitle("§7OBJECTIVE  §f" + text);
        for (Player p : players()) {
            objective.addPlayer(p);
            p.sendMessage("§8» §7New objective: §f" + text);
        }
        soundAll("horror:objective", 1f);
    }

    // ---------- lobby ----------
    void menu(Player p) {
        Menu m = new Menu("§8NIGHT CALLER", 27, (pl, slot) -> {
            pl.closeInventory();
            switch (slot) {
                case 10 -> join(pl);
                case 12 -> start(pl);
                case 14 -> leave(pl);
                case 16 -> pl.sendMessage("§7Night Caller. A story about who you let in.");
                default -> {}
            }
        });
        List<String> names = players().stream().map(x -> "§7- " + x.getName()).toList();
        m.set(10, Material.OAK_DOOR, "§fJoin (" + members.size() + "/6)", names);
        m.set(12, Material.CLOCK, "§cStart game", List.of("§7Begins for everyone who joined"));
        m.set(14, Material.BARRIER, "§fLeave", List.of());
        m.set(16, Material.BOOK, "§fCredits", List.of());
        p.openInventory(m.getInventory());
    }

    void join(Player p) {
        if (running) { p.sendMessage("§cA game is already running."); return; }
        if (members.size() >= 6) { p.sendMessage("§cThe lobby is full."); return; }
        members.add(p.getUniqueId());
        String url = plugin.getConfig().getString("resource-pack-url", "");
        if (!url.isEmpty()) p.setResourcePack(url);
        p.setGameMode(GameMode.ADVENTURE);
        p.getInventory().clear();
        p.teleport(at(0.5, 65, 0.5));
        for (Player o : players()) o.sendMessage("§7" + p.getName() + " joined (" + members.size() + "/6). /horror start");
    }

    void leave(Player p) {
        if (!members.remove(p.getUniqueId())) return;
        downed.remove(p.getUniqueId());
        votes.remove(p.getUniqueId());
        release(p);
        objective.removePlayer(p);
        timer.removePlayer(p);
        p.getInventory().clear();
        p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
        if (members.isEmpty()) stop();
    }

    void stop() {
        for (Player p : players()) { release(p); p.closeInventory(); p.stopAllSounds(); }
        running = false;
        tasks.clear();
        downed.clear();
        clearSpots();
        voteMenu = null;
        votes.clear();
        objective.removeAll();
        timer.removeAll();
        if (stranger != null) stranger.remove();
        if (watcher != null) watcher.remove();
        clearMonsters();
        horror.reset();
        grace.clear();
        stranger = watcher = null;
        resetMap();
    }

    private void resetMap() {
        openDoor(-6, 65, 8, false);
        openDoor(5, 65, 55, false);
        for (int x = -2; x <= 2; x++) for (int y = 41; y <= 44; y++) w.getBlockAt(x, y, 142).setType(Material.IRON_BLOCK);
        lamps(false);
        hostLights(true);
    }

    private void openDoor(int x, int y, int z, boolean open) {
        var block = w.getBlockAt(x, y, z);
        if (block.getBlockData() instanceof Openable o) {
            o.setOpen(open);
            block.setBlockData(o);
            sound("horror:creak", block.getLocation(), 1.2f, 1f);
        }
    }

    private void lamps(boolean on) {
        for (int z = 102; z < 152; z += 8) {
            var b = w.getBlockAt(0, 45, z);
            if (b.getBlockData() instanceof Lightable l) { l.setLit(on); b.setBlockData(l, false); }
        }
    }

    private void hostLights(boolean on) {
        Material m = on ? Material.SEA_LANTERN : Material.GRAY_CONCRETE;
        w.getBlockAt(-6, 68, 13).setType(m);
        w.getBlockAt(-6, 72, 13).setType(m);
    }

    // ---------- interaction points ----------
    private void spot(Location l, String label, String icon, Consumer<Player> action) {
        Interaction i = w.spawn(l, Interaction.class, e -> {
            e.setInteractionWidth(1.2f);
            e.setInteractionHeight(1.6f);
            e.setPersistent(false);
        });
        ItemDisplay d = null;
        if (icon != null) d = w.spawn(l.clone().add(0, 0.6, 0), ItemDisplay.class, e -> {
            e.setItemStack(item(icon, label));
            e.setPersistent(false);
            e.setBillboard(Display.Billboard.VERTICAL);
            e.setBrightness(new Display.Brightness(9, 9));
        });
        spots.put(i, new Spot(label, action, d));
    }

    private void remove(String label) {
        spots.entrySet().removeIf(e -> {
            if (!e.getValue().label().equals(label)) return false;
            e.getKey().remove();
            if (e.getValue().icon() != null) e.getValue().icon().remove();
            return true;
        });
    }

    private void clearSpots() {
        spots.forEach((i, s) -> { i.remove(); if (s.icon() != null) s.icon().remove(); });
        spots.clear();
    }

    void interact(Player p, Interaction i) {
        Spot s = spots.get(i);
        if (s != null && !isDowned(p) && voteMenu == null) s.action().accept(p);
    }

    private ItemStack item(String model, String name) {
        ItemStack s = new ItemStack(Material.PAPER);
        ItemMeta m = s.getItemMeta();
        m.setItemModel(new NamespacedKey("horror", model));
        m.setDisplayName("§f" + name);
        s.setItemMeta(m);
        return s;
    }

    private void giveAll(ItemStack s) { for (Player p : players()) p.getInventory().addItem(s.clone()); }

    private void document(Player p, String title, String... pages) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta m = (BookMeta) book.getItemMeta();
        m.setTitle(title);
        m.setAuthor("unknown");
        for (String page : pages) m.addPage(page);
        book.setItemMeta(m);
        if (!p.getInventory().contains(book)) p.getInventory().addItem(book);
        p.openBook(book);
    }

    // ---------- voting / dialogue ----------
    private void ask(String title, Consumer<Integer> done, String... options) {
        revoted = false;
        openVote(title, Arrays.asList(options), done);
    }

    private void openVote(String title, List<String> options, Consumer<Integer> done) {
        voteTitle = title;
        voteOptions = options;
        voteDone = done;
        votes.clear();
        voteEnd = now + plugin.getConfig().getInt("vote-seconds", 20) * 20L;
        voteMenu = new Menu("§8" + title, 27, (p, slot) -> {
            int choice = slot - 10;
            if (choice % 2 != 0 || choice < 0 || choice / 2 >= options.size()) return;
            votes.put(p.getUniqueId(), choice / 2);
            p.closeInventory();
            for (Player o : players()) o.sendMessage("§8" + p.getName() + " chose: §7" + options.get(choice / 2));
        });
        for (int i = 0; i < options.size() && i < 4; i++)
            voteMenu.set(10 + i * 2, Material.PAPER, "§f" + options.get(i), List.of("§7Click to vote"));
        for (Player p : players()) { timer.addPlayer(p); p.openInventory(voteMenu.getInventory()); }
    }

    private void tickVote() {
        if (voteMenu == null) return;
        long total = plugin.getConfig().getInt("vote-seconds", 20) * 20L;
        timer.setProgress(Math.max(0, Math.min(1, (voteEnd - now) / (double) total)));
        if (now % 30 == 0) for (Player p : players())
            if (!votes.containsKey(p.getUniqueId()) && p.getOpenInventory().getTopInventory().getHolder() != voteMenu)
                p.openInventory(voteMenu.getInventory());
        if (now < voteEnd && votes.size() < players().size()) return;
        int[] count = new int[voteOptions.size()];
        votes.values().forEach(v -> count[v]++);
        int max = Arrays.stream(count).max().orElse(0);
        List<Integer> top = new ArrayList<>();
        for (int i = 0; i < count.length; i++) if (count[i] == max) top.add(i);
        var done = voteDone;
        var options = voteOptions;
        voteMenu = null;
        timer.removeAll();
        for (Player p : players()) p.closeInventory();
        if (top.size() > 1 && max > 0 && !revoted) {
            revoted = true;
            sub("§cTied. Vote again.");
            List<String> tied = top.stream().map(options::get).toList();
            openVote(voteTitle, tied, i -> done.accept(options.indexOf(tied.get(i))));
            return;
        }
        int result = max == 0 ? 0 : top.get(random.nextInt(top.size()));
        say("You", options.get(result));
        after(40, () -> done.accept(result));
    }

    // ---------- cameras ----------
    private void shot(Function<Player, Location> from, Function<Player, Location> to, int ticks) {
        shots.clear();
        shotStart = now;
        shotLength = ticks;
        for (Player p : players()) {
            Location a = from.apply(p);
            shots.put(p.getUniqueId(), new Shot(a, to.apply(p)));
            ItemDisplay cam = cameras.remove(p.getUniqueId());
            if (cam != null) cam.remove();
            p.setGameMode(GameMode.SPECTATOR);
            p.teleport(a);
            cam = w.spawn(a, ItemDisplay.class, e -> { e.setPersistent(false); e.setTeleportDuration(2); });
            cameras.put(p.getUniqueId(), cam);
        }
    }

    private void release(Player p) {
        ItemDisplay cam = cameras.remove(p.getUniqueId());
        shots.remove(p.getUniqueId());
        if (p.getGameMode() == GameMode.SPECTATOR) p.setSpectatorTarget(null);
        if (cam != null) cam.remove();
        p.setGameMode(GameMode.ADVENTURE);
    }

    private void tickCameras() {
        for (Player p : players()) {
            ItemDisplay cam = cameras.get(p.getUniqueId());
            Shot s = shots.get(p.getUniqueId());
            if (cam == null || s == null) continue;
            double t = Math.min(1, (now - shotStart) / (double) shotLength);
            t = t * t * (3 - 2 * t);
            Location l = s.a().clone().add(s.b().toVector().subtract(s.a().toVector()).multiply(t));
            l.setYaw((float) (s.a().getYaw() + wrap(s.b().getYaw() - s.a().getYaw()) * t));
            l.setPitch((float) (s.a().getPitch() + (s.b().getPitch() - s.a().getPitch()) * t));
            cam.teleport(l);
            if (p.getSpectatorTarget() != cam && now - shotStart > 2) p.setSpectatorTarget(cam);
        }
    }

    private float wrap(float a) { return ((a + 540) % 360) - 180; }

    // ---------- story ----------
    void start(Player who) {
        if (!isMember(who)) { who.sendMessage("§7Use /horror join first."); return; }
        if (running) return;
        running = true;
        trusted = true;
        hasKey = power = false;
        cards = 0;
        leverA = leverB = -999;
        resetMap();
        checkpoint = at(-5.5, 65, 12.5, 180);
        intro();
    }

    private int house(Player p) { return Math.max(0, new ArrayList<>(members).indexOf(p.getUniqueId())); }

    private Location window(Player p, double distance, double height) {
        int i = house(p);
        int[] h = Builder.HOUSES[i];
        double front = i < 3 ? h[1] - distance : h[1] + 11 + distance;
        return look(at(h[0] + 8, height, front), at(h[0] + 8, 71, i < 3 ? h[1] : h[1] + 11));
    }

    private Location bedside(Player p, double dx) {
        int[] h = Builder.HOUSES[house(p)];
        return look(at(h[0] + dx, 71.6, h[1] + 2.5), at(h[0] + 7, 70.5, h[1] + 5.5));
    }

    private void intro() {
        soundAll("horror:ambience", 1f);
        shot(p -> window(p, 18, 76), p -> window(p, 1.5, 71), 160);
        after(20, () -> sub("A quiet street. A Tuesday."));
        after(100, () -> {
            for (Player p : players()) {
                int i = house(p);
                int[] h = Builder.HOUSES[i];
                Location figure = at(h[0] + 2.5, 65, i < 3 ? h[1] - 3 : h[1] + 14);
                horror.ghost(figure, "still", 35, window(p, 18, 76));
            }
        });
        after(160, () -> {
            shot(p -> bedside(p, 2), p -> bedside(p, 3.5), 100);
            for (Player p : players()) p.sendTitle("§f11:47 PM", "", 10, 60, 20);
            soundAll("horror:tick", 1f);
        });
        after(265, () -> {
            Location cam = at(-5.5, 66.6, 14, 180);
            shot(p -> cam, p -> cam, 60);
            soundAll("horror:knock", 1f);
            sub("§7*Knock... knock... knock...*");
        });
        after(330, () -> say("Voice", "Hello? Is anyone home?"));
        after(420, () -> {
            soundAll("horror:knock", 0.9f);
            shot(p -> at(-5.5, 66.6, 14, 180), p -> at(-5.5, 66.6, 10, 180), 80);
        });
        after(510, () -> {
            int i = 0;
            for (Player p : players()) {
                release(p);
                p.teleport(at(-8.5 + i++, 65, 12.5, 180));
            }
            sub("You all heard it. Go to the door.");
            objective("Answer the front door");
            spot(at(-5.5, 65, 9.3), "Open the door", null, x -> meet());
        });
    }

    private void meet() {
        remove("Open the door");
        openDoor(-6, 65, 8, true);
        stranger = new Rig(at(-5.5, 65, 6.5, 0), "elias", 1f);
        objective("Speak to the stranger");
        after(20, () -> say("Elias", "Sorry to bother you this late."));
        after(80, () -> say("Elias", "I was wondering if you could help me with something."));
        after(150, () -> hub(false));
    }

    private void hub(boolean knowsName) {
        List<String> o = new ArrayList<>(List.of("What do you need?", knowsName ? "There's no house down there." : "Who are you?",
                "I'm not interested.", "What's going on?"));
        ask("What do you say?", i -> {
            if (i == 0) { say("Elias", "Another pair of hands. That's all."); after(80, this::decide); }
            else if (i == 1 && !knowsName) { say("Elias", "Elias. I live at the end of the road."); after(80, () -> hub(true)); }
            else if (i == 1) { say("Elias", "...Not any more."); after(80, this::decide); }
            else if (i == 2) { say("Elias", "I understand. Only, my brother is still out there."); after(90, this::decide); }
            else { say("Elias", "The lights at the old station came back on tonight."); after(90, this::decide); }
        }, o.toArray(new String[0]));
    }

    private void decide() {
        say("Elias", "I've been having some trouble nearby.");
        objective("Decide whether to help him");
        after(50, () -> ask("Your decision", i -> {
            if (i == 0) {
                say("Elias", "Thank you. The cabin, north through the trees.");
                after(80, () -> chapter1());
            } else if (i == 1) refuse();
            else questions();
        }, "Help him", "Refuse", "Ask more questions"));
    }

    private void questions() {
        ask("Ask him", i -> {
            if (i == 0) say("Elias", "Daniel. My brother. He worked underground.");
            else if (i == 1) say("Elias", "Because you opened the door.");
            else say("Elias", "I tried the police. He's still down there too.");
            after(100, () -> ask("Your decision", j -> {
                if (j == 0) { say("Elias", "Follow the path north."); after(70, this::chapter1); }
                else refuse();
            }, "Help him", "Refuse"));
        }, "Who is your brother?", "Why us?", "Why not call the police?");
    }

    private void refuse() {
        trusted = false;
        say("Elias", "That's all right. You'll come anyway.");
        after(80, () -> { stranger.remove(); stranger = null; openDoor(-6, 65, 8, false); });
        after(200, () -> {
            hostLights(false);
            soundAll("horror:sting", 1f);
            for (Player p : players()) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0));
        });
        after(280, () -> { sound("horror:creak", at(-5, 70, 13), 2f, 0.6f); sub("§7Someone is walking upstairs."); });
        after(360, () -> {
            objective("Check the note by the door");
            spot(at(-5.5, 65, 9.6), "Read the note", "note", p -> {
                remove("Read the note");
                document(p, "A note", "You said no.\n\nSo I went upstairs instead.\n\nCome to the cabin, north.\n\nYour spare key is already in the woods.");
                after(100, this::chapter1);
            });
        });
    }

    private void chapter1() {
        for (Player p : players()) p.sendTitle("§cCHAPTER I", "§7The Path", 10, 50, 20);
        openDoor(-6, 65, 8, true);
        if (stranger != null) { stranger.remove(); stranger = null; }
        watcher = new Rig(at(5.5, 65, 36, 180), "elias", 1f);
        objective("Find the cabin key near the path");
        spot(at(8.5, 65, 44.5), "Take the key", "key", p -> {
            remove("Take the key");
            hasKey = true;
            giveAll(item("key", "Cabin key"));
            objective("Unlock the cabin");
        });
        spot(at(5.5, 65, 54.4), "Unlock the cabin", null, p -> {
            if (!hasKey) { p.sendMessage("§7Locked. There is a key somewhere near the path."); return; }
            remove("Unlock the cabin");
            openDoor(5, 65, 55, true);
            checkpoint = at(5.5, 65, 57.5, 0);
            cabin();
        });
    }

    private void cabin() {
        objective("Search the cabin, then go below");
        spot(at(2.5, 65, 61.5), "Read the logbook", "note", p -> document(p, "Logbook",
                "DAY 1. Code digit: 4\n\nThe man arrived at night and asked for help. We let him in.",
                "He does not eat. He does not blink when he thinks we are not looking."));
        spot(at(5.5, 65, 60.5), "Climb down", null, p -> {
            Location hatch = at(5.5, 65, 60.5);
            if (players().stream().anyMatch(x -> x.getLocation().distance(hatch) > 6)) {
                p.sendMessage("§7Wait. Everyone needs to be here.");
                return;
            }
            chapter2();
        });
    }

    private void chapter2() {
        clearSpots();
        if (watcher != null) { watcher.remove(); watcher = null; }
        checkpoint = at(0.5, 41, 100.5, 0);
        for (Player p : players()) {
            p.teleport(checkpoint);
            p.sendTitle("§cCHAPTER II", "§7Below", 10, 50, 20);
        }
        soundAll("horror:drone", 1f);
        objective("Restore power: pull both breakers, quickly");
        spot(at(-9.5, 41, 109.5), "Pull breaker A", "lever", p -> breaker(true));
        spot(at(9.5, 41, 109.5), "Pull breaker B", "lever", p -> breaker(false));
    }

    private void breaker(boolean a) {
        if (a) leverA = now; else leverB = now;
        soundAll("horror:tick", 0.6f);
        int window = players().size() > 1 ? 60 : 240;
        if (Math.abs(leverA - leverB) > window) { sub("§7The other breaker, now!"); return; }
        power = true;
        clearSpots();
        lamps(true);
        soundAll("horror:sting", 0.8f);
        objective("Find 3 access cards and open the security door");
        double[][] c = {{9.5, 116.5}, {-9.5, 128.5}, {9.5, 135.5}};
        for (int i = 0; i < 3; i++) {
            String label = "Take access card " + (i + 1);
            spot(at(c[i][0], 41, c[i][1]), label, "card", p -> {
                remove(label);
                giveAll(item("card", "Access card"));
                sub("Access cards: " + (++cards) + "/3");
                soundAll("horror:bang", 0.7f);
                if (cards == 2) {
                    sub("§cSomething is on all fours. Crouch.");
                    after(60, () -> spawn(Monster.Kind.CRAWLER, 139.5, 102.5));
                }
            });
        }
        spot(at(6.5, 41, 110.5), "Read the incident report", "note", p -> document(p, "Incident report",
                "DAY 2. Code digit: 1\n\nSubject only passes a door if someone opens it for him."));
        spot(at(-6.5, 41, 130.5), "Read Daniel's note", "note", p -> document(p, "Daniel",
                "DAY 3. Code digit: 7\n\nI have no brother. Why does he keep saying I am his brother?"));
        spot(at(-1.5, 41, 141.3), "Use the keypad", "card", this::keypad);
        after(100, () -> spawn(Monster.Kind.HOLLOW, 138.5, 104.5));
        after(700, () -> spawn(Monster.Kind.STILL, 140.5, 101.5));
    }

    private void keypad(Player p) {
        if (cards < 3) { p.sendMessage("§7The keypad needs 3 access cards. (" + cards + "/3)"); return; }
        StringBuilder typed = new StringBuilder();
        Menu m = new Menu("§8Enter code (days 1-3)", 18, (pl, slot) -> {
            if (slot > 9) return;
            typed.append(slot);
            pl.playSound(pl.getLocation(), "horror:tick", 1f, 1.8f);
            if (typed.length() < 3) return;
            pl.closeInventory();
            if (typed.toString().equals("417")) unlock();
            else { sound("horror:scream", at(0.5, 42, 120), 3f, 0.7f); pl.sendMessage("§cWrong code."); }
        });
        for (int i = 0; i < 10; i++) m.set(i, Material.STONE_BUTTON, "§f" + i, List.of());
        p.openInventory(m.getInventory());
    }

    private void unlock() {
        remove("Use the keypad");
        for (int x = -2; x <= 2; x++) for (int y = 41; y <= 44; y++) w.getBlockAt(x, y, 142).setType(Material.AIR);
        soundAll("horror:creak", 0.5f);
        objective("Find out what happened to Daniel");
        spot(at(0.5, 41, 147.5), "Play the recording", "tape", p -> finale());
    }

    private void finale() {
        remove("Play the recording");
        clearMonsters();
        checkpoint = at(0.5, 41, 145.5, 0);
        say("Daniel (tape)", "If Elias asked for your help, do not open the last door.");
        after(90, () -> say("Daniel (tape)", "He cannot open it himself. That is why he needs hands."));
        after(190, () -> {
            soundAll("horror:sting", 1f);
            lamps(false);
            stranger = new Rig(at(0.5, 41, 149.5, 180), "elias", 1.1f);
        });
        after(230, () -> say("Elias", "You've come so far. Just one more door."));
        after(320, () -> ask("The last door", i -> {
            if (i == 0) letIn(); else escape();
        }, "Open it for him", "Seal the chamber"));
    }

    private void escape() {
        say("Elias", "NO.");
        stranger.remove();
        stranger = null;
        soundAll("horror:scream", 0.8f);
        lamps(true);
        objective("RUN. Get everyone back to the ladder");
        checkpoint = at(0.5, 41, 140.5, 180);
        for (Player p : players()) p.teleport(at(0.5, 41, 141, 180));
        after(60, () -> spawn(Monster.Kind.HOLLOW, 150.5, 101.5));
        after(120, () -> spawn(Monster.Kind.CRAWLER, 150.5, 101.5));
        spot(at(0.5, 41, 99.5), "Escape", null, p -> {
            if (players().stream().anyMatch(x -> x.getLocation().getZ() > 106)) {
                p.sendMessage("§7Not without the others.");
                return;
            }
            if (trusted) ending("THE KEEPERS", "The door stays shut. For now.");
            else ending("THE ONE WHO SAID NO", "You refused him twice. He will not ask again.");
        });
    }

    private void letIn() {
        stranger.remove();
        stranger = null;
        soundAll("horror:drone", 0.6f);
        for (Player p : players()) p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 80, 0));
        after(80, () -> {
            openDoor(-6, 65, 8, false);
            shot(p -> at(-5.5, 66.6, 14, 180), p -> at(-5.5, 66.6, 11, 180), 120);
            soundAll("horror:knock", 0.7f);
        });
        after(150, () -> say("Voice", "Hello? I'm home."));
        after(240, () -> ending("LET IN", "Someone else will answer the door."));
    }

    private void ending(String name, String line) {
        for (Player p : players()) {
            p.sendTitle("§cENDING: " + name, "§7" + line, 20, 120, 40);
            p.sendMessage("§7Replay with §f/horror §7→ Join → Start.");
        }
        remove("Escape");
        tasks.clear();
        clearMonsters();
        after(180, () -> { List<Player> all = players(); stop(); all.forEach(p -> p.teleport(at(0.5, 65, 0.5))); });
    }

    // ---------- monsters ----------
    private void spawn(Monster.Kind kind, double fromZ, double toZ) {
        monsters.add(new Monster(this, kind, List.of(at(0.5, 41, fromZ), at(0.5, 41, toZ)),
                plugin.getConfig().getDouble("monster-speed", 0.23)));
    }

    private void clearMonsters() {
        monsters.forEach(Monster::remove);
        monsters.clear();
    }

    boolean isSafe(Player p) { return isDowned(p) || grace.getOrDefault(p.getUniqueId(), 0L) > now; }

    // ---------- downed / respawn ----------
    void down(Player p, String killer) {
        if (isSafe(p)) return;
        Horror.jumpscare(p, killer);
        downed.put(p.getUniqueId(), 100);
        after(24, () -> p.sendTitle("§4YOU WERE TAKEN", "§7Returning soon", 5, 60, 20));
        p.setGameMode(GameMode.SPECTATOR);
        monsters.forEach(Monster::reset);
    }

    // ---------- loop ----------
    void tick() {
        now++;
        if (now % 100 == 1) { w.setTime(18000); w.setStorm(false); }
        if (members.isEmpty()) return;
        List<Task> due = tasks.stream().filter(t -> t.at() <= now).toList();
        tasks.removeAll(due);
        due.forEach(t -> t.run().run());
        tickCameras();
        tickVote();
        for (UUID id : new ArrayList<>(downed.keySet())) {
            if (downed.merge(id, -1, Integer::sum) > 0) continue;
            downed.remove(id);
            Player p = Bukkit.getPlayer(id);
            if (p != null) { p.setGameMode(GameMode.ADVENTURE); p.teleport(checkpoint); grace.put(id, now + 80); }
        }
        if (running) for (Player p : players())
            if (p.getLocation().getY() < 30) p.teleport(checkpoint);
        monsters.forEach(Monster::tick);
        if (running && cameras.isEmpty() && voteMenu == null) horror.tick();
        if (watcher != null) for (Player p : players())
            if (p.getLocation().distance(watcher.loc) < 9) {
                watcher.remove();
                watcher = null;
                p.playSound(p.getLocation(), "horror:whisper", 1f, 1f);
                break;
            }
        if (now % 5 == 0) prompts();
        if (running && cameras.isEmpty() && now % 240 == 0 && random.nextBoolean() && power) { lamps(false); after(15, () -> lamps(true)); }
    }

    private void prompts() {
        for (Player p : players()) {
            if (p.getGameMode() != GameMode.ADVENTURE) continue;
            var eye = p.getEyeLocation();
            RayTraceResult r = w.rayTraceEntities(eye, eye.getDirection(), 3.5, 0.2, e -> spots.containsKey(e));
            if (r != null && r.getHitEntity() != null)
                p.spigot().sendMessage(ChatMessageType.ACTION_BAR,
                        TextComponent.fromLegacyText("§f[Right-click] §7" + spots.get(r.getHitEntity()).label()));
        }
    }
}
