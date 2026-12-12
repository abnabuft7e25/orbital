package com.example.orbitalremote.client;

import com.example.orbitalremote.net.FirePayload;
import com.example.orbitalremote.net.ModePayload;
import com.example.orbitalremote.net.TargetPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public class OrbitalRemoteClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(ModePayload.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            if (payload.active()) {
                OrbitalClientState.enter(client);
            } else {
                OrbitalClientState.exit(client);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> OrbitalClientState.exit(client));

        // while targeting, left click must not break blocks or hit mobs
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) ->
                OrbitalClientState.active ? ActionResult.FAIL : ActionResult.PASS);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) ->
                OrbitalClientState.active ? ActionResult.FAIL : ActionResult.PASS);

        ClientTickEvents.END_CLIENT_TICK.register(OrbitalRemoteClient::tick);
    }

    private static void tick(MinecraftClient client) {
        if (!OrbitalClientState.active) return;
        if (client.player == null || client.world == null) {
            OrbitalClientState.exit(client);
            return;
        }

        // ray from the (far) camera through the crosshair
        Vec3d eye = client.player.getEyePos();
        Vec3d look = client.player.getRotationVec(1.0f);
        double camDistance = 4.0 * OrbitalClientState.CAMERA_MULTIPLIER;
        Vec3d start = eye.subtract(look.multiply(camDistance));
        Vec3d end = start.add(look.multiply(OrbitalClientState.MAX_RAY));

        BlockHitResult hit = client.world.raycast(new RaycastContext(
                start, end,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                client.player));

        if (hit.getType() == HitResult.Type.BLOCK) {
            Vec3d raw = hit.getPos();
            OrbitalClientState.smoothTarget = OrbitalClientState.smoothTarget == null
                    ? raw
                    : OrbitalClientState.smoothTarget.lerp(raw, 0.3);
        }

        Vec3d t = OrbitalClientState.smoothTarget;
        if (t != null) {
            ClientPlayNetworking.send(new TargetPayload(t.x, t.y, t.z));
        }

        boolean down = client.options.attackKey.isPressed();
        if (down && !OrbitalClientState.lastAttackDown && client.currentScreen == null) {
            ClientPlayNetworking.send(new FirePayload());
        }
        OrbitalClientState.lastAttackDown = down;
    }
}
