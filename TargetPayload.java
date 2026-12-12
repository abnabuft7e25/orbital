package com.example.orbitalremote.net;

import com.example.orbitalremote.OrbitalRemoteMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client -> server: where the circle is. */
public record TargetPayload(double x, double y, double z) implements CustomPayload {
    public static final Id<TargetPayload> ID = new Id<>(Identifier.of(OrbitalRemoteMod.MOD_ID, "target"));
    public static final PacketCodec<RegistryByteBuf, TargetPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.DOUBLE, TargetPayload::x,
            PacketCodecs.DOUBLE, TargetPayload::y,
            PacketCodecs.DOUBLE, TargetPayload::z,
            TargetPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
