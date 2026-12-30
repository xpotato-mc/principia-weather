package dev.xpotato.mc.weather;

/** Continuous diagnostic model. Does not control or predict vanilla weather. */
public record RegionalWeather(double cover, double intensity) {
    public enum Stage { CLEAR, CLOUDY, LIGHT, STEADY }
    public static final int OUTLOOK_TICKS = 1200;

    public RegionalWeather {
        if (!(cover >= 0 && cover <= 1 && intensity >= 0 && intensity <= cover))
            throw new IllegalArgumentException("Invalid cloud or precipitation fraction");
    }

    public Stage stage() {
        if (intensity >= .55) return Stage.STEADY;
        if (intensity >= .05) return Stage.LIGHT;
        return cover >= .4 ? Stage.CLOUDY : Stage.CLEAR;
    }

    private static double smooth(double low, double high, double n) {
        double t = Math.clamp((n-low)/(high-low),0.,1.);
        return t*t*(3-2*t);
    }

    // Translate two seeded cloud layers with the two existing pressure systems.
    private static double layer(WeatherGrid grid, double a, double b, long salt) {
        long i=(long)Math.floor(a), j=(long)Math.floor(b);
        double u=smooth(0,1,a-i), v=smooth(0,1,b-j);
        i+=salt;
        double near=(1-u)*grid.noise(i,j)+u*grid.noise(i+1,j);
        double far=(1-u)*grid.noise(i,j+1)+u*grid.noise(i+1,j+1);
        return (1-v)*near+v*far;
    }

    private static double cloud(WeatherGrid grid,int x,int z,long t,double humidity) {
        double broad=layer(grid,(x-.04*t)/384,(z-.01*t)/384,1824931);
        double detail=layer(grid,(x-.06*t)/128,(z+.02*t)/128,-732495);
        double lift=CloudSignal.sample(grid,x,z,t,humidity).potential();
        return smooth(.14,.92,.27+.32*broad+.17*detail+.58*lift+.32*(humidity-.5));
    }

    /** Hold the local moisture estimate fixed across the short history and outlook. */
    public static RegionalWeather sample(WeatherGrid grid,int x,int z,long tick,double humidity,boolean wet) {
        if (!(humidity>=0 && humidity<=1)) throw new IllegalArgumentException("Invalid humidity");
        double cover=cloud(grid,x,z,tick,humidity);
        if (!wet || humidity<=.38 || cover<=.45) return new RegionalWeather(cover,0);
        double past=cloud(grid,x,z,Math.max(0,tick-300),humidity);
        double older=cloud(grid,x,z,Math.max(0,tick-600),humidity);
        double sustained=Math.min(cover,Math.min(past,older));
        double rain=cover*smooth(.45,.88,sustained)*smooth(.38,.66,humidity)*smooth(0,600,tick);
        return new RegionalWeather(cover,rain);
    }
}
