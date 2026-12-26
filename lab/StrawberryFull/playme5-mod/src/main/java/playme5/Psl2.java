package playme5;

import java.util.*;

/** PSL2: a tiny, sandboxed game language. Game files can only do maths, never touch the PC. */
public final class Psl2 {
    public static final int W = 64, H = 36;
    private interface Node { double get(Map<String, Double> v); }
    private record Line(String name, Node value) {}

    private final Map<String, Double> vars = new HashMap<>();
    private final List<Line> init = new ArrayList<>(), update = new ArrayList<>(), pixel = new ArrayList<>();
    private final Random random = new Random();
    private String src;
    private int at, depth;

    public Psl2(String code) {
        if (code.length() > 8000) throw new IllegalArgumentException("game code too long");
        List<Line> section = null;
        for (String raw : code.split("\n")) {
            String s = raw.replaceAll("#.*", "").trim();
            if (s.isEmpty()) continue;
            if (s.equals("init:")) section = init;
            else if (s.equals("update:")) section = update;
            else if (s.equals("pixel:")) section = pixel;
            else {
                int eq = s.indexOf('=');
                if (section == null || eq < 1) throw new IllegalArgumentException("bad line: " + s);
                src = s.substring(eq + 1).replace(" ", "");
                at = 0;
                Node n = compare();
                if (at != src.length()) throw new IllegalArgumentException("bad line: " + s);
                section.add(new Line(s.substring(0, eq).trim(), n));
            }
        }
        run(init);
    }

    public void input(String name, double value) { vars.put(name, value); }
    public double var(String name) { return vars.getOrDefault(name, 0.0); }
    public void update() { run(update); }

    public int color(int x, int y) {
        vars.put("x", (double) x);
        vars.put("y", (double) y);
        vars.put("r", 0.0); vars.put("g", 0.0); vars.put("b", 0.0);
        run(pixel);
        return 0xFF000000 | channel("r") << 16 | channel("g") << 8 | channel("b");
    }

    private int channel(String n) { return (int) (Math.max(0, Math.min(1, var(n))) * 255); }
    private void run(List<Line> lines) { for (Line l : lines) vars.put(l.name, l.value.get(vars)); }

    private boolean eat(String s) {
        if (!src.startsWith(s, at)) return false;
        at += s.length();
        return true;
    }

    private Node compare() {
        if (++depth > 40) throw new IllegalArgumentException("expression too deep");
        Node a = sum();
        for (String op : new String[] {"<=", ">=", "==", "<", ">"}) {
            if (eat(op)) {
                Node l = a, r = sum();
                a = switch (op) {
                    case "<=" -> v -> l.get(v) <= r.get(v) ? 1 : 0;
                    case ">=" -> v -> l.get(v) >= r.get(v) ? 1 : 0;
                    case "==" -> v -> l.get(v) == r.get(v) ? 1 : 0;
                    case "<" -> v -> l.get(v) < r.get(v) ? 1 : 0;
                    default -> v -> l.get(v) > r.get(v) ? 1 : 0;
                };
                break;
            }
        }
        depth--;
        return a;
    }

    private Node sum() {
        Node a = product();
        while (true) {
            Node l = a;
            if (eat("+")) { Node r = product(); a = v -> l.get(v) + r.get(v); }
            else if (eat("-")) { Node r = product(); a = v -> l.get(v) - r.get(v); }
            else return a;
        }
    }

    private Node product() {
        Node a = value();
        while (true) {
            Node l = a;
            if (eat("*")) { Node r = value(); a = v -> l.get(v) * r.get(v); }
            else if (eat("/")) { Node r = value(); a = v -> { double d = r.get(v); return d == 0 ? 0 : l.get(v) / d; }; }
            else if (eat("%")) { Node r = value(); a = v -> { double d = r.get(v); return d == 0 ? 0 : l.get(v) % d; }; }
            else return a;
        }
    }

    private Node value() {
        if (eat("-")) { Node n = value(); return v -> -n.get(v); }
        if (eat("(")) {
            Node n = compare();
            if (!eat(")")) throw new IllegalArgumentException("missing )");
            return n;
        }
        int start = at;
        while (at < src.length() && (Character.isLetterOrDigit(src.charAt(at)) || src.charAt(at) == '.' || src.charAt(at) == '_')) at++;
        String word = src.substring(start, at);
        if (word.isEmpty()) throw new IllegalArgumentException("syntax error: " + src);
        if (Character.isDigit(word.charAt(0))) { double d = Double.parseDouble(word); return v -> d; }
        if (!eat("(")) return v -> v.getOrDefault(word, 0.0);
        List<Node> a = new ArrayList<>();
        do a.add(compare()); while (eat(","));
        if (!eat(")")) throw new IllegalArgumentException("missing )");
        int need = switch (word) { case "min", "max" -> 2; case "clamp", "if" -> 3; default -> 1; };
        if (a.size() != need) throw new IllegalArgumentException(word + " needs " + need + " values");
        Node p = a.get(0), q = need > 1 ? a.get(1) : null, r = need > 2 ? a.get(2) : null;
        return switch (word) {
            case "abs" -> v -> Math.abs(p.get(v));
            case "floor" -> v -> Math.floor(p.get(v));
            case "sin" -> v -> Math.sin(p.get(v));
            case "cos" -> v -> Math.cos(p.get(v));
            case "random" -> v -> Math.floor(random.nextDouble() * p.get(v));
            case "min" -> v -> Math.min(p.get(v), q.get(v));
            case "max" -> v -> Math.max(p.get(v), q.get(v));
            case "clamp" -> v -> Math.max(q.get(v), Math.min(r.get(v), p.get(v)));
            case "if" -> v -> p.get(v) != 0 ? q.get(v) : r.get(v);
            default -> throw new IllegalArgumentException("unknown function " + word);
        };
    }
}
