package me.siren;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.*;

import java.util.*;

public class SirenHead extends JavaPlugin {
    // тип части тела
    private static final int BODY = 0, LEG = 1, ARM = 2, MOUTH = 3;

    private record Part(BlockDisplay view, int type, float side, float x, float y, float z,
                        float w, float h, float d, float pivot) {}

    private static class Beast {
        Husk body;
        boolean shy;
        List<Part> parts = new ArrayList<>();
        Location last;
        Player target;
        int rage;      // тики с момента, когда увидели лицо
        float walk;
        float stride, lean, turn; // сглаженные значения анимации
    }

    private final List<Beast> beasts = new ArrayList<>();
    private int ticks;

    @Override
    public void onEnable() {
        getServer().getScheduler().runTaskTimer(this, this::update, 1, 1);
    }

    @Override
    public void onDisable() {
        removeAll();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length != 1) return false;
        boolean shy = cmd.getName().equalsIgnoreCase("skromnik");
        if (args[0].equalsIgnoreCase("remove")) {
            beasts.removeIf(b -> {
                if (b.shy != shy) return false;
                b.body.remove();
                b.parts.forEach(part -> part.view().remove());
                return true;
            });
            sender.sendMessage(shy ? "Скромник удалён" : "Сиреноголовый удалён");
            return true;
        }
        if (args[0].equalsIgnoreCase("spawn") && sender instanceof Player p) {
            Vector dir = p.getLocation().getDirection().setY(0).normalize();
            Location loc = p.getLocation().add(dir.multiply(10));
            loc.setDirection(p.getLocation().toVector().subtract(loc.toVector()));
            loc.setPitch(0);
            spawn(loc, shy);
            return true;
        }
        return false;
    }

    private void spawn(Location loc, boolean shy) {
        Beast b = new Beast();
        b.shy = shy;
        b.last = loc.clone();
        b.body = loc.getWorld().spawn(loc, Husk.class, h -> {
            h.setAdult();
            h.setInvisible(true);
            h.setSilent(true);
            h.setPersistent(false);
            h.setRemoveWhenFarAway(false);
            h.getEquipment().clear();
            h.setCanPickupItems(false);
            h.getAttribute(Attribute.SCALE).setBaseValue(shy ? 1.6 : 4.0);
            h.getAttribute(Attribute.MAX_HEALTH).setBaseValue(300);
            h.setHealth(300);
            h.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(8);
            h.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.2);
            h.getAttribute(Attribute.FOLLOW_RANGE).setBaseValue(48);
            if (shy) {
                h.setAware(false);
                h.setInvulnerable(true);
            }
        });

        Material bone = Material.BONE_BLOCK, dark = Material.BLACK_CONCRETE;
        if (shy) {
            for (int s = -1; s <= 1; s += 2) {
                float leg = s * 0.17f, arm = s * 0.36f;
                add(b, loc, bone, LEG, -s, leg, 0.05f, 0f, 0.09f, 1.45f, 0.09f, 1.5f);   // нога
                add(b, loc, bone, LEG, -s, leg, 0.72f, 0f, 0.17f, 0.14f, 0.17f, 1.5f);   // колено
                add(b, loc, bone, LEG, -s, leg, 0f, 0f, 0.15f, 0.07f, 0.3f, 1.5f);       // стопа
                add(b, loc, bone, ARM, s, arm, 0.75f, 0f, 0.08f, 1.65f, 0.08f, 2.4f);    // рука
                add(b, loc, bone, ARM, s, arm, 2.33f, 0f, 0.16f, 0.14f, 0.16f, 2.4f);    // плечо
                add(b, loc, bone, ARM, s, arm, 1.5f, 0f, 0.14f, 0.12f, 0.14f, 2.4f);     // локоть
                add(b, loc, bone, ARM, s, arm, 0.65f, 0f, 0.16f, 0.12f, 0.08f, 2.4f);    // кисть
                for (int f = -1; f <= 1; f++)
                    add(b, loc, bone, ARM, s, arm + f * 0.06f, 0.35f, 0f, 0.03f, 0.3f, 0.03f, 2.4f);
            }
            add(b, loc, bone, BODY, 0, 0f, 1.45f, 0f, 0.44f, 0.14f, 0.2f, 0f);           // таз
            for (int i = 0; i < 8; i++)                                                  // позвоночник
                add(b, loc, bone, BODY, 0, 0f, 1.6f + i * 0.125f, -0.1f, 0.11f, 0.09f, 0.11f, 0f);
            for (int i = 0; i < 5; i++) {                                                // рёбра
                float y = 1.85f + i * 0.13f, w = 0.4f + i * 0.03f;
                add(b, loc, bone, BODY, 0, 0f, y, 0.13f, w, 0.045f, 0.045f, 0f);
                add(b, loc, bone, BODY, 0, -w / 2, y, 0.02f, 0.045f, 0.045f, 0.26f, 0f);
                add(b, loc, bone, BODY, 0, w / 2, y, 0.02f, 0.045f, 0.045f, 0.26f, 0f);
            }
            add(b, loc, bone, BODY, 0, 0f, 1.85f, 0.15f, 0.07f, 0.56f, 0.04f, 0f);       // грудина
            add(b, loc, bone, BODY, 0, 0f, 2.44f, 0f, 0.66f, 0.07f, 0.08f, 0f);          // ключицы
            add(b, loc, bone, BODY, 0, 0f, 2.5f, -0.04f, 0.12f, 0.16f, 0.12f, 0f);       // шея
            add(b, loc, bone, BODY, 0, 0f, 2.66f, 0f, 0.52f, 0.52f, 0.5f, 0f);           // череп
            add(b, loc, dark, BODY, 0, -0.13f, 2.88f, 0.255f, 0.15f, 0.12f, 0.02f, 0f);  // глазницы
            add(b, loc, dark, BODY, 0, 0.13f, 2.88f, 0.255f, 0.15f, 0.12f, 0.02f, 0f);
            add(b, loc, dark, MOUTH, 0, 0f, 2.72f, 0.255f, 0.26f, 0.09f, 0.02f, 0f);     // рот
            for (int i = -2; i <= 2; i++)                                                // зубы
                add(b, loc, bone, BODY, 0, i * 0.05f, 2.77f, 0.27f, 0.03f, 0.05f, 0.02f, 0f);
        } else {
            Material skin = Material.STRIPPED_DARK_OAK_WOOD;
            for (int s = -1; s <= 1; s += 2) {
                float leg = s * 0.45f, arm = s * 0.9f;
                add(b, loc, skin, LEG, -s, leg, 0.1f, 0f, 0.25f, 3.9f, 0.25f, 4f);
                add(b, loc, bone, LEG, -s, leg, 1.95f, 0f, 0.42f, 0.35f, 0.42f, 4f);
                add(b, loc, skin, LEG, -s, leg, 0f, 0f, 0.4f, 0.15f, 0.8f, 4f);
                add(b, loc, skin, ARM, s, arm, 2.2f, 0f, 0.18f, 4.2f, 0.18f, 6.4f);
                add(b, loc, bone, ARM, s, arm, 6.2f, 0f, 0.38f, 0.32f, 0.38f, 6.4f);
                add(b, loc, bone, ARM, s, arm, 4.2f, 0f, 0.32f, 0.28f, 0.32f, 6.4f);
                add(b, loc, bone, ARM, s, arm, 2.0f, 0f, 0.4f, 0.25f, 0.18f, 6.4f);
                for (int f = -1; f <= 1; f++)
                    add(b, loc, bone, ARM, s, arm + f * 0.15f, 1.1f, 0f, 0.07f, 0.9f, 0.07f, 6.4f);
            }
            add(b, loc, bone, BODY, 0, 0f, 3.95f, 0f, 1.1f, 0.35f, 0.5f, 0f);
            for (int i = 0; i < 9; i++)
                add(b, loc, bone, BODY, 0, 0f, 4.35f + i * 0.28f, -0.2f, 0.25f, 0.2f, 0.25f, 0f);
            for (int i = 0; i < 6; i++) {
                float y = 4.9f + i * 0.27f, w = 0.95f + i * 0.08f;
                add(b, loc, bone, BODY, 0, 0f, y, 0.35f, w, 0.1f, 0.1f, 0f);
                add(b, loc, bone, BODY, 0, -w / 2, y, 0.07f, 0.1f, 0.1f, 0.62f, 0f);
                add(b, loc, bone, BODY, 0, w / 2, y, 0.07f, 0.1f, 0.1f, 0.62f, 0f);
            }
            add(b, loc, skin, BODY, 0, 0f, 6.45f, 0f, 1.7f, 0.2f, 0.25f, 0f);
            add(b, loc, skin, BODY, 0, 0f, 6.65f, 0f, 0.22f, 1.35f, 0.22f, 0f);
            add(b, loc, skin, BODY, 0, 0f, 8f, 0f, 0.6f, 0.2f, 0.2f, 0f);
            for (int s = -1; s <= 1; s += 2) {
                add(b, loc, Material.IRON_BLOCK, BODY, 0, s * 0.65f, 7.65f, 0f, 0.8f, 0.9f, 0.9f, 0f);
                add(b, loc, dark, BODY, 0, s * 0.65f, 7.75f, s * 0.5f, 0.6f, 0.7f, 0.1f, 0f);
                for (int i = -2; i <= 2; i++)
                    add(b, loc, bone, BODY, 0, s * 0.65f + i * 0.13f, 8.3f, s * 0.57f, 0.06f, 0.15f, 0.06f, 0f);
            }
        }
        beasts.add(b);
    }

    private void add(Beast b, Location loc, Material m, int type, float side,
                     float x, float y, float z, float w, float h, float d, float pivot) {
        BlockDisplay view = loc.getWorld().spawn(loc, BlockDisplay.class, v -> {
            v.setBlock(m.createBlockData());
            v.setPersistent(false);
            v.setTeleportDuration(2);
            v.setInterpolationDuration(2);
        });
        Part part = new Part(view, type, side, x, y, z, w, h, d, pivot);
        pose(part, 0f, 1f, 0f, 0f, 0f, 100f, 0f);
        b.parts.add(part);
    }

    // поворот вокруг сустава + наклон корпуса и поворот головы
    private void pose(Part p, float angle, float stretch, float hip, float lean,
                      float bob, float neck, float turn) {
        Quaternionf rot = new Quaternionf().rotateX(angle);
        float h = p.h() * stretch;
        float py = p.type() == BODY || p.type() == MOUTH ? p.y() : p.pivot();
        Vector3f offset = new Vector3f(-p.w() / 2, p.y() - py - (h - p.h()), -p.d() / 2);
        rot.transform(offset);
        offset.add(p.x(), py, p.z());
        if (p.type() != LEG) {
            if (p.type() != ARM && p.y() >= neck) {
                Quaternionf head = new Quaternionf().rotateY(turn);
                head.transform(offset);
                rot = head.mul(rot);
            }
            Quaternionf body = new Quaternionf().rotateX(lean);
            offset.sub(0, hip, 0);
            body.transform(offset);
            offset.add(0, hip + bob, 0);
            rot = body.mul(rot);
        }
        p.view().setInterpolationDelay(0);
        p.view().setTransformation(new Transformation(offset, rot,
                new Vector3f(p.w(), h, p.d()), new Quaternionf()));
    }

    private void update() {
        ticks++;
        Iterator<Beast> it = beasts.iterator();
        while (it.hasNext()) {
            Beast b = it.next();
            if (!b.body.isValid()) {
                b.parts.forEach(p -> p.view().remove());
                it.remove();
                continue;
            }
            if (b.shy) shy(b);
            else siren(b);
            animate(b);
        }
    }

    private float wave(double speed) {
        return (float) java.lang.Math.sin(ticks * speed);
    }

    private void animate(Beast b) {
        Location at = b.body.getLocation();
        boolean moving = at.getWorld() == b.last.getWorld() && at.distanceSquared(b.last) > 0.001;
        b.last = at.clone();
        at.setYaw(b.body.getBodyYaw());
        at.setPitch(0);
        boolean raging = b.shy && b.rage > 0;
        boolean running = b.shy && b.rage > 300;
        boolean wailing = !b.shy && ticks % 400 < 160;
        LivingEntity prey = b.shy ? null : b.body.getTarget();
        boolean attacking = prey != null && prey.getWorld() == at.getWorld()
                && prey.getLocation().distanceSquared(at) < 36;

        // плавный разгон и остановка шага
        b.stride += ((moving ? 1f : 0f) - b.stride) * 0.15f;
        b.walk += b.stride * (running ? 0.8f : 0.22f);
        float swing = (float) java.lang.Math.sin(b.walk) * b.stride * (running ? 1.1f : 0.5f);

        float lean = 0.08f * b.stride, turn = wave(0.03) * 0.4f;
        float bob = wave(0.08) * 0.03f                                  // дыхание
                + java.lang.Math.abs((float) java.lang.Math.cos(b.walk)) * 0.1f * b.stride;
        if (b.shy) {
            if (running) { lean = 0.6f; turn = wave(1.3) * 0.15f; }
            else if (raging) { lean = -0.25f + wave(2.1) * 0.08f; turn = wave(1.7) * 0.6f; }
            else { lean = 0.35f + wave(0.9) * 0.03f; turn = wave(0.07) * 0.25f; } // всхлипывает
        } else if (wailing) {
            lean = -0.15f;
            turn = wave(0.08) * 1.2f;
        }
        b.lean += (lean - b.lean) * 0.2f;
        b.turn += (turn - b.turn) * 0.3f;

        for (Part p : b.parts) {
            p.view().teleport(at);
            float angle = 0f, stretch = 1f;
            if (p.type() == LEG) angle = swing * p.side();
            else if (p.type() == ARM) {
                angle = -swing * p.side() + wave(0.06) * 0.06f * p.side();
                if (b.shy && !raging) angle = -2.6f - b.lean + wave(0.9) * 0.05f;       // закрывает лицо
                else if (b.shy && !running) angle = -0.6f + wave(1.9 + p.side()) * 0.3f; // трясётся
                else if (attacking) angle = -1.6f + wave(0.6 + p.side() * 0.1) * 0.9f;   // удар
                else if (wailing) angle = -0.5f + wave(0.1) * 0.15f;
            } else if (p.type() == MOUTH && raging) stretch = 4f + wave(1.5);
            pose(p, angle, stretch, b.shy ? 1.5f : 4f, b.lean, bob, b.shy ? 2.6f : 7.6f, b.turn);
        }
    }

    private void siren(Beast b) {
        Location at = b.body.getLocation().add(0, 8, 0);
        int t = ticks % 400;
        if (t == 0) sound(at, "event.raid.horn", 6f, 0.5f);
        if (t < 160 && t % 4 == 0) {
            float wave = (float) java.lang.Math.sin(t / 160.0 * java.lang.Math.PI * 4);
            sound(at, "block.note_block.didgeridoo", 6f, 1.1f + 0.6f * wave);
            sound(at, "block.note_block.bit", 4f, 0.8f + 0.3f * wave);
            if (t % 40 == 0) sound(at, "block.beacon.ambient", 6f, 2f);
        }
        if (ticks % 20 == 0) {
            for (Player p : at.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(at) < 400) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0));
                }
            }
        }
    }

    private boolean canHunt(Player p) {
        return p.isOnline() && !p.isDead()
                && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    // смотрит ли игрок прямо в лицо
    private boolean seesFace(Player p, Beast b) {
        double yaw = java.lang.Math.toRadians(b.body.getBodyYaw());
        Vector front = new Vector(-java.lang.Math.sin(yaw), 0, java.lang.Math.cos(yaw));
        Location face = b.body.getLocation().add(0, 2.7, 0).add(front.clone().multiply(0.7));
        Location eye = p.getEyeLocation();
        Vector to = face.toVector().subtract(eye.toVector());
        double dist = to.length();
        if (dist > 48 || dist < 0.1) return false;
        if (front.dot(to) > 0) return false; // игрок сзади
        Vector look = eye.getDirection();
        double along = to.dot(look);
        if (along < 0 || to.clone().subtract(look.multiply(along)).length() > 0.4) return false;
        return p.getWorld().rayTraceBlocks(eye, to.normalize(), dist, FluidCollisionMode.NEVER, true) == null;
    }

    private void shy(Beast b) {
        Location at = b.body.getLocation();
        if (b.target == null) {
            // всхлипы: несколько коротких звуков подряд
            int sob = ticks % 60;
            if (sob == 0) sound(at, "entity.ghast.ambient", 1.5f, 1.4f);
            if (sob == 12 || sob == 20 || sob == 27) sound(at, "entity.fox.sniff", 2f, 0.6f);
            if (sob == 36) sound(at, "entity.wolf.whine", 1.5f, 0.5f);
            for (Player p : at.getWorld().getPlayers()) {
                if (canHunt(p) && seesFace(p, b)) {
                    b.target = p;
                    b.rage = 0;
                    break;
                }
            }
            return;
        }
        if (!canHunt(b.target) || b.target.getWorld() != at.getWorld()) {
            calm(b);
            return;
        }
        b.rage++;
        Location goal = b.target.getLocation();
        Vector way = goal.toVector().subtract(at.toVector());
        if (way.lengthSquared() > 0.01) at.setDirection(way);

        if (b.rage <= 300) { // 15 секунд паники
            if (b.rage % 15 == 1) {
                sound(at, "entity.ghast.scream", 3f, 0.8f);
                sound(at, "entity.ghast.hurt", 3f, 0.6f);
                sound(at, "entity.goat.screaming.ambient", 3f, 0.5f);
            }
            b.body.setRotation(at.getYaw(), 0);
            b.body.setBodyYaw(at.getYaw());
            return;
        }
        if (b.rage % 10 == 0) {
            sound(at, "entity.ghast.scream", 6f, 0.6f);
            sound(at, "entity.enderman.scream", 6f, 0.5f);
        }
        b.body.setGravity(false);
        double step = java.lang.Math.min(0.7, way.length());
        if (way.lengthSquared() > 0.01) at.add(way.normalize().multiply(step));
        smash(at);
        at.setPitch(0);
        b.body.teleport(at);
        b.body.setBodyYaw(at.getYaw());

        if (at.distanceSquared(goal) < 2.5) {
            b.target.damage(1000, b.body);
            calm(b);
        }
    }

    // ломает всё вокруг, включая бедрок
    private void smash(Location at) {
        World world = at.getWorld();
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 3; y++) {
                for (int z = -1; z <= 1; z++) {
                    int by = at.getBlockY() + y;
                    if (by < world.getMinHeight() || by >= world.getMaxHeight()) continue;
                    Block block = world.getBlockAt(at.getBlockX() + x, by, at.getBlockZ() + z);
                    if (block.getType().isAir()) continue;
                    if (ticks % 3 == 0) sound(block.getLocation(), "block.stone.break", 1f, 0.7f);
                    block.setType(Material.AIR, false);
                }
            }
        }
    }

    private void calm(Beast b) {
        b.target = null;
        b.rage = 0;
        b.body.setGravity(true);
    }

    private void sound(Location at, String name, float volume, float pitch) {
        at.getWorld().playSound(at, name, SoundCategory.HOSTILE, volume, pitch);
    }

    private void removeAll() {
        for (Beast b : beasts) {
            b.body.remove();
            b.parts.forEach(p -> p.view().remove());
        }
        beasts.clear();
    }
}
