package com.example.orbitalremote.mixin;

import com.example.orbitalremote.client.OrbitalClientState;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
public class CameraMixin {
    /** Push the third-person camera much farther away while targeting. */
    @ModifyVariable(method = "clipToSpace", at = @At("HEAD"), argsOnly = true, require = 0)
    private float orbitalremote$farCamera(float distance) {
        return OrbitalClientState.active ? distance * OrbitalClientState.CAMERA_MULTIPLIER : distance;
    }
}
