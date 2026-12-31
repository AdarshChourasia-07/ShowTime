package com.showtime.inventory.service;

import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * Lua scripts run atomically inside Redis: no other command can run in between, so
 * "check every seat is free, then hold them all" can never be interleaved with another user's hold.
 *
 * Keys look like hold:{42}:17 (show 42, seat 17). The {42} hash tag keeps all of a show's keys
 * in the same Redis Cluster slot, which multi-key scripts require.
 */
final class RedisScripts {

    private RedisScripts() {
    }

    /** All-or-nothing hold. Returns 0 on success, or the 1-based index of the first seat held by someone else. */
    static final RedisScript<Long> HOLD = new DefaultRedisScript<>("""
            for i, key in ipairs(KEYS) do
              local owner = redis.call('GET', key)
              if owner and owner ~= ARGV[1] then
                return i
              end
            end
            for _, key in ipairs(KEYS) do
              redis.call('SET', key, ARGV[1], 'PX', ARGV[2])
            end
            return 0
            """, Long.class);

    /** Deletes only the holds that belong to this holder; returns how many were released. */
    static final RedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            local released = 0
            for _, key in ipairs(KEYS) do
              if redis.call('GET', key) == ARGV[1] then
                redis.call('DEL', key)
                released = released + 1
              end
            end
            return released
            """, Long.class);

    /** 0 if no seat is held by someone else (an expired hold is fine), else the 1-based index of the conflict. */
    static final RedisScript<Long> CHECK_NOT_HELD_BY_OTHERS = new DefaultRedisScript<>("""
            for i, key in ipairs(KEYS) do
              local owner = redis.call('GET', key)
              if owner and owner ~= ARGV[1] then
                return i
              end
            end
            return 0
            """, Long.class);

    static String holdKey(long showId, long seatId) {
        return "hold:{" + showId + "}:" + seatId;
    }
}
