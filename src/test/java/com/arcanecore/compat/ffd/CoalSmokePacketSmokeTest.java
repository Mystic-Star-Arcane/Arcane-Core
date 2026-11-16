package com.arcanecore.compat.ffd;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.util.math.BlockPos;

/** Checks the particle packet without starting a Minecraft client or server. */
public final class CoalSmokePacketSmokeTest {
    public static void main(String[] args) {
        verify(new BlockPos(0, 64, 0), 0);
        verify(new BlockPos(-101, -64, -205), -1);
        verify(new BlockPos(101, 256, 205), 7);
        System.out.println("Coal smoke packet smoke test passed");
    }

    private static void verify(BlockPos furnace, int dimension) {
        for (int offset = 0; offset < 50; offset++) {
            CoalSmokeNetwork.SmokeMessage original = new CoalSmokeNetwork.SmokeMessage(
                    dimension, furnace, offset, 49 - offset, offset);
            ByteBuf buffer = Unpooled.buffer();
            try {
                original.toBytes(buffer);
                check(buffer.readableBytes() == 15, "compact packet length");
                CoalSmokeNetwork.SmokeMessage decoded = new CoalSmokeNetwork.SmokeMessage();
                decoded.fromBytes(buffer);
                check(decoded.dimension == dimension && !buffer.isReadable(), "packet round trip");
                check(decoded.x() == original.x() && decoded.y() == original.y()
                        && decoded.z() == original.z(), "preserve particle coordinates");
                checkCoordinate(decoded.x(), furnace.getX());
                checkCoordinate(decoded.y(), furnace.getY());
                checkCoordinate(decoded.z(), furnace.getZ());
            } finally {
                buffer.release();
            }
        }
    }

    private static void checkCoordinate(double coordinate, int furnaceCoordinate) {
        check(coordinate >= furnaceCoordinate - 2.0D && coordinate < furnaceCoordinate + 3.0D,
                "particle stays within the five-block-wide area");
        check(Math.abs(coordinate * 10.0D - Math.rint(coordinate * 10.0D)) < 0.000001D,
                "one decimal place, including negative coordinates");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
