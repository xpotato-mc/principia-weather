package dev.xpotato.mc.weather;

import static dev.xpotato.mc.weather.InstrumentScale.*;

public final class InstrumentTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        check(celsius(273.15) == 0 && celsius(260.05) == -13.1 && celsius(300) == 26.9);
        check(percent(0) == 0 && percent(.653) == 65 && percent(1) == 100);
        check(speed(1.99) == 1.9 && speed(4.98) == 4.9 && speed(15.999) == 15.9);
        check(speed(2) == 2 && speed(5) == 5 && speed(16) == 16);
        check(from(0, 0) == From.CALM && from(0, -.099) == From.CALM);
        check(from(0, 1) == From.N && from(-1, 1) == From.NE);
        check(from(-1, 0) == From.E && from(-1, -1) == From.SE);
        check(from(0, -1) == From.S && from(1, -1) == From.SW);
        check(from(1, 0) == From.W && from(1, 1) == From.NW);
        check(from(.4, 1) == From.N && from(.42, 1) == From.NW);
        System.out.println("Weather instrument checks passed");
    }
}
