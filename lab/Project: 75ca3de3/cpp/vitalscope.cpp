// vitalscope - LAB 75ca3de3 (Ferrous Pulse Monitor)
//
// Runs the vitalsd sibling binary, reads its one-line JSON snapshot,
// pulls out the four known numeric fields with a tiny hand-rolled
// scanner (no JSON library dependency), and prints a human-readable
// report with a couple of derived metrics.
//
// Usage: vitalscope [path-to-vitalsd]   (defaults to ./vitalsd)

#include <array>
#include <cstdio>
#include <iostream>
#include <memory>
#include <sstream>
#include <string>

struct Vitals {
    long uptime_s = -1;
    double load1 = -1.0;
    long mem_total_kb = -1;
    long mem_avail_kb = -1;
};

// Extracts the numeric value that follows `"key":` in a flat JSON
// object line. Good enough for vitalsd's known, fixed output shape.
static double extract_field(const std::string &json, const std::string &key) {
    std::string needle = "\"" + key + "\":";
    auto pos = json.find(needle);
    if (pos == std::string::npos) return -1.0;
    pos += needle.size();
    return std::stod(json.substr(pos));
}

static std::string run_and_capture(const std::string &cmd) {
    std::array<char, 256> buf{};
    std::string result;
    std::unique_ptr<FILE, decltype(&pclose)> pipe(popen(cmd.c_str(), "r"), pclose);
    if (!pipe) return result;
    while (fgets(buf.data(), buf.size(), pipe.get()) != nullptr) {
        result += buf.data();
    }
    return result;
}

static Vitals parse_vitals(const std::string &json) {
    Vitals v;
    v.uptime_s = static_cast<long>(extract_field(json, "uptime_s"));
    v.load1 = extract_field(json, "load1");
    v.mem_total_kb = static_cast<long>(extract_field(json, "mem_total_kb"));
    v.mem_avail_kb = static_cast<long>(extract_field(json, "mem_avail_kb"));
    return v;
}

static std::string format_duration(long seconds) {
    long h = seconds / 3600;
    long m = (seconds % 3600) / 60;
    long s = seconds % 60;
    std::ostringstream out;
    out << h << "h " << m << "m " << s << "s";
    return out.str();
}

int main(int argc, char **argv) {
    std::string daemon_path = (argc > 1) ? argv[1] : "./vitalsd";

    std::string raw = run_and_capture(daemon_path);
    if (raw.empty()) {
        std::cerr << "vitalscope: could not read output from " << daemon_path << "\n";
        return 1;
    }

    Vitals v = parse_vitals(raw);
    if (v.mem_total_kb <= 0) {
        std::cerr << "vitalscope: could not parse vitals snapshot\n";
        return 1;
    }

    double used_kb = static_cast<double>(v.mem_total_kb - v.mem_avail_kb);
    double used_pct = (used_kb / static_cast<double>(v.mem_total_kb)) * 100.0;

    std::cout << "=== LAB 75ca3de3 :: Ferrous Pulse Monitor ===\n";
    std::cout << "uptime        : " << format_duration(v.uptime_s) << "\n";
    std::cout << "load (1 min)  : " << v.load1 << "\n";
    std::cout << "memory used   : " << used_pct << "% ("
              << used_kb / 1024.0 << " MB of "
              << v.mem_total_kb / 1024.0 << " MB)\n";

    return 0;
}
