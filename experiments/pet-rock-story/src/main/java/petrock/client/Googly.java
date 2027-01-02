package petrock.client;

/** One loose pupil in a round socket: gravity, a little friction, and it bounces off the rim. */
public final class Googly {
    private float x, y = -1, vx, vy, px, py = -1;

    /** kickX and kickY are how hard the socket was yanked this tick; the pupil goes the other way */
    public void step(float kickX, float kickY) {
        px = x; py = y;
        vx = (vx - kickX) * 0.93f;
        vy = (vy - kickY - 0.16f) * 0.93f;
        x += vx; y += vy;
        float d = (float) Math.hypot(x, y);
        if (d > 1) {
            float nx = x / d, ny = y / d, out = vx * nx + vy * ny;
            x = nx; y = ny;
            if (out > 0) { vx -= 1.65f * out * nx; vy -= 1.65f * out * ny; }
        }
    }

    public float x(float partial) { return px + (x - px) * partial; }
    public float y(float partial) { return py + (y - py) * partial; }
}
