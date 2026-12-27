package dev.xpotato.mc.weather;

public final class GridTest {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    public static void main(String[] args) {
        var a=new WeatherGrid(42,"minecraft:overworld");
        var b=new WeatherGrid(42,"minecraft:overworld");
        var ref=a.sample(-33,17,199);
        check(a.cachedNodes()==8);
        check(!ref.equals(new WeatherGrid(43,"minecraft:overworld").sample(-33,17,199)));
        check(!ref.equals(new WeatherGrid(42,"test:other").sample(-33,17,199)));
        var random=new java.util.Random(42);
        var errors=new double[10000];
        for(int n=0;n<errors.length;n++) {
            int x=random.nextInt(-10000,10000), z=random.nextInt(-10000,10000), t=random.nextInt(48000);
            var w=a.sample(x,z,t);
            var direct=a.field(x,z,t);
            errors[n]=Math.hypot(w.east()-direct.east(),w.south()-direct.south());
            check(w.seaPa()>99000 && w.seaPa()<104000 && a.cachedNodes()<=WeatherGrid.MAX_NODES);
        }
        java.util.Arrays.sort(errors);
        System.out.println("Regional wind interpolation p95 (m/s) "+errors[9499]);
        check(errors[9499]<.5);
        check(a.cachedNodes()==WeatherGrid.MAX_NODES && a.sample(-33,17,199).equals(ref));
        check(b.sample(-33,17,199).equals(ref));
        check(a.sample(-64,32,200).equals(a.field(-64,32,200)));
        check(a.sample(0,0,0).equals(a.field(0,0,0)));
        check(Double.isFinite(a.sample(30000000,-30000000,100000000000L).east()));
    }
}
