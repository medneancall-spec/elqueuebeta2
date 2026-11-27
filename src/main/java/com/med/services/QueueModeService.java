package com.med.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Which queue logic works today: the original one ("стара") or the new one with ordering rules,
 * capacity model and dispatcher ("нова"). Switched by the head doctor in the general settings,
 * so both versions can be compared day by day with one deployed program.
 * Default (no setting) is the original logic. Read with a short cache: it is asked many times per request.
 */
@Service
public class QueueModeService {

    @Autowired
    SettingsService settingsService;

    private volatile Boolean cached;
    private volatile long cachedAt;

    public boolean isNew() {
        long now = System.currentTimeMillis();
        Boolean c = cached;
        if (c == null || now - cachedAt > 5000) {
            c = settingsService.get().isNewQueueOn();
            cached = c;
            cachedAt = now;
        }
        return c;
    }

    public String modeName() {
        return isNew() ? "NEW" : "OLD";
    }

    public void invalidate() {
        cached = null;
    }
}
