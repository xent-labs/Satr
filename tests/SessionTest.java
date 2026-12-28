package io.madar.local;

public final class SessionTest {
    public static void main(String[] args) {
        SessionGuard g = new SessionGuard();
        for(long t=0;t<14_400_000L;t+=100){
            g.progress(t);
            if(g.stalled(t+100)) throw new AssertionError("progressing session");
        }
        g.progress(14_400_000L);
        if(g.stalled(14_444_999L) || !g.stalled(14_445_000L)) throw new AssertionError("timeout");
        if(!g.mayReconnect(0) || !g.mayReconnect(1000) || g.mayReconnect(59999) ||
            !g.mayReconnect(60000)) throw new AssertionError("retry window");
        System.out.println("PASS: simulated 4h of acknowledgements, inactivity timeout and reconnect budget");
    }
}
