"use strict";
// viewer.ts - LAB 75ca3de3 (Ferrous Pulse Monitor)
//
// Reads a vitalsd JSON snapshot (piped on stdin, or from a file given
// as argv[2]) and renders a small ASCII bar chart of load and memory
// usage to the terminal. Compiled to plain JS and run with node.
//
// Usage:
//   ./vitalsd | node viewer.js
//   node viewer.js snapshot.json
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
const fs = __importStar(require("fs"));
function readInput() {
    const fileArg = process.argv[2];
    if (fileArg) {
        return fs.readFileSync(fileArg, "utf8");
    }
    return fs.readFileSync(0, "utf8"); // stdin
}
function parseVitals(raw) {
    const line = raw.trim().split("\n")[0];
    return JSON.parse(line);
}
function bar(fraction, width) {
    const clamped = Math.max(0, Math.min(1, fraction));
    const filled = Math.round(clamped * width);
    return "#".repeat(filled) + "-".repeat(width - filled);
}
function main() {
    const v = parseVitals(readInput());
    const usedKb = v.mem_total_kb - v.mem_avail_kb;
    const usedFraction = usedKb / v.mem_total_kb;
    const loadFraction = Math.min(v.load1 / 4, 1); // assume 4 "lanes" for the bar
    console.log("=== LAB 75ca3de3 :: Ferrous Pulse Monitor (viewer) ===");
    console.log(`load1  [${bar(loadFraction, 30)}] ${v.load1.toFixed(2)}`);
    console.log(`memory [${bar(usedFraction, 30)}] ${(usedFraction * 100).toFixed(1)}%`);
    console.log(`uptime: ${v.uptime_s}s`);
}
main();
