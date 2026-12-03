package com.ticketbooking.service.impl;

import com.ticketbooking.exception.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LockRetryExecutorTest {

    private final LockRetryExecutor executor = new LockRetryExecutor();

    @Test
    void retriesTransientLockFailureThenSucceeds() {
        AtomicInteger calls = new AtomicInteger();
        String result = executor.execute("test", () -> {
            if (calls.incrementAndGet() < 3) {
                throw new CannotAcquireLockException("Deadlock found when trying to get lock");
            }
            return "ok";
        });
        assertThat(result).isEqualTo("ok");
        assertThat(calls).hasValue(3);
    }

    @Test
    void givesUpAfterMaxAttempts() {
        AtomicInteger calls = new AtomicInteger();
        assertThatThrownBy(() -> executor.execute("test", () -> {
            calls.incrementAndGet();
            throw new CannotAcquireLockException("Lock wait timeout exceeded");
        })).isInstanceOf(CannotAcquireLockException.class);
        assertThat(calls).hasValue(LockRetryExecutor.MAX_ATTEMPTS);
    }

    @Test
    void doesNotRetryBusinessConflicts() {
        AtomicInteger calls = new AtomicInteger();
        assertThatThrownBy(() -> executor.execute("test", () -> {
            calls.incrementAndGet();
            throw new ConflictException("Ghế đã có người giữ");
        })).isInstanceOf(ConflictException.class);
        assertThat(calls).hasValue(1);
    }
}
