package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;

import com.overdrive.remote.api.CarSnapshot;

import java.util.Locale;

/**
 * Display units chosen in Settings → Units: tyre pressure (bar, psi or kPa), temperature (°C or °F) and
 * distance (km or mi). "Automatic" follows the car (miles → psi). Only how numbers are shown changes;
 * commands sent to the car keep the car's own units.
 */
public final class Units {
    private Units() {}

    static Context app;
    static void init(Context c) { if (c != null && app == null) app = c.getApplicationContext(); }

    static SharedPreferences sp() { return app == null ? null : app.getSharedPreferences("od_units", 0); }
    static String get(String key) { SharedPreferences p = sp(); return p == null ? "auto" : p.getString(key, "auto"); }
    static void set(String key, String v) { SharedPreferences p = sp(); if (p != null) p.edit().putString(key, v).apply(); }

    /** The car's own preference, remembered from the last snapshot. */
    static boolean carMiles;
    static void seen(CarSnapshot s) { if (s != null) carMiles = "mi".equalsIgnoreCase(s.getDistanceUnit()); }

    // ---------------------------------------------------------------- distance
    public static boolean miles(CarSnapshot s) {
        String d = get("distance");
        if ("km".equals(d)) return false;
        if ("mi".equals(d)) return true;
        return s != null ? "mi".equalsIgnoreCase(s.getDistanceUnit()) : carMiles;
    }
    /** A distance in the chosen unit, e.g. "38.6 km" or "24.0 mi". */
    static String dist(Context c, double km) {
        boolean mi = miles(null);
        return String.format(java.util.Locale.getDefault(), "%.1f %s", mi ? km * 0.621371 : km, mi ? "mi" : "km");
    }
    public static String distUnit(CarSnapshot s) { return miles(s) ? "mi" : "km"; }
    /** Range in the chosen unit, or -1 if unknown. */
    public static int range(CarSnapshot s) {
        Integer r = s == null ? null : s.getRangeKm();
        if (r == null) return -1;
        return miles(s) ? (int) Math.round(r * 0.621371) : r;
    }

    // ---------------------------------------------------------------- pressure
    /** "bar", "psi" or "kPa". */
    public static String pUnit(CarSnapshot s) {
        String p = get("pressure");
        if ("bar".equals(p)) return "bar";
        if ("psi".equals(p)) return "psi";
        if ("kpa".equals(p)) return "kPa";
        return miles(s) ? "psi" : "bar";
    }
    public static String pUnit() { return pUnit(null); }
    /** The number only: 2.4, 35 or 240. */
    public static String pValue(double kpa) {
        String u = pUnit();
        if ("psi".equals(u)) return String.valueOf(Math.round(kpa / 6.89476));
        if ("kPa".equals(u)) return String.valueOf(Math.round(kpa));
        return String.format(Locale.getDefault(), "%.1f", kpa / 100.0);
    }
    /** "2.4 bar". */
    public static String p(double kpa) { return pValue(kpa) + " " + pUnit(); }

    // ---------------------------------------------------------------- temperature
    public static boolean fahrenheit() { return "f".equals(get("temp")); }
    static long conv(double c) { return Math.round(fahrenheit() ? c * 9 / 5 + 32 : c); }
    /** "27°" or "81°". */
    public static String temp(Double c) { return c == null ? "--" : conv(c) + "°"; }
    public static String temp(int c) { return conv(c) + "°"; }
    /** "27°C" or "81°F". */
    public static String tempU(Double c) { return c == null ? "--" : conv(c) + (fahrenheit() ? "°F" : "°C"); }
    public static String tempU(int c) { return conv(c) + (fahrenheit() ? "°F" : "°C"); }

    /** Distance on foot, for Find my car. */
    public static String walk(float m, CarSnapshot s) {
        if (miles(s)) return m < 300 ? Math.round(m * 3.28084) + " ft" : String.format(Locale.getDefault(), "%.1f mi", m / 1609.34);
        return m < 1000 ? Math.round(m) + " m" : String.format(Locale.getDefault(), "%.1f km", m / 1000);
    }
}
