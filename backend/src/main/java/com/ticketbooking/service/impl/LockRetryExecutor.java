package com.ticketbooking.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Chạy lại TOÀN BỘ một đơn vị công việc (một transaction mới mỗi lần) khi DB báo lỗi khóa tạm thời:
 * deadlock (MySQL 1213) hoặc hết thời gian chờ khóa (MySQL 1205 / lock timeout 3s).
 *
 * <p>Chỉ thử lại khi KHÔNG có transaction bên ngoài: nếu đang ở trong transaction thì transaction đó đã bị
 * đánh dấu rollback-only, thử lại bên trong là vô nghĩa nên ném lỗi ngay cho tầng trên.</p>
 */
@Slf4j
@Component
public class LockRetryExecutor {

    static final int MAX_ATTEMPTS = 3;
    private static final long BASE_BACKOFF_MS = 40;

    public <T> T execute(String operation, Supplier<T> unitOfWork) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            return unitOfWork.get();
        }
        PessimisticLockingFailureException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return unitOfWork.get();
            } catch (PessimisticLockingFailureException ex) {
                last = ex;
                if (attempt == MAX_ATTEMPTS) {
                    break;
                }
                log.warn("{}: lỗi khóa DB tạm thời (lần {}/{}), thử lại: {}",
                        operation, attempt, MAX_ATTEMPTS, ex.getMostSpecificCause().getMessage());
                backoff(attempt);
            }
        }
        throw last;
    }

    private void backoff(int attempt) {
        // Backoff tăng dần + jitter để các request tranh chấp không đụng nhau lần nữa cùng một thời điểm
        long delay = BASE_BACKOFF_MS * attempt + ThreadLocalRandom.current().nextLong(BASE_BACKOFF_MS);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị ngắt khi chờ thử lại thao tác giữ/đặt ghế", ie);
        }
    }
}
