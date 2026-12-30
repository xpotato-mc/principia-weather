package dev.xpotato.mc.weather;

/** Project the observer's moisture onto the moving pressure and cloud fields.
 * No remote terrain lookup. The outer world edge is clamped to the grid. */
public final class Horizon {
    private Horizon() {}
    private static final int[] OFFSET = {160,113,0,-113,-160,-113,0,113};
    public static long sample(WeatherGrid grid,int x,int z,long tick,double rh) {
        long packed=0;
        for (int i=0;i<8;i++) {
            int a=Math.clamp(x+OFFSET[i],-30000000,30000000);
            int b=Math.clamp(z+OFFSET[(i+6)%8],-30000000,30000000);
            var cell=RegionalWeather.sample(grid,a,b,tick,rh,true);
            packed |= (Math.round(cell.cover()*15) | (Math.round(cell.intensity()*15)<<4)) << (i*8);
        }
        return packed;
    }
}
