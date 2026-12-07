package com.pmf.ai.memory;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 带空闲 TTL 过期与容量上限的内存会话记忆存储。
 *
 * <p>相比默认的无界 {@code InMemoryChatMemoryStore}，通过会话空闲过期与最大会话数淘汰机制
 * 防止单机长时间运行时的内存持续增长。在多实例生产集群部署中，可平滑替换为基于 Redis
 * （带 Key TTL）的 {@link ChatMemoryStore} 实现。</p>
 */
public class ExpiringChatMemoryStore implements ChatMemoryStore {

    private final Duration ttl;
    private final int maxSessions;
    private final Clock clock;
    private final ConcurrentHashMap<Object, SessionBucket> store = new ConcurrentHashMap<>();

    public ExpiringChatMemoryStore(Duration ttl, int maxSessions) {
        this(ttl, maxSessions, Clock.systemUTC());
    }

    public ExpiringChatMemoryStore(Duration ttl, int maxSessions, Clock clock) {
        this.ttl = ttl;
        this.maxSessions = Math.max(1, maxSessions);
        this.clock = clock;
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        Instant now = clock.instant();
        SessionBucket bucket = store.get(memoryId);
        if (bucket == null) {
            return List.of();
        }
        if (bucket.isExpired(now, ttl)) {
            store.remove(memoryId, bucket);
            return List.of();
        }
        bucket.touch(now);
        return bucket.messages;
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        Instant now = clock.instant();
        evictIfNeeded(now, memoryId);
        store.put(memoryId, new SessionBucket(List.copyOf(messages), now));
    }

    @Override
    public void deleteMessages(Object memoryId) {
        store.remove(memoryId);
    }

    public int activeSessionCount() {
        Instant now = clock.instant();
        store.entrySet().removeIf(entry -> entry.getValue().isExpired(now, ttl));
        return store.size();
    }

    private void evictIfNeeded(Instant now, Object incomingKey) {
        if (store.containsKey(incomingKey) || store.size() < maxSessions) {
            return;
        }
        store.entrySet().removeIf(entry -> entry.getValue().isExpired(now, ttl));
        if (store.size() >= maxSessions) {
            store.entrySet().stream()
                    .min(Comparator.comparing(e -> e.getValue().lastAccess))
                    .map(Map.Entry::getKey)
                    .ifPresent(store::remove);
        }
    }

    private static final class SessionBucket {
        private final List<ChatMessage> messages;
        private volatile Instant lastAccess;

        private SessionBucket(List<ChatMessage> messages, Instant now) {
            this.messages = messages;
            this.lastAccess = now;
        }

        private void touch(Instant now) {
            this.lastAccess = now;
        }

        private boolean isExpired(Instant now, Duration ttl) {
            return Duration.between(lastAccess, now).compareTo(ttl) > 0;
        }
    }
}
