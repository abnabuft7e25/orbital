package com.example.orbitalremote.net;

import com.example.orbitalremote.OrbitalRemoteMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server -> client: targeting mode on/off. */
public record ModePayload(boolean active) implements CustomPayload {
    public static final Id<ModePayload> ID = new Id<>(Identifier.of(OrbitalRemoteMod.MOD_ID, "mode"));
    public static final PacketCodec<RegistryByteBuf, ModePayload> CODEC =
            PacketCodec.tuple(PacketCodecs.BOOLEAN, ModePayload::active, ModePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
