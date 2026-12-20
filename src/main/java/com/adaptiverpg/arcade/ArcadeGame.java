package com.adaptiverpg.arcade;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/** Reruntuhan Bara: jelajah empat negeri, buka peti, kalahkan penjaganya. */
public final class ArcadeGame extends JPanel {
    static final int W = 960, H = 640, WW = 2400, WH = 1600, T = 48;

    record Biome(String name, String boss, Color a, Color b, Color deco, Color rock, Color light, Color mob, Color air) {}
    static Color c(int hex) { return new Color(hex); }
    static final Biome[] BIOMES = {
        new Biome("Gurun Senja", "Raja Pasir", c(0xD9B26A), c(0xD1A75F), c(0xB98D48), c(0x8C5A3C), c(0xC28A5C), c(0x6E9B3A), c(0xF5DEA0)),
        new Biome("Padang Es", "Titan Beku", c(0xCFE6F2), c(0xC2DCEC), c(0x9CC3DD), c(0x5E8FB8), c(0xEAF8FF), c(0x5A6FD0), c(0xFFFFFF)),
        new Biome("Atlantis", "Penjaga Palung", c(0x145566), c(0x104A5A), c(0x2A8C8A), c(0x6D5B8C), c(0xE58AA8), c(0x3FD0B0), c(0xA8F0FF)),
        new Biome("Gunung Berapi", "Naga Magma", c(0x33232A), c(0x2D1E24), c(0xE0571E), c(0x1A1216), c(0x6B3A34), c(0xD8402A), c(0xFFB03A))
    };

    record Gun(String name, int dmg, int cost, int delay, int pellets, int price, Color color) {}
    // pellets 0 = senjata jarak dekat
    static final Gun[] GUNS = {
        new Gun("Ketapel Bara", 4, 0, 16, 1, 0, c(0xFF9A2E)),
        new Gun("Pedang Fajar", 14, 0, 18, 0, 35, c(0xFFF2B0)),
        new Gun("Busur Embun", 9, 1, 18, 1, 30, c(0x60E8FF)),
        new Gun("Penyembur Biji", 4, 1, 7, 1, 45, c(0x8CFF5A)),
        new Gun("Kipas Duri", 5, 3, 24, 5, 60, c(0xFF7AC8)),
        new Gun("Tongkat Petir", 24, 4, 28, 1, 90, c(0xFFE93A))
    };

    static final String[] HERO = {
        "....KKKK....", "...KTTTTK...", "..KTTTTTTK..", "..KTSSSSTK..", "..KTSKSKSK..", "..KTSSSSSK..",
        ".KRRRRRRRK..", "KTTTTYYTTTK.", "KTKTTTTTTKTK", ".K.KTTTTK.K.", "...KBKKBK...", "...KK..KK..."};
    static final String[] SLIME = {
        "............", "....KKKK....", "..KKMMMMKK..", ".KMMWWMMMMK.", ".KMWMMMMMMK.", "KMMKWMMKWMMK",
        "KMMKKMMKKMMK", "KMMMMMMMMMMK", "KMMMKKKKMMMK", "KMMMMMMMMMMK", ".KKMMMMMMKK.", "...KKKKKK..."};
    static final String[] HORN = {
        "K..........K", "KWK......KWK", ".KWKKKKKKWK.", "..KMMMMMMK..", ".KMMMMMMMMK.", ".KMYKMMKYMK.",
        ".KMMMMMMMMK.", "KKMKWKWKKMKK", "KMKMKKKKMKMK", "KK.KMMMMK.KK", "...KMKKMK...", "..KKK..KKK.."};
    static final String[] CHEST = {
        "............", "............", "..KKKKKKKK..", ".KBBBBBBBBK.", "KBYBBBBBBYBK", "KBYBBBBBBYBK",
        "KKKKKYYKKKKK", "KBYBKYYKBYBK", "KBYBBKKBBYBK", "KBYBBBBBBYBK", "KKKKKKKKKKKK", "............"};

    static final class Mob { double x, y; int hp, max, r, cd; boolean boss, horn; }
    static final class Shot { double x, y, vx, vy; int dmg, life = 120; boolean enemy; Color color; }
    record Item(double x, double y, String kind, int gun, int price) {}

    private final Random rng = new Random();
    private final Set<Integer> keys = new HashSet<>();
    private final List<Mob> mobs = new ArrayList<>();
    private final List<Shot> shots = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private final List<Rectangle> rocks = new ArrayList<>();
    private double px, py, walked, aim;
    private int hp, shield, energy, coins, potions, gun, stage, kills, goal, cd, safe, calm, mx, my, tick, swing, msgTime;
    private boolean firing, bossOut, portal, dead, won;
    private String msg = "";
    private Point gate = new Point();

    private ArcadeGame() {
        setPreferredSize(new Dimension(W, H));
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                int k = e.getKeyCode();
                keys.add(k);
                if (k == KeyEvent.VK_E) interact();
                if (k == KeyEvent.VK_Q && potions > 0 && hp < 8) { potions--; hp = Math.min(8, hp + 3); }
                if (k == KeyEvent.VK_R && (dead || won)) reset();
            }
            @Override public void keyReleased(KeyEvent e) { keys.remove(e.getKeyCode()); }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { firing = true; mouseMoved(e); }
            @Override public void mouseReleased(MouseEvent e) { firing = false; }
            @Override public void mouseMoved(MouseEvent e) { mx = e.getX(); my = e.getY(); }
            @Override public void mouseDragged(MouseEvent e) { mouseMoved(e); }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { keys.clear(); firing = false; }
        });
        reset();
        new javax.swing.Timer(16, e -> { update(); repaint(); }).start();
    }

    private void reset() {
        hp = 8; shield = 4; energy = 120; coins = 20; potions = 1; gun = 0; stage = 0;
        dead = won = false;
        keys.clear();
        load();
    }

    private void load() {
        mobs.clear(); shots.clear(); items.clear(); rocks.clear();
        px = 200; py = WH / 2.0; safe = 90; kills = 0; walked = 0; bossOut = portal = false;
        goal = 14 + stage * 4;
        for (int i = 0; i < 70; i++) {
            Rectangle r = new Rectangle(380 + rng.nextInt(WW - 500), 80 + rng.nextInt(WH - 200), 48, 48);
            rocks.add(r);
        }
        for (int i = 0; i < goal + 6; i++) spawn(false);
        for (int i = 0; i < 10; i++) {
            double x, y;
            do { x = 300 + rng.nextInt(WW - 400); y = 100 + rng.nextInt(WH - 200); } while (blocked(x, y, 24));
            items.add(new Item(x, y, "chest", 0, 0));
        }
        // Lapak pedagang di dekat titik awal
        int w = 1 + rng.nextInt(5);
        items.add(new Item(150, py - 150, "potion", 0, 15));
        items.add(new Item(300, py - 150, "energy", 0, 10));
        items.add(new Item(450, py - 150, "gun", w, GUNS[w].price()));
        rocks.removeIf(r -> r.intersects(80, py - 220, 460, 300));
        say("Stage " + (stage + 1) + ": " + BIOMES[stage].name());
    }

    private void say(String s) { msg = s; msgTime = 180; }

    private void spawn(boolean boss) {
        Mob m = new Mob();
        m.boss = boss;
        m.horn = boss || rng.nextInt(3) == 0;
        m.r = boss ? 54 : 18;
        m.hp = m.max = boss ? 220 + 120 * stage : 10 + 5 * stage + (m.horn ? 8 : 0);
        do {
            m.x = 80 + rng.nextInt(WW - 160); m.y = 80 + rng.nextInt(WH - 160);
        } while (blocked(m.x, m.y, m.r) || Math.hypot(m.x - px, m.y - py) < (boss ? 350 : 500)
                || boss && Math.hypot(m.x - px, m.y - py) > 600);
        m.cd = 60 + rng.nextInt(60);
        mobs.add(m);
    }

    private boolean blocked(double x, double y, int r) {
        if (x < r || y < r || x > WW - r || y > WH - r) return true;
        for (Rectangle k : rocks) if (k.intersects(x - r, y - r, 2 * r, 2 * r)) return true;
        return false;
    }

    private int camX() { return (int) Math.max(0, Math.min(WW - W, px - W / 2.0)); }
    private int camY() { return (int) Math.max(0, Math.min(WH - H, py - H / 2.0)); }

    private void shoot(double x, double y, double a, double speed, int dmg, boolean enemy, Color color) {
        Shot s = new Shot();
        s.x = x; s.y = y; s.vx = Math.cos(a) * speed; s.vy = Math.sin(a) * speed;
        s.dmg = dmg; s.enemy = enemy; s.color = color;
        shots.add(s);
    }

    private void attack() {
        Gun g = GUNS[energy >= GUNS[gun].cost() ? gun : 0];
        energy -= g.cost();
        cd = g.delay();
        if (g.pellets() == 0) {
            swing = 10;
            for (Mob m : mobs) {
                double d = Math.atan2(m.y - py, m.x - px) - aim;
                if (Math.hypot(m.x - px, m.y - py) < 90 + m.r && Math.cos(d) > 0.2) m.hp -= g.dmg();
            }
            shots.removeIf(s -> s.enemy && Math.hypot(s.x - px, s.y - py) < 90);
        }
        for (int i = 0; i < g.pellets(); i++)
            shoot(px, py, aim + (i - (g.pellets() - 1) / 2.0) * 0.16, 11, g.dmg(), false, g.color());
    }

    private void update() {
        tick++;
        if (dead || won) return;
        aim = Math.atan2(my + camY() - py, mx + camX() - px);
        double dx = (keys.contains(KeyEvent.VK_D) ? 1 : 0) - (keys.contains(KeyEvent.VK_A) ? 1 : 0);
        double dy = (keys.contains(KeyEvent.VK_S) ? 1 : 0) - (keys.contains(KeyEvent.VK_W) ? 1 : 0);
        double len = Math.max(1, Math.hypot(dx, dy)), ox = px, oy = py;
        if (!blocked(px + dx / len * 4.5, py, 14)) px += dx / len * 4.5;
        if (!blocked(px, py + dy / len * 4.5, 14)) py += dy / len * 4.5;
        walked += Math.hypot(px - ox, py - oy);
        if (walked > 900) {
            // Hadiah perjalanan: peti baru muncul di dekat pemain
            double x = px + rng.nextInt(401) - 200, y = py + rng.nextInt(401) - 200;
            if (!blocked(x, y, 24)) { items.add(new Item(x, y, "chest", 0, 0)); walked = 0; say("Ada peti muncul!"); }
        }
        if (cd > 0) cd--;
        if (safe > 0) safe--;
        if (swing > 0) swing--;
        if (msgTime > 0) msgTime--;
        if (++calm > 180 && calm % 45 == 0 && shield < 4) shield++;
        if (firing && cd == 0) attack();

        for (Mob m : mobs) {
            double dist = Math.hypot(px - m.x, py - m.y);
            if (dist > (m.boss ? 900 : 430) && m.hp == m.max) continue;
            double a = Math.atan2(py - m.y, px - m.x), sp = m.boss ? 1.2 : 1.3 + stage * 0.2;
            if (!blocked(m.x + Math.cos(a) * sp, m.y, m.r)) m.x += Math.cos(a) * sp;
            if (!blocked(m.x, m.y + Math.sin(a) * sp, m.r)) m.y += Math.sin(a) * sp;
            if (--m.cd <= 0) {
                m.cd = m.boss ? 55 : 110 + rng.nextInt(60);
                int n = m.boss ? 10 + stage * 3 : m.horn ? 3 : 1;
                for (int i = 0; i < n; i++)
                    shoot(m.x, m.y, m.boss ? a + i * Math.PI * 2 / n : a + (i - n / 2) * 0.25,
                            3.5 + stage * 0.3, 1, true, c(0xFF3B5C));
            }
            if (dist < m.r + 14) hurt();
        }

        for (Iterator<Shot> it = shots.iterator(); it.hasNext(); ) {
            Shot s = it.next();
            s.x += s.vx; s.y += s.vy;
            boolean gone = --s.life <= 0 || blocked(s.x, s.y, 4);
            if (s.enemy) {
                if (Math.hypot(px - s.x, py - s.y) < 18) { hurt(); gone = true; }
            } else {
                for (Mob m : mobs)
                    if (m.hp > 0 && Math.hypot(m.x - s.x, m.y - s.y) < m.r + 5) { m.hp -= s.dmg; gone = true; break; }
            }
            if (gone) it.remove();
        }

        for (Iterator<Mob> it = mobs.iterator(); it.hasNext(); ) {
            Mob m = it.next();
            if (m.hp > 0) continue;
            it.remove();
            coins += m.boss ? 50 : 4;
            energy = Math.min(120, energy + 8);
            if (m.boss) {
                portal = true; gate = new Point((int) m.x, (int) m.y);
                say(BIOMES[stage].boss() + " tumbang! Masuk ke portal.");
            } else kills++;
        }
        if (!bossOut && kills >= goal) { bossOut = true; spawn(true); say(BIOMES[stage].boss() + " bangkit!"); }
        if (portal && Math.hypot(px - gate.x, py - gate.y) < 30) {
            if (stage < BIOMES.length - 1) { stage++; hp = Math.min(8, hp + 2); load(); }
            else won = true;
        }
    }

    private void hurt() {
        if (safe > 0) return;
        safe = 45; calm = 0;
        if (shield > 0) shield--; else hp--;
        if (hp <= 0) dead = true;
    }

    private Item near() {
        for (Item i : items) if (Math.hypot(px - i.x(), py - i.y()) < 52) return i;
        return null;
    }

    private void interact() {
        Item i = near();
        if (i == null || dead) return;
        if (coins < i.price()) { say("Koin kurang"); return; }
        coins -= i.price();
        items.remove(i);
        switch (i.kind()) {
            case "potion" -> { potions++; say("Dapat ramuan darah"); }
            case "energy" -> { energy = 120; say("Energi penuh"); }
            case "gun" -> {
                if (gun != i.gun()) items.add(new Item(px, py + 40, "gun", gun, 0));
                gun = i.gun(); say("Memakai " + GUNS[gun].name());
            }
            default -> {
                int bonus = 8 + rng.nextInt(15), roll = rng.nextInt(3);
                coins += bonus;
                String kind = roll == 0 ? "potion" : roll == 1 ? "energy" : "gun";
                items.add(new Item(i.x(), i.y() + 50, kind, 1 + rng.nextInt(5), 0));
                say("Peti: +" + bonus + " koin dan satu hadiah!");
            }
        }
    }

    private void sprite(Graphics2D g, String[] art, double x, double y, int s, boolean flip, Color main) {
        g.setColor(new Color(0, 0, 0, 60));
        g.fillOval((int) x - 5 * s, (int) y + 4 * s, 10 * s, 3 * s);
        for (int r = 0; r < art.length; r++)
            for (int k = 0; k < art[r].length(); k++) {
                char ch = art[r].charAt(flip ? art[r].length() - 1 - k : k);
                if (ch == '.') continue;
                g.setColor(switch (ch) {
                    case 'K' -> c(0x1B1420); case 'T' -> c(0x1F9C9A); case 'S' -> c(0xFFD6A8);
                    case 'R' -> c(0xD93B4A); case 'Y' -> c(0xFFD23F); case 'B' -> c(0x9A5B2E);
                    case 'W' -> Color.WHITE; default -> main;
                });
                g.fillRect((int) x - 6 * s + k * s, (int) y - 6 * s + r * s, s, s);
            }
    }

    private void bar(Graphics2D g, int y, String label, int v, int max, Color color) {
        g.setColor(c(0x222030)); g.fillRoundRect(16, y, 180, 18, 9, 9);
        g.setColor(color); g.fillRoundRect(16, y, 180 * Math.max(0, v) / max, 18, 9, 9);
        g.setColor(Color.WHITE); g.drawString(label + " " + v + "/" + max, 24, y + 13);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        Biome b = BIOMES[stage];
        int cx = camX(), cy = camY();
        g.translate(-cx, -cy);
        for (int tx = cx / T; tx <= (cx + W) / T; tx++)
            for (int ty = cy / T; ty <= (cy + H) / T; ty++) {
                int x = tx * T, y = ty * T, h = Math.floorMod(tx * 73 + ty * 151 + tx * ty * 7, 29);
                g.setColor((tx + ty) % 2 == 0 ? b.a() : b.b()); g.fillRect(x, y, T, T);
                g.setColor(b.deco());
                if (h < 4) { g.fillRect(x + 10 + h * 5, y + 20, 12, 4); g.fillRect(x + 16 + h * 5, y + 16, 4, 4); }
                else if (h == 5) { g.fillRect(x + 20, y + 14, 6, 22); g.fillRect(x + 12, y + 20, 8, 5); g.fillRect(x + 26, y + 26, 8, 5); }
            }
        for (Rectangle k : rocks) {
            g.setColor(new Color(0, 0, 0, 70)); g.fillOval(k.x - 4, k.y + 34, 58, 20);
            g.setColor(b.rock()); g.fillPolygon(new int[]{k.x, k.x + 10, k.x + 34, k.x + 48}, new int[]{k.y + 46, k.y + 6, k.y, k.y + 46}, 4);
            g.setColor(b.light()); g.fillPolygon(new int[]{k.x + 10, k.x + 34, k.x + 22}, new int[]{k.y + 6, k.y, k.y + 30}, 3);
        }
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        for (Item i : items) {
            int x = (int) i.x(), y = (int) i.y() + (i.kind().equals("chest") ? 0 : (int) (Math.sin(tick / 12.0) * 4));
            Gun w = GUNS[i.gun()];
            if (i.kind().equals("chest")) sprite(g, CHEST, x, y, 4, false, Color.WHITE);
            else {
                g.setColor(new Color(255, 255, 255, 60)); g.fillOval(x - 20, y - 20, 40, 40);
                g.setColor(i.kind().equals("potion") ? c(0xFF3B5C) : i.kind().equals("energy") ? c(0x3AA0FF) : w.color());
                if (i.kind().equals("gun")) { g.fillRect(x - 14, y - 4, 28, 8); g.fillRect(x - 10, y, 7, 12); }
                else { g.fillOval(x - 10, y - 6, 20, 20); g.fillRect(x - 4, y - 14, 8, 10); }
                g.setColor(Color.BLACK);
                String label = i.kind().equals("gun") ? w.name() : i.kind().equals("potion") ? "Ramuan darah" : "Kristal energi";
                if (i.price() > 0) label += " (" + i.price() + ")";
                g.drawString(label, x - 39, y - 23); g.setColor(Color.WHITE); g.drawString(label, x - 40, y - 24);
            }
        }
        if (portal) for (int i = 0; i < 5; i++) {
            int r = 40 - i * 8 + (int) (Math.sin(tick / 8.0 + i) * 3);
            g.setColor(i % 2 == 0 ? c(0x8A4BFF) : c(0x60E8FF)); g.fillOval(gate.x - r, gate.y - r, r * 2, r * 2);
        }
        for (Mob m : mobs) {
            int x = (int) m.x, y = (int) m.y + (int) (Math.sin(tick / 9.0 + m.max + m.cd / 20.0) * 2);
            sprite(g, m.horn ? HORN : SLIME, x, y, m.boss ? 10 : 3, px < m.x, b.mob());
            g.setColor(Color.BLACK); g.fillRect(x - m.r, y - m.r - 12, 2 * m.r, 6);
            g.setColor(c(0xFF3B5C)); g.fillRect(x - m.r, y - m.r - 12, 2 * m.r * Math.max(0, m.hp) / m.max, 6);
        }
        Gun w = GUNS[gun];
        if (safe % 8 < 5) sprite(g, HERO, px, py, 3, Math.cos(aim) < 0, Color.WHITE);
        Graphics2D hand = (Graphics2D) g.create();
        hand.translate(px, py + 6);
        hand.rotate(aim + (swing > 0 ? (swing - 5) * 0.25 : 0));
        hand.setColor(w.color());
        hand.fillRect(12, -3, w.pellets() == 0 ? 34 : 20, 6);
        hand.dispose();
        if (swing > 0) {
            g.setColor(new Color(255, 245, 180, 120));
            g.fillArc((int) px - 90, (int) py - 90, 180, 180, (int) -Math.toDegrees(aim) - 70, 140);
        }
        for (Shot s : shots) {
            g.setColor(s.color); g.fillOval((int) s.x - 7, (int) s.y - 7, 14, 14);
            g.setColor(Color.WHITE); g.fillOval((int) s.x - 3, (int) s.y - 3, 6, 6);
        }
        g.translate(cx, cy);
        // Partikel cuaca: pasir, salju, gelembung, bara
        g.setColor(b.air());
        for (int i = 0; i < 60; i++) {
            int x = Math.floorMod(i * 167 + (stage == 0 ? tick * 5 : stage == 1 ? tick / 2 : 0), W);
            int y = Math.floorMod(i * 97 + (stage == 1 ? tick : stage >= 2 ? -tick : 0), H);
            if (stage == 2) g.drawOval(x, y, 6, 6); else g.fillRect(x, y, stage == 0 ? 8 : 4, stage == 0 ? 2 : 4);
        }
        bar(g, 14, "Darah", hp, 8, c(0xD93B4A));
        bar(g, 38, "Perisai", shield, 4, c(0x8890A8));
        bar(g, 62, "Energi", energy, 120, c(0x2D7FE0));
        g.setColor(new Color(20, 16, 30, 190));
        g.fillRoundRect(16, H - 40, 650, 28, 12, 12);
        g.fillRect(W - 176, 14, 160, 107);
        g.setColor(Color.WHITE);
        g.drawString("Koin " + coins + "   Ramuan [Q] " + potions + "   " + w.name() + "   " + b.name()
                + "   Musuh " + Math.min(kills, goal) + "/" + goal, 28, H - 21);
        // Peta mini: putih = kamu, kuning = peti, merah = bos, ungu = portal
        g.fillRect(W - 176 + (int) px / 15 - 2, 14 + (int) py / 15 - 2, 5, 5);
        g.setColor(Color.YELLOW);
        for (Item i : items) if (i.kind().equals("chest")) g.fillRect(W - 176 + (int) i.x() / 15, 14 + (int) i.y() / 15, 3, 3);
        g.setColor(Color.RED);
        for (Mob m : mobs) if (m.boss) g.fillRect(W - 180 + (int) m.x / 15, 10 + (int) m.y / 15, 8, 8);
        if (portal) { g.setColor(c(0xC080FF)); g.fillOval(W - 180 + gate.x / 15, 10 + gate.y / 15, 9, 9); }
        g.setColor(Color.WHITE);
        if (near() != null) g.drawString("Tekan E", W / 2 - 24, H - 60);
        g.setFont(new Font("SansSerif", Font.BOLD, 24));
        String big = dead ? "Kamu gugur. Tekan R" : won ? "Semua negeri selamat! Tekan R" : msgTime > 0 ? msg : "";
        int bx = (W - g.getFontMetrics().stringWidth(big)) / 2;
        g.setColor(Color.BLACK); g.drawString(big, bx + 2, 142);
        g.setColor(Color.WHITE); g.drawString(big, bx, 140);
        g.dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Reruntuhan Bara");
            ArcadeGame game = new ArcadeGame();
            f.add(game); f.pack(); f.setResizable(false);
            f.setLocationRelativeTo(null);
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setVisible(true);
            game.requestFocusInWindow();
        });
    }
}
