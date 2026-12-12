package com.example.orbitalremote.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.Vec3d;

public class OrbitalClientState {
    /** how many times farther than normal F5 the camera goes */
    public static final float CAMERA_MULTIPLIER = 6.0f;
    public static final float START_PITCH = 45.0f;
    public static final double MAX_RAY = 320.0;

    public static boolean active = false;
    public static Vec3d smoothTarget = null;
    public static boolean lastAttackDown = false;
    private static Perspective previous = Perspective.FIRST_PERSON;

    public static void enter(MinecraftClient client) {
        if (active) return;
        previous = client.options.getPerspective();
        client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        if (client.player != null) client.player.setPitch(START_PITCH);
        smoothTarget = null;
        lastAttackDown = true; // so the click that opened the mode does not fire
        active = true;
    }

    public static void exit(MinecraftClient client) {
        if (!active) return;
        client.options.setPerspective(previous);
        active = false;
        smoothTarget = null;
    }
}
