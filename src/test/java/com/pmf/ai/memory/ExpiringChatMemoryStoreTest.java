package com.pmf.ai.memory;

import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ExpiringChatMemoryStoreTest {

    @Test
    void shouldIsolateSessionsAndExpireAfterTtl() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        ExpiringChatMemoryStore store = new ExpiringChatMemoryStore(Duration.ofMinutes(30), 10, clock);

        store.updateMessages("desk-1", List.of(UserMessage.from("查客户1001")));
        store.updateMessages("desk-2", List.of(UserMessage.from("查客户1002")));

        assertThat(store.getMessages("desk-1")).hasSize(1);
        assertThat(store.getMessages("desk-2")).hasSize(1);

        clock.advance(Duration.ofMinutes(31));

        assertThat(store.getMessages("desk-1")).isEmpty();
        assertThat(store.activeSessionCount()).isZero();
    }

    @Test
    void shouldEvictLeastRecentlyUsedSessionWhenCapacityReached() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        ExpiringChatMemoryStore store = new ExpiringChatMemoryStore(Duration.ofMinutes(30), 2, clock);

        store.updateMessages("s1", List.of(UserMessage.from("msg-1")));
        clock.advance(Duration.ofSeconds(10));
        store.updateMessages("s2", List.of(UserMessage.from("msg-2")));
        clock.advance(Duration.ofSeconds(10));
        // Touch s1 so s2 becomes the least recently used session
        store.getMessages("s1");
        clock.advance(Duration.ofSeconds(10));
        store.updateMessages("s3", List.of(UserMessage.from("msg-3")));

        assertThat(store.getMessages("s1")).hasSize(1);
        assertThat(store.getMessages("s3")).hasSize(1);
        assertThat(store.getMessages("s2")).isEmpty();
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        private MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        private void advance(Duration delta) {
            current.updateAndGet(t -> t.plus(delta));
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
