// viewer.ts - LAB 75ca3de3 (Ferrous Pulse Monitor)
//
// Reads a vitalsd JSON snapshot (piped on stdin, or from a file given
// as argv[2]) and renders a small ASCII bar chart of load and memory
// usage to the terminal. Compiled to plain JS and run with node.
//
// Usage:
//   ./vitalsd | node viewer.js
//   node viewer.js snapshot.json

import * as fs from "fs";

interface Vitals {
    uptime_s: number;
    load1: number;
    mem_total_kb: number;
    mem_avail_kb: number;
}

function readInput(): string {
    const fileArg = process.argv[2];
    if (fileArg) {
        return fs.readFileSync(fileArg, "utf8");
    }
    return fs.readFileSync(0, "utf8"); // stdin
}

function parseVitals(raw: string): Vitals {
    const line = raw.trim().split("\n")[0];
    return JSON.parse(line) as Vitals;
}

function bar(fraction: number, width: number): string {
    const clamped = Math.max(0, Math.min(1, fraction));
    const filled = Math.round(clamped * width);
    return "#".repeat(filled) + "-".repeat(width - filled);
}

function main(): void {
    const v = parseVitals(readInput());

    const usedKb = v.mem_total_kb - v.mem_avail_kb;
    const usedFraction = usedKb / v.mem_total_kb;
    const loadFraction = Math.min(v.load1 / 4, 1); // assume 4 "lanes" for the bar

    console.log("=== LAB 75ca3de3 :: Ferrous Pulse Monitor (viewer) ===");
    console.log(
        `load1  [${bar(loadFraction, 30)}] ${v.load1.toFixed(2)}`
    );
    console.log(
        `memory [${bar(usedFraction, 30)}] ${(usedFraction * 100).toFixed(1)}%`
    );
    console.log(`uptime: ${v.uptime_s}s`);
}

main();
