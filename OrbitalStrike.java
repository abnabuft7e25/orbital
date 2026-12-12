package com.example.orbitalremote;

import com.example.orbitalremote.net.FirePayload;
import com.example.orbitalremote.net.ModePayload;
import com.example.orbitalremote.net.TargetPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** All server-side logic: targeting circle, laser beam, crater, kills. */
public class OrbitalStrike {
    // ---- Settings (change these) ----
    public static final double MAX_TARGET_DISTANCE = 320.0; // how far the circle can be from you
    public static final int COOLDOWN_TICKS = 100;           // 5 seconds
    public static final int CHARGE_TICKS = 30;              // time the beam takes to come down
    public static final boolean SPARE_SHOOTER = true;       // false = the strike can also kill you
    public static final double RING_RADIUS = 6.0;           // circle size
    public static final int KILL_RADIUS = 14;               // kill area (blocks)
    public static final int BOWL_RADIUS = 12;               // wide crater radius
    public static final int BOWL_DEPTH = 14;                // wide crater depth
    public static final int SHAFT_RADIUS = 5;               // deep hole radius
    public static final int SHAFT_DEPTH = 35;               // deep hole depth
    public static final int CLEAR_ABOVE = 12;               // blocks removed above the target (trees, roofs)

    private static class State {
        ServerWorld world;
        Vec3d target;
    }

    private static class Strike {
        ServerWorld world;
        Vec3d pos;
        UUID shooter;
        int age = 0;
    }

    private static final Map<UUID, State> ACTIVE = new HashMap<>();
    private static final Map<UUID, Integer> COOLDOWN_UNTIL = new HashMap<>();
    private static final List<Strike> STRIKES = new ArrayList<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(TargetPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            State state = ACTIVE.get(player.getUuid());
            if (state == null) return;
            if (!Double.isFinite(payload.x()) || !Double.isFinite(payload.y()) || !Double.isFinite(payload.z())) return;
            double dx = payload.x() - player.getX();
            double dy = payload.y() - player.getY();
            double dz = payload.z() - player.getZ();
            if (dx * dx + dy * dy + dz * dz > MAX_TARGET_DISTANCE * MAX_TARGET_DISTANCE) return;
            state.target = new Vec3d(payload.x(), payload.y(), payload.z());
        });

        ServerPlayNetworking.registerGlobalReceiver(FirePayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            State state = ACTIVE.get(player.getUuid());
            if (state == null || state.target == null) return;
            int now = context.server().getTicks();
            Integer until = COOLDOWN_UNTIL.get(player.getUuid());
            if (until != null && now < until) {
                player.sendMessage(Text.literal("Recharging..."), true);
                return;
            }
            COOLDOWN_UNTIL.put(player.getUuid(), now + COOLDOWN_TICKS);

            Strike strike = new Strike();
            strike.world = state.world;
            strike.pos = state.target;
            strike.shooter = player.getUuid();
            STRIKES.add(strike);

            deactivate(player);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ACTIVE.remove(handler.getPlayer().getUuid()));

        ServerTickEvents.END_SERVER_TICK.register(OrbitalStrike::tick);
    }

    public static void toggle(ServerPlayerEntity player, ServerWorld world) {
        if (ACTIVE.containsKey(player.getUuid())) {
            deactivate(player);
        } else {
            State state = new State();
            state.world = world;
            ACTIVE.put(player.getUuid(), state);
            ServerPlayNetworking.send(player, new ModePayload(true));
            player.sendMessage(Text.literal("Targeting ON - left click to fire, right click to cancel"), true);
        }
    }

    private static void deactivate(ServerPlayerEntity player) {
        ACTIVE.remove(player.getUuid());
        ServerPlayNetworking.send(player, new ModePayload(false));
    }

    private static boolean holdingRemote(ServerPlayerEntity player) {
        return player.getMainHandStack().isOf(ModItems.REMOTE) || player.getOffHandStack().isOf(ModItems.REMOTE);
    }

    private static void tick(MinecraftServer server) {
        // 1) targeting circles
        List<UUID> toStop = new ArrayList<>();
        for (Map.Entry<UUID, State> entry : ACTIVE.entrySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player == null || player.isRemoved() || !holdingRemote(player)) {
                toStop.add(entry.getKey());
                continue;
            }
            State state = entry.getValue();
            if (state.target != null) drawCircle(state);
        }
        for (UUID id : toStop) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            ACTIVE.remove(id);
            if (player != null) ServerPlayNetworking.send(player, new ModePayload(false));
        }

        // 2) running strikes
        Iterator<Strike> it = STRIKES.iterator();
        while (it.hasNext()) {
            Strike strike = it.next();
            if (tickStrike(strike)) it.remove();
        }
    }

    private static void drawCircle(State state) {
        ServerWorld world = state.world;
        Vec3d t = state.target;
        double y = t.y + 0.15;
        long time = world.getTime();

        // outer ring
        int points = 40;
        for (int i = 0; i < points; i++) {
            double a = i * (Math.PI * 2 / points);
            world.spawnParticles(ParticleTypes.END_ROD,
                    t.x + Math.cos(a) * RING_RADIUS, y, t.z + Math.sin(a) * RING_RADIUS,
                    1, 0, 0, 0, 0.0);
        }
        // rotating arms
        double spin = time * 0.25;
        for (int arm = 0; arm < 3; arm++) {
            double a = spin + arm * (Math.PI * 2 / 3);
            for (double r = 1.0; r < RING_RADIUS; r += 1.0) {
                world.spawnParticles(ParticleTypes.FLAME,
                        t.x + Math.cos(a) * r, y, t.z + Math.sin(a) * r,
                        1, 0, 0, 0, 0.0);
            }
        }
    }

    /** returns true when the strike is finished. */
    private static boolean tickStrike(Strike s) {
        ServerWorld world = s.world;
        double x = s.pos.x, y = s.pos.y, z = s.pos.z;

        if (s.age == 0) {
            world.playSound(null, x, y, z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.WEATHER, 6.0f, 0.6f);
        }

        if (s.age < CHARGE_TICKS) {
            // beam comes down from the sky
            double top = y + 120;
            double frac = (s.age + 1) / (double) CHARGE_TICKS;
            double bottom = top - (top - y) * frac;
            for (double h = top; h >= bottom; h -= 2.0) {
                world.spawnParticles(ParticleTypes.END_ROD, x, h, z, 3, 0.35, 0.0, 0.35, 0.0);
            }
            s.age++;
            return false;
        }

        impact(s);
        return true;
    }

    private static void impact(Strike s) {
        ServerWorld world = s.world;
        double x = s.pos.x, y = s.pos.y, z = s.pos.z;
        int cx = (int) Math.floor(x);
        int cy = (int) Math.floor(y);
        int cz = (int) Math.floor(z);

        // kill everything alive in the area
        Box box = new Box(x - KILL_RADIUS, y - SHAFT_DEPTH, z - KILL_RADIUS,
                x + KILL_RADIUS, y + 25, z + KILL_RADIUS);
        List<LivingEntity> victims = world.getEntitiesByClass(LivingEntity.class, box,
                e -> e.isAlive() && !(SPARE_SHOOTER && e.getUuid().equals(s.shooter)));
        for (LivingEntity victim : victims) {
            victim.damage(world, world.getDamageSources().outOfWorld(), 1.0E9F);
        }

        // dig the crater: wide bowl + deep shaft
        BlockState air = Blocks.AIR.getDefaultState();
        int bottomLimit = world.getBottomY() + 1;
        for (int dx = -BOWL_RADIUS; dx <= BOWL_RADIUS; dx++) {
            for (int dz = -BOWL_RADIUS; dz <= BOWL_RADIUS; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                int depth = 0;
                if (d <= BOWL_RADIUS) {
                    double k = d / BOWL_RADIUS;
                    depth = (int) Math.round(BOWL_DEPTH * (1.0 - k * k));
                }
                if (d <= SHAFT_RADIUS) depth = Math.max(depth, SHAFT_DEPTH);
                if (d > BOWL_RADIUS && d > SHAFT_RADIUS) continue;

                int lowest = Math.max(bottomLimit, cy - depth);
                for (int by = cy + CLEAR_ABOVE; by >= lowest; by--) {
                    BlockPos p = new BlockPos(cx + dx, by, cz + dz);
                    BlockState st = world.getBlockState(p);
                    if (st.isAir()) continue;
                    if (st.getHardness(world, p) < 0) continue; // bedrock etc.
                    world.setBlockState(p, air, Block.NOTIFY_LISTENERS);
                }
            }
        }

        // big explosion (no extra block damage, we already dug)
        world.createExplosion(null, x, y + 1, z, 8.0f, World.ExplosionSourceType.NONE);

        // visuals
        for (int i = 0; i < 6; i++) {
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 1 + i * 2, z, 1, 3.0, 1.0, 3.0, 0.0);
        }
        world.spawnParticles(ParticleTypes.LARGE_SMOKE, x, y + 2, z, 300, 6.0, 4.0, 6.0, 0.05);
        world.spawnParticles(ParticleTypes.FLAME, x, y + 1, z, 250, 5.0, 3.0, 5.0, 0.15);
        world.spawnParticles(ParticleTypes.END_ROD, x, y + 5, z, 250, 1.0, 20.0, 1.0, 0.2);

        for (int i = 0; i < 3; i++) {
            LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.refreshPositionAfterTeleport(x, y, z);
                bolt.setCosmetic(true);
                world.spawnEntity(bolt);
            }
        }

        // sounds
        world.playSound(null, x, y, z, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 12.0f, 0.5f);
        world.playSound(null, x, y, z, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.WEATHER, 12.0f, 0.6f);
        world.playSound(null, x, y, z, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.WEATHER, 6.0f, 0.5f);
    }
}
