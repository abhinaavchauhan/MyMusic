package com.example.mymusic.utils;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Thread-safe sleep timer manager supporting timed countdown and stop-at-end-of-track modes.
 */
public class SleepTimerManager {

    public interface OnTimerExpiredListener {
        void onTimerExpired();
    }

    private static volatile SleepTimerManager INSTANCE;

    private final MutableLiveData<Long> remainingMsLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Boolean> stopAtEndOfTrackLiveData = new MutableLiveData<>(false);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private ScheduledFuture<?> tickFuture;
    private long endTimeMs = 0L;
    private OnTimerExpiredListener expiredListener;

    public SleepTimerManager() {
    }

    public static SleepTimerManager getInstance() {
        if (INSTANCE == null) {
            synchronized (SleepTimerManager.class) {
                if (INSTANCE == null) {
                    INSTANCE = new SleepTimerManager();
                }
            }
        }
        return INSTANCE;
    }

    public void setOnTimerExpiredListener(OnTimerExpiredListener listener) {
        this.expiredListener = listener;
    }

    public LiveData<Long> getRemainingMs() {
        return remainingMsLiveData;
    }

    public LiveData<Boolean> getStopAtEndOfTrack() {
        return stopAtEndOfTrackLiveData;
    }

    public synchronized boolean isActive() {
        Boolean endOfTrack = stopAtEndOfTrackLiveData.getValue();
        return (endOfTrack != null && endOfTrack) || endTimeMs > System.currentTimeMillis();
    }

    public synchronized void startTimer(long durationMs) {
        cancelInternal();
        if (durationMs <= 0) {
            return;
        }
        stopAtEndOfTrackLiveData.postValue(false);
        endTimeMs = System.currentTimeMillis() + durationMs;
        remainingMsLiveData.postValue(durationMs);

        tickFuture = scheduler.scheduleAtFixedRate(() -> {
            long remaining;
            OnTimerExpiredListener listenerToNotify = null;
            synchronized (SleepTimerManager.this) {
                remaining = endTimeMs - System.currentTimeMillis();
                if (remaining <= 0) {
                    cancelInternal();
                    listenerToNotify = expiredListener;
                } else {
                    remainingMsLiveData.postValue(remaining);
                }
            }
            if (listenerToNotify != null) {
                listenerToNotify.onTimerExpired();
            }
        }, 1, 1, TimeUnit.SECONDS);
    }

    public synchronized void setStopAtEndOfTrack(boolean enabled) {
        cancelInternal();
        stopAtEndOfTrackLiveData.postValue(enabled);
    }

    public synchronized boolean consumeEndOfTrackStop() {
        Boolean active = stopAtEndOfTrackLiveData.getValue();
        if (active != null && active) {
            stopAtEndOfTrackLiveData.postValue(false);
            return true;
        }
        return false;
    }

    public synchronized void cancel() {
        cancelInternal();
    }

    private void cancelInternal() {
        if (tickFuture != null) {
            tickFuture.cancel(false);
            tickFuture = null;
        }
        endTimeMs = 0L;
        remainingMsLiveData.postValue(0L);
        stopAtEndOfTrackLiveData.postValue(false);
    }
}
