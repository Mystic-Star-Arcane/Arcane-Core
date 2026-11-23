package com.arcanecore.compat.xray;

import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Server-thread-only attribution; no item searches, chunk reads or client/XRay dependencies. */
final class AutoMiningDropTracker {
    static final int TARGET_TIMEOUT = 60;
    static final int CHAIN_TIMEOUT = 100;
    static final int MAX_ROOTS = 64;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<Source, Claim> drops = new HashMap<>();

    boolean hasDrops() { return !drops.isEmpty(); }

    boolean hasTarget(UUID player) {
        Session session = sessions.get(player);
        return session != null && session.target != null;
    }

    void target(UUID player, int dimension, BlockPos pos, long tick) {
        if (pos == null) {
            Session session = sessions.get(player);
            if (session != null) session.target = null;
            return;
        }
        Session session = sessions.computeIfAbsent(player, ignored -> new Session());
        session.target = new Source(dimension, pos);
        session.targetUntil = tick + TARGET_TIMEOUT;
    }

    boolean harvest(UUID player, int dimension, BlockPos pos, long tick) {
        Session session = sessions.get(player);
        if (session == null) return false;
        Source source = new Source(dimension, pos);
        if (tick > session.targetUntil || !source.equals(session.target)) return false;
        drops.put(source, new Claim(player, tick));
        session.roots.remove(source);
        session.roots.put(source, tick + CHAIN_TIMEOUT);
        while (session.roots.size() > MAX_ROOTS) session.roots.remove(session.roots.keySet().iterator().next());
        return true;
    }

    UUID owner(int dimension, BlockPos pos, long tick) {
        Claim claim = drops.get(new Source(dimension, pos));
        return claim != null && claim.tick == tick ? claim.player : null;
    }

    UUID owner(int dimension, double x, double y, double z, long tick) {
        // Use the spawn coordinates, not Entity.getPosition(): that getter adds 0.5 to Y.
        // BlockPos floors all three axes correctly, including negative coordinates.
        return owner(dimension, new BlockPos(x, y, z), tick);
    }

    /** A delayed Ore Excavation reply may arrive after the client has already stopped digging. */
    boolean claimChain(UUID player, int dimension, BlockPos origin, long tick) {
        Session session = sessions.get(player);
        Long until = session == null ? null : session.roots.remove(new Source(dimension, origin));
        return until != null && tick <= until;
    }

    void advance(long tick) {
        drops.clear();
        sessions.values().removeIf(session -> {
            if (tick > session.targetUntil) session.target = null;
            session.roots.values().removeIf(until -> tick > until);
            return session.target == null && session.roots.isEmpty();
        });
    }

    void forget(UUID player) {
        sessions.remove(player);
        drops.values().removeIf(claim -> claim.player.equals(player));
    }

    void forgetDimension(int dimension) {
        sessions.values().forEach(session -> {
            if (session.target != null && session.target.dimension == dimension) session.target = null;
            session.roots.keySet().removeIf(source -> source.dimension == dimension);
        });
        drops.keySet().removeIf(source -> source.dimension == dimension);
    }

    private static final class Session {
        private Source target;
        private long targetUntil;
        private final Map<Source, Long> roots = new LinkedHashMap<>();
    }

    private static final class Source {
        private final int dimension;
        private final BlockPos pos;

        private Source(int dimension, BlockPos pos) {
            this.dimension = dimension;
            this.pos = pos.toImmutable();
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Source)) return false;
            Source source = (Source) other;
            return dimension == source.dimension && pos.equals(source.pos);
        }

        @Override public int hashCode() { return Objects.hash(dimension, pos); }
    }

    private static final class Claim {
        private final UUID player;
        private final long tick;

        private Claim(UUID player, long tick) {
            this.player = player;
            this.tick = tick;
        }
    }
}
