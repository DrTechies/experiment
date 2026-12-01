/*
 * vitalsd - LAB 75ca3de3 (Ferrous Pulse Monitor)
 *
 * Reads a single snapshot of system vitals from /proc and prints it
 * as a compact single-line JSON object to stdout. Designed to be run
 * once per call (cron/daemon-friendly) rather than looping forever.
 *
 * Fields:
 *   uptime_s      - seconds since boot (float, truncated to int here)
 *   load1         - 1-minute load average
 *   mem_total_kb  - total memory, kB
 *   mem_avail_kb  - available memory, kB
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static long read_uptime_seconds(void) {
    FILE *f = fopen("/proc/uptime", "r");
    if (!f) return -1;
    double up = -1.0;
    if (fscanf(f, "%lf", &up) != 1) up = -1.0;
    fclose(f);
    return (long)up;
}

static double read_load1(void) {
    FILE *f = fopen("/proc/loadavg", "r");
    if (!f) return -1.0;
    double l1 = -1.0;
    if (fscanf(f, "%lf", &l1) != 1) l1 = -1.0;
    fclose(f);
    return l1;
}

/* Pulls MemTotal and MemAvailable (kB) out of /proc/meminfo. */
static void read_mem(long *total_kb, long *avail_kb) {
    *total_kb = -1;
    *avail_kb = -1;
    FILE *f = fopen("/proc/meminfo", "r");
    if (!f) return;

    char line[256];
    while (fgets(line, sizeof(line), f)) {
        long value;
        if (sscanf(line, "MemTotal: %ld kB", &value) == 1) {
            *total_kb = value;
        } else if (sscanf(line, "MemAvailable: %ld kB", &value) == 1) {
            *avail_kb = value;
        }
    }
    fclose(f);
}

int main(void) {
    long uptime_s = read_uptime_seconds();
    double load1 = read_load1();
    long mem_total_kb, mem_avail_kb;
    read_mem(&mem_total_kb, &mem_avail_kb);

    printf(
        "{\"uptime_s\":%ld,\"load1\":%.2f,\"mem_total_kb\":%ld,\"mem_avail_kb\":%ld}\n",
        uptime_s, load1, mem_total_kb, mem_avail_kb
    );

    return 0;
}
