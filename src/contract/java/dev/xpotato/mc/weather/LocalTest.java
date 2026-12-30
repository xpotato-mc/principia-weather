package dev.xpotato.mc.weather;

import static dev.xpotato.mc.weather.LocalWind.*;
import static dev.xpotato.mc.weather.LocalWind.Cell.*;

public final class LocalTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) {
        Probe flat = (x,y,z) -> y<0 ? BLOCKED : OPEN;
        Probe wall = (x,y,z) -> x==1 && y==0 ? BLOCKED : OPEN;
        check(resolve(10,0,flat).east()==10);
        check(resolve(0,0,wall).up()==0);
        check(resolve(10,0,wall).up()>0);
        check(resolve(-10,0,wall).east()==0);
        check(resolve(0,10,wall).south()==10);
        check(resolve(10,0,(x,y,z)->y>0?BLOCKED:wall.at(x,y,z)).up()==0);
        check(resolve(10,0,(x,y,z)->x==1 && z<=0 ? BLOCKED:OPEN).south()>0);
        check(resolve(10,0,(x,y,z)->x<0?UNKNOWN:OPEN).east()==0);
        check(resolve(10,0,(x,y,z)->x>0?UNKNOWN:OPEN).east()==10);
        check(resolve(10,0,(x,y,z)->Math.abs(z)==2?BLOCKED:OPEN).east()==11.5);
        check(resolve(10,0,(x,y,z)->y<0 && x>=0?BLOCKED:OPEN).east()==11);
        check(resolve(10,10,(x,y,z)->x==-6 && z==-6?BLOCKED:OPEN).east()==0);
        int[] count={0};
        int max=0;
        for(int i=0;i<360;i++) {
            double a=Math.toRadians(i);
            count[0]=0;
            var flow=resolve(10*Math.cos(a),10*Math.sin(a),(x,y,z)->{
                count[0]++;
                check(Math.abs(x)<=8 && Math.abs(z)<=8 && Math.abs(y)<=2);
                return Math.abs(z)>=2 || y<0 ? BLOCKED:OPEN;
            });
            max=Math.max(max,count[0]);
            check(count[0]<=96 && Math.hypot(Math.hypot(flow.east(),flow.south()),flow.up())<=11.50001);
        }
        var grid=new WeatherGrid(123,"overworld");
        check(!CloudSignal.sample(grid,0,0,0,1).persistent());
        check(CloudSignal.score(.2,99500,99600)==0);
        check(CloudSignal.score(.9,99500,99600)==1);
        boolean sustained=false;
        for (int i=-4096;i<=4096;i+=64) {
            var signal=CloudSignal.sample(grid,i,0,3000,.85);
            check(signal.potential()>=0 && signal.potential()<=1);
            check(signal.equals(CloudSignal.sample(new WeatherGrid(123,"overworld"),i,0,3000,.85)));
            sustained |= signal.persistent();
        }
        check(sustained);
        System.out.println("Local tests passed. Peak probe count in rotation test: "+max);
    }
}
