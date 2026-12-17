package com.overdrive.remote.alive;

/**
 * Where each camera sits inside a recorded clip. OverDrive writes all four cameras into one video,
 * so showing a single camera means cropping to its part of the frame. The positions match OverDrive's
 * own player (ZoomableVideoView.regionFor):
 *
 *   grid      Front | Right        dashcam   Front, full width, top 70%
 *             Rear  | Left                   Left | Rear | Right, bottom 30%
 *
 * Plain maths with no Android classes, so it can be checked off a phone.
 */
final class ClipRegion {
    private ClipRegion() {}

    /** Same order as Live view's camera buttons. */
    static final int ALL = 0, FRONT = 1, RIGHT = 2, REAR = 3, LEFT = 4;
    static final String[] NAMES = {"All", "Front", "Right", "Rear", "Left"};
    static final float SPLIT = 0.70f, THIRD = 1f / 3f;

    /** {x, y, width, height} of a camera, as fractions of the frame. */
    static float[] of(boolean dashcam, int cam) {
        if (dashcam) {
            switch (cam) {
                case FRONT: return new float[]{0f, 0f, 1f, SPLIT};
                case LEFT: return new float[]{0f, SPLIT, THIRD, 1f - SPLIT};
                case REAR: return new float[]{THIRD, SPLIT, THIRD, 1f - SPLIT};
                case RIGHT: return new float[]{2 * THIRD, SPLIT, THIRD, 1f - SPLIT};
            }
        } else {
            switch (cam) {
                case FRONT: return new float[]{0f, 0f, .5f, .5f};
                case RIGHT: return new float[]{.5f, 0f, .5f, .5f};
                case REAR: return new float[]{0f, .5f, .5f, .5f};
                case LEFT: return new float[]{.5f, .5f, .5f, .5f};
            }
        }
        return new float[]{0f, 0f, 1f, 1f};
    }

    static float[] mix(float[] a, float[] b, float t) {
        float[] r = new float[4];
        for (int i = 0; i < 4; i++) r[i] = a[i] + (b[i] - a[i]) * t;
        return r;
    }

    /** Where region r lands in a vw x vh view without stretching: {left, top, right, bottom}. */
    static float[] fit(float[] r, int videoW, int videoH, float vw, float vh) {
        float aspect = (r[2] * videoW) / (r[3] * videoH);
        float w = vw, h = vh;
        if (aspect < vw / vh) w = vh * aspect; else h = vw / aspect;
        return new float[]{(vw - w) / 2f, (vh - h) / 2f, (vw + w) / 2f, (vh + h) / 2f};
    }

    /**
     * TextureView stretches the frame over the whole view; this is the {scaleX, scaleY, moveX, moveY}
     * that puts region r exactly on the fitted rectangle.
     */
    static float[] transform(float[] r, float[] fit, float vw, float vh) {
        float sx = (fit[2] - fit[0]) / (r[2] * vw), sy = (fit[3] - fit[1]) / (r[3] * vh);
        return new float[]{sx, sy, fit[0] - r[0] * vw * sx, fit[1] - r[1] * vh * sy};
    }

    /** The camera under a tap while all four are showing. */
    static int at(boolean dashcam, float x, float y, float[] fit) {
        float fx = (x - fit[0]) / (fit[2] - fit[0]), fy = (y - fit[1]) / (fit[3] - fit[1]);
        if (dashcam) return fy < SPLIT ? FRONT : fx < THIRD ? LEFT : fx < 2 * THIRD ? REAR : RIGHT;
        return fy < .5f ? (fx < .5f ? FRONT : RIGHT) : (fx < .5f ? REAR : LEFT);
    }
}
