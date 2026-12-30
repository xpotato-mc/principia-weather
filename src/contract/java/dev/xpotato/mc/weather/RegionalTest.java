package dev.xpotato.mc.weather;

import static dev.xpotato.mc.weather.RegionalWeather.*;

public final class RegionalTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        var grid=new WeatherGrid(123,"overworld");
        int[] counts=new int[4];
        double peak=0;
        int transitions=0;
        for (int x=-2048; x<=2048; x+=256) {
            var last=sample(grid,x,-64,0,.68,true);
            check(last.intensity()==0);
            for (int t=20;t<=48000;t+=20) {
                var w=sample(grid,x,-64,t,.68,true);
                counts[w.stage().ordinal()]++;
                double delta=Math.max(Math.abs(last.cover()-w.cover()),Math.abs(last.intensity()-w.intensity()));
                peak=Math.max(peak,delta);
                check(Math.abs(w.stage().ordinal()-last.stage().ordinal())<=1);
                if (w.stage()!=last.stage()) transitions++;
                if (t%1200==0) {
                    check(sample(grid,x,-64,t,.68,false).intensity()==0);
                    check(sample(grid,x,-64,t,.25,true).intensity()==0);
                    check(w.equals(sample(new WeatherGrid(123,"overworld"),x,-64,t,.68,true)));
                    var next=sample(grid,x+1,-64,t,.68,true);
                    check(Math.abs(next.cover()-w.cover())<.08 && Math.abs(next.intensity()-w.intensity())<.12);
                }
                last=w;
            }
        }
        for(int n:counts) check(n>0);
        check(peak<.12 && transitions>0 && grid.cachedNodes()<=WeatherGrid.MAX_NODES);
        System.out.println("Regional stages "+java.util.Arrays.toString(counts)+" transitions "+transitions+" max delta/20 ticks "+peak);
    }
}
