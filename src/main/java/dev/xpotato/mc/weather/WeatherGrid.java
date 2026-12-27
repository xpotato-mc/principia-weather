package dev.xpotato.mc.weather;

import java.util.LinkedHashMap;
import java.util.Map;

/** One server-thread grid per active dimension. No block access or elapsed-time simulation. */
public final class WeatherGrid {
    public record Wind(double seaPa,double east,double south) {}
    private record Node(int x,int z,long time) {}
    public static final int CELL=32, INTERVAL=200, MAX_NODES=1024;
    private final long seed;
    private final Map<Node,Wind> cache=new LinkedHashMap<>(128,.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Node,Wind> e) { return size()>MAX_NODES; }
    };

    public WeatherGrid(long worldSeed,String dimension) {
        long salt=worldSeed;
        for (int i=0;i<dimension.length();i++) salt=31*salt+dimension.charAt(i);
        seed=mix(salt);
    }
    public int cachedNodes() { return cache.size(); }
    private static long mix(long n) {
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    private double noise(long i,long j) {
        return (mix(seed+i*0x9e3779b97f4a7c15L+j*0x632be59bd9b4e019L)>>>11)*0x1.0p-52-1;
    }
    private static double fade(double t) { return t*t*t*(10+t*(-15+6*t)); }
    private static double derivative(double t) { return 30*t*t*(1-t)*(1-t); }

    Wind field(int x,int z,long tick) {
        double p=101325,u=0,v=0;
        for (int i=0;i<2;i++) {
            double length=i==0?2048:512, amp=i==0?1600:240;
            double a=(x-tick*(i==0?.04:.06))/length, b=(z-tick*(i==0?.01:-.02))/length;
            long ix=(long)Math.floor(a), iz=(long)Math.floor(b);
            double f=fade(a-ix),g=fade(b-iz);
            double left=noise(ix,iz),right=noise(ix+1,iz),down=noise(ix,iz+1),diag=noise(ix+1,iz+1);
            double k=left-right-down+diag;
            p+=amp*(left+(right-left)*f+(down-left)*g+k*f*g);
            u-=amp/length*derivative(a-ix)*(right-left+k*g);
            v-=amp/length*derivative(b-iz)*(down-left+k*f);
        }
        return new Wind(p,2*u+5*v,2*v-5*u);
    }

    private Wind compute(Node n) { return field(n.x,n.z,n.time); }
    public Wind sample(int x,int z,long tick) {
        if (tick<0 || tick>Long.MAX_VALUE-INTERVAL || Math.abs((long)x)>30000000 || Math.abs((long)z)>30000000)
            throw new IllegalArgumentException("Outside supported coordinates");
        int x0=Math.floorDiv(x,CELL)*CELL,z0=Math.floorDiv(z,CELL)*CELL;
        long t0=tick-tick%INTERVAL;
        double p=0,u=0,v=0;
        for (int i=0;i<8;i++) {
            int a=x0+(i&1)*CELL,b=z0+((i>>1)&1)*CELL;
            long t=t0+(i>>2)*INTERVAL;
            double weight=(1-Math.abs(x-a)/(double)CELL)*(1-Math.abs(z-b)/(double)CELL)
                    *(1-Math.abs(tick-t)/(double)INTERVAL);
            if (weight==0) continue;
            var w=cache.computeIfAbsent(new Node(a,b,t),this::compute);
            p+=weight*w.seaPa; u+=weight*w.east; v+=weight*w.south;
        }
        return new Wind(p,u,v);
    }
}
