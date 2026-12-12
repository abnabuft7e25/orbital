package com.example.orbitalremote;

import com.example.orbitalremote.net.FirePayload;
import com.example.orbitalremote.net.ModePayload;
import com.example.orbitalremote.net.TargetPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public class OrbitalRemoteMod implements ModInitializer {
    public static final String MOD_ID = "orbitalremote";

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(ModePayload.ID, ModePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(TargetPayload.ID, TargetPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(FirePayload.ID, FirePayload.CODEC);

        ModItems.register();
        OrbitalStrike.init();
    }
}
