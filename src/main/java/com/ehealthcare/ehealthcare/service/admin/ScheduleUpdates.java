package com.ehealthcare.ehealthcare.service.admin;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/** Một máy chủ LAN. Chỉ đổi mã thông báo sau khi giao dịch thành công. */
@Component
public class ScheduleUpdates {
    private volatile String version = UUID.randomUUID().toString();

    public String version() { return version; }

    void changed() {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { version = UUID.randomUUID().toString(); }
        });
    }
}
