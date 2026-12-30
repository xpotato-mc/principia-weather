package dev.xpotato.mc.weather;

import static dev.xpotato.mc.weather.Moisture.*;

public final class MoistureTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Moisture contract");
    }

    public static void main(String[] args) {
        check(Math.abs(dewPointC(20, .5) - 9.26) < .02);
        check(Math.abs(vapourPressurePa(20, .5) - 1167) < 1);
        check(condensationRisk(20, .5, 9) && !condensationRisk(20, .5, 10));
        check(!condensationRisk(20, 0, -40) && condensationRisk(20, 1, 20));
        for (double c : new double[]{-40, -10, 0, 20, 50}) {
            check(dewPointC(c, 1) == c);
            for (int i=1; i<=100; i++) {
                double rh = i / 100.;
                double dew = dewPointC(c, rh);
                check(Double.isFinite(dew) && dew <= c);
                if (dew >= -40) check(Math.abs(vapourPressurePa(dew, 1) - vapourPressurePa(c, rh)) < 1e-8);
            }
        }
        for (int season=-20; season<=20; season++) {
            double normal = 20;
            double day = normal + season + 3, night = day - 6;
            double noon = relative(normal, season, day, true, false);
            double midnight = relative(normal, season, night, true, false);
            check(noon < midnight && midnight <= 1);
            check(relative(normal, season, day, false, true) < noon);
            check(relative(normal, season, day-2, true, true) >= .899999);
            if (midnight < 1) check(Math.abs(vapourPressurePa(day, noon)
                    - vapourPressurePa(night, midnight)) < 1e-8);
        }
        check(relative(20, 8, 28, true, false) < relative(20, -8, 12, true, false));
        System.out.println("Moisture checks passed");
    }
}
