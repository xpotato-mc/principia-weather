package dev.xpotato.mc.weather;
public class FlightTest {
    public static void main(String[] args) {
        var calm=Flight.impulse(3,.2,0,0,0,.003);
        if(calm.x()!=0 || calm.z()!=0) throw new AssertionError();
        var cross=Flight.impulse(3,0,0,0,8,.003);
        if(cross.z()<=0 || cross.z()!=-Flight.impulse(3,0,0,0,-8,.003).z()
            || cross.z()<=Flight.impulse(3,0,0,0,8,.00008).z()
            || Flight.impulse(3,0,0,-8,0,.003).x()>=0
            || Flight.impulse(3,0,0,8,0,.003).x()<=0) throw new AssertionError();
    }
}
