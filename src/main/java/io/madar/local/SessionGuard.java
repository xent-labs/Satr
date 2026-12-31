package io.madar.local;

/** Monotonic time only. Finishing is bounded by inactivity, not meeting length. */
final class SessionGuard {
    private long progressAt;
    private long retryWindow = -1;
    private int retries;
    void progress(long now){ progressAt = now; }
    boolean stalled(long now){ return now - progressAt >= 45_000L; }
    boolean mayReconnect(long now){
        if(retryWindow < 0 || now - retryWindow >= 60_000L){
            retryWindow = now;
            retries = 0;
        }
        return ++retries <= 2;
    }
    /** A failed session opens the editor only when it captured words worth showing. */
    static boolean opensEditor(boolean failed, boolean importing, boolean added){
        return added || (!failed && !importing);
    }
}
