package com.overdrive.remote.alive;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One model's 360 cameras as BYD set them up: the car's size, each camera's place and lens, and the join angles. */
final class AerialCal {
    final float L, W, aspect;
    /** In app order front, right, rear, left; the 20 numbers are described at {@link Aerial#ATTO3}. */
    final float[][] cams;
    /** Join angle from the bumper line and the width of the blend, in degrees. */
    final float[] front, rear;

    AerialCal(float L, float W, float aspect, float[][] cams, float[] front, float[] rear) {
        this.L = L; this.W = W; this.aspect = aspect; this.cams = cams; this.front = front; this.rear = rear;
    }

    /** Car type (persist.sys.car.type) to the project in BYD's 360 app, for the projects that carry camera settings. */
    private static final String TYPES = " 91=sc2e2 125=sc2eh 126=sc2eh 128=sc2eh 129=sc2eh 135=sc2eh 138=sc2eh 216=sc2eh 426=sc2eh"
        + " 191=ewe 197=hce25 198=hch25 209=hcepa 210=hcepa 213=hcepa 214=hcepa 217=hcepa 218=hcepa 459=hcepa"
        + " 235=mchh 242=mchh 243=mchh 250=mchh 259=mchh 260=mchh 472=mchh 266=ufejkl 276=sa6hd"
        + " 286=hceh 290=hceh 295=hceh 297=hceh 298=hceh 304=hceh 501=hceh 326=ha5hd 335=sa6h 373=hchrd 387=mche 418=sc3ep 510=ha3hu ";

    static String project(String carType) {
        Matcher m = Pattern.compile(" " + Pattern.quote(carType.trim()) + "=(\\w+)").matcher(TYPES);
        return m.find() ? m.group(1) : null;
    }

    /** The car type's project as BYD's 360 app on the car names it, or null when that app doesn't carry it. */
    static String project(String carType, org.json.JSONArray projects) {
        String p = project(carType);
        for (int i = 0; p != null && projects != null && i < projects.length(); i++)
            if (p.equalsIgnoreCase(projects.optString(i))) return projects.optString(i);
        return null;
    }

    /** Reads BYD's avm_config.yaml. Throws IllegalArgumentException when anything is missing or can't be right. */
    static AerialCal parse(String yaml) {
        float L = num(yaml, "veh_length_m", 3, 6.5), W = num(yaml, "veh_width_m", 1.4, 2.4), aspect = 0;
        // BYD measures from the rear axle; the app from the middle of the car.
        float mid = (num(yaml, "veh_axis_length_m", 2, 4) + num(yaml, "veh_fwhee12headDist_m", 0.3, 1.6) - num(yaml, "veh_rwhee12tailDist_m", 0.3, 1.6)) / 2;
        String[] names = {"front", "right", "rear", "left"};
        float[][] cams = new float[4][];
        for (int i = 0; i < 4; i++) {
            int a = yaml.indexOf("\"" + names[i] + "_fisheye\"");
            if (a < 0) throw new IllegalArgumentException(names[i]);
            int b = yaml.indexOf("camera_name:", a);
            String s = yaml.substring(a, b < 0 ? yaml.length() : b);
            if (!s.contains("\"EQUIDISTANT\"")) throw new IllegalArgumentException("lens");
            float w = num(s, "cam_int_w", 320, 8000), h = num(s, "cam_int_h", 240, 8000);
            if (i > 0 && Math.abs(w / h - aspect) > 1e-3) throw new IllegalArgumentException("aspect");
            aspect = w / h;
            float[] r = rotation(vec(s, "r_s2b", 7)), t = vec(s, "t_s2b", 6), c = new float[20];
            System.arraycopy(r, 0, c, 0, 9);
            c[9] = t[0] - mid; c[10] = t[1]; c[11] = t[2];
            if (Math.abs(c[9]) > L / 2 + 0.3 || Math.abs(c[10]) > W / 2 + 0.4 || !(c[11] > 0.2 && c[11] < 2.5)) throw new IllegalArgumentException("place");
            // Each camera must look out of its own side and not up.
            double y = Math.toRadians(Aerial.YAW[i]);
            if (r[6] * Math.cos(y) + r[7] * Math.sin(y) < 0.2 || r[8] > 0.2) throw new IllegalArgumentException("direction");
            c[12] = num(s, "cam_int_fx", 50, 4000) / w; c[13] = num(s, "cam_int_fy", 50, 4000) / w;
            if (!(c[12] > 0.1 && c[12] < 0.6 && c[13] > 0.1 && c[13] < 0.6)) throw new IllegalArgumentException("focal");
            for (int k = 0; k < 4; k++) c[14 + k] = num(s, "distortCoeff_kc" + (k + 2), -2, 2);
            c[18] = num(s, "cam_int_cu", 0, w) / w - 0.5f; c[19] = num(s, "cam_int_cv", 0, h) / h - 0.5f;
            cams[i] = c;
        }
        return new AerialCal(L, W, aspect, cams, seam(yaml, 'F'), seam(yaml, 'B'));
    }

    private static float[] seam(String s, char end) {
        return new float[]{ num(s, "stitch_angle_" + end + "L", 1, 89), num(s, "fusion_angle_" + end + "L", 1, 60) };
    }

    private static String value(String s, String key) {
        Matcher m = Pattern.compile("(?m)^\\s*" + key + ":\\s*([^#\\r\\n]+)").matcher(s);
        if (!m.find()) throw new IllegalArgumentException(key);
        return m.group(1).trim();
    }
    private static float num(String s, String key, double min, double max) {
        float v = Float.parseFloat(value(s, key));
        if (!(v >= min && v <= max)) throw new IllegalArgumentException(key);
        return v;
    }
    private static float[] vec(String s, String key, double max) {
        String[] p = value(s, key).replaceAll("[\\[\\]\\s]", "").split(",");
        if (p.length != 3) throw new IllegalArgumentException(key);
        float[] v = new float[3];
        for (int i = 0; i < 3; i++) {
            v[i] = Float.parseFloat(p[i]);
            if (!(Math.abs(v[i]) <= max)) throw new IllegalArgumentException(key);
        }
        return v;
    }

    /** Rotation vector to matrix, by columns. */
    private static float[] rotation(float[] r) {
        double a = Math.sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2]);
        if (a < 1e-6) throw new IllegalArgumentException("turn");
        double x = r[0] / a, y = r[1] / a, z = r[2] / a, c = Math.cos(a), s = Math.sin(a), t = 1 - c;
        return new float[]{ (float) (t*x*x + c), (float) (t*x*y + s*z), (float) (t*x*z - s*y),
            (float) (t*x*y - s*z), (float) (t*y*y + c), (float) (t*y*z + s*x),
            (float) (t*x*z + s*y), (float) (t*y*z - s*x), (float) (t*z*z + c) };
    }
}
