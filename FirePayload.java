package com.example.orbitalremote.net;

import com.example.orbitalremote.OrbitalRemoteMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client -> server: left click, fire the strike. */
public record FirePayload() implements CustomPayload {
    public static final Id<FirePayload> ID = new Id<>(Identifier.of(OrbitalRemoteMod.MOD_ID, "fire"));
    public static final PacketCodec<RegistryByteBuf, FirePayload> CODEC = PacketCodec.unit(new FirePayload());

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
