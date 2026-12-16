package com.winlator.latchi;

/** Battery temperature is NOT SoC/CPU/GPU temperature. Platform critical status is independent. */
public final class ThermalPolicy {
    public static final int DEFAULT_CUTOFF=43;
    public static int cutoff(int input){return input==40||input==42||input==43?input:DEFAULT_CUTOFF;}
    public static float batteryCelsius(int tenths){return tenths>0&&tenths<=1000?tenths/10f:Float.NaN;}
    public static boolean shouldStop(float batteryCelsius,int cutoff,int platformStatus){return platformStatus>=4||Float.isFinite(batteryCelsius)&&batteryCelsius>=cutoff(cutoff);}
    private ThermalPolicy(){}
}
