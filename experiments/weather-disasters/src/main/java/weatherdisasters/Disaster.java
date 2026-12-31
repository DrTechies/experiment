package weatherdisasters;

public enum Disaster {
    FLOOD, TORNADO, LIGHTNING, HAIL, EARTHQUAKE;
    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    public int bit() { return 1 << ordinal(); }
}
