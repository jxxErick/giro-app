// Generates the synthetic replay files used on the emulator (RNF09).
// Usage: node tools/make-replay.mjs  -> writes app/src/debug/assets/replay/*.csv
import { mkdirSync, writeFileSync } from "node:fs";

const OUT = "app/src/debug/assets/replay";
const EARTH = 6371008.8;
const BASE = { lat: -15.7942, lon: -47.8822 };

// Deterministic noise so the files do not change between runs
let seed = 42;
const rand = () => ((seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648);
const gauss = () => Math.sqrt(-2 * Math.log(rand() + 1e-12)) * Math.cos(2 * Math.PI * rand());

const toLatLon = (east, north) => ({
  lat: BASE.lat + (north / EARTH) * (180 / Math.PI),
  lon: BASE.lon + (east / (EARTH * Math.cos((BASE.lat * Math.PI) / 180))) * (180 / Math.PI),
});

/** Walks a polyline (meters) and returns the position at distance s. */
function along(path, s) {
  let left = s;
  for (let i = 1; i < path.length; i++) {
    const [ax, ay] = path[i - 1];
    const [bx, by] = path[i];
    const len = Math.hypot(bx - ax, by - ay);
    if (left <= len) return [ax + ((bx - ax) * left) / len, ay + ((by - ay) * left) / len];
    left -= len;
  }
  return path[path.length - 1];
}

function row(t, east, north, alt, speed, quality) {
  const { lat, lon } = toLatLon(east + gauss() * quality.pos, north + gauss() * quality.pos);
  const v = Math.max(0, speed + gauss() * quality.speed * (speed > 0.3 ? 1 : 0.2));
  return [
    t.toFixed(2),
    lat.toFixed(7),
    lon.toFixed(7),
    (alt + gauss() * 0.8).toFixed(1),
    v.toFixed(2),
    (quality.hacc + rand() * 2).toFixed(1),
    (quality.sacc + rand() * 0.2).toFixed(2),
    quality.sats + Math.floor(rand() * 3),
  ].join(",");
}

const HEADER = "t_s,lat,lon,alt_m,speed_mps,hacc_m,speedacc_mps,sats";
const GOOD = { pos: 1.5, speed: 0.15, hacc: 3.5, sacc: 0.3, sats: 11 };

/**
 * A city loop: legs with a target speed (km/h) and a stop (s) at their end.
 * Speeds follow acceleration and braking limits, so the stats and colors look real.
 */
function cityRide() {
  const legs = [
    { to: [0, 0], kmh: 0, stop: 8 },
    { to: [600, 0], kmh: 50, stop: 25 },
    { to: [600, 900], kmh: 60, stop: 0 },
    { to: [2600, 1400], kmh: 110, stop: 0 },
    { to: [4200, 1500], kmh: 90, stop: 30 },
    { to: [4300, 600], kmh: 40, stop: 15 },
    { to: [2400, -300], kmh: 80, stop: 0 },
    { to: [900, -500], kmh: 60, stop: 20 },
    { to: [0, 0], kmh: 40, stop: 10 },
  ];
  const path = legs.map((l) => l.to);
  const ends = [0];
  for (let i = 1; i < path.length; i++) {
    ends.push(ends[i - 1] + Math.hypot(path[i][0] - path[i - 1][0], path[i][1] - path[i - 1][1]));
  }
  const total = ends[ends.length - 1];
  const ACC = 2.2;
  const BRAKE = 3.0;
  const lines = [HEADER];
  let s = 0;
  let v = 0;
  let t = 0;
  let hold = legs[0].stop;
  let leg = 1;
  const dt = 0.05;
  let nextOut = 0;
  while (leg < legs.length) {
    const target = legs[leg].kmh / 3.6;
    let limit = target;
    // Brake in time for the next lower speed or stop
    for (let k = leg; k < legs.length; k++) {
      const end = ends[k];
      const endSpeed = legs[k].stop > 0 ? 0 : (legs[k + 1]?.kmh ?? 0) / 3.6;
      limit = Math.min(limit, Math.sqrt(endSpeed ** 2 + 2 * BRAKE * Math.max(0, end - s)));
      if (legs[k].stop > 0) break;
    }
    if (hold > 0) {
      hold -= dt;
      v = 0;
    } else if (v < limit) {
      v = Math.min(limit, v + ACC * dt * (1 - v / 40));
    } else {
      v = Math.max(limit, v - BRAKE * dt);
    }
    s = Math.min(total, s + v * dt);
    if (s >= ends[leg] - 0.05 && (legs[leg].stop === 0 || v < 0.05)) {
      if (legs[leg].stop > 0) {
        hold = legs[leg].stop;
        v = 0;
      }
      leg++;
    }
    t += dt;
    if (t >= nextOut) {
      const [e, n] = along(path, s);
      const alt = 1050 + 18 * Math.sin(s / 900) + 6 * Math.sin(s / 260);
      lines.push(row(nextOut, e, n, alt, v, GOOD));
      nextOut += 1;
    }
  }
  // Come to a full stop and wait at the end
  for (let k = 0; k < 12 / dt; k++) {
    v = Math.max(0, v - BRAKE * dt);
    s = Math.min(total, s + v * dt);
    t += dt;
    if (t >= nextOut) {
      const [e, n] = along(path, s);
      lines.push(row(nextOut, e, n, 1050, v, GOOD));
      nextOut += 1;
    }
  }
  return lines;
}

/** Three drag runs on a straight road at 5 Hz; the last one with weak GPS (doubtful). */
function dragRuns() {
  const lines = [HEADER];
  const dt = 0.01;
  let t = 0;
  let s = 0;
  let nextOut = 0;
  const out = (v, quality) => {
    while (t >= nextOut) {
      lines.push(row(nextOut, s, 0, 1080 + s * 0.002, v, quality));
      nextOut = +(nextOut + 0.2).toFixed(2);
    }
  };
  const runs = [
    { a0: 7.2, vmax: 52, top: 38, quality: GOOD },
    { a0: 7.6, vmax: 52, top: 36, quality: GOOD },
    { a0: 6.8, vmax: 50, top: 33, quality: { ...GOOD, sacc: 1.2, sats: 6, hacc: 9 } },
  ];
  for (const run of runs) {
    for (let k = 0; k < 7 / dt; k++, t += dt) out(0, run.quality);
    let v = 0;
    while (v < run.top) {
      v += run.a0 * (1 - v / run.vmax) * dt;
      s += v * dt;
      t += dt;
      out(v, run.quality);
    }
    for (let k = 0; k < 2 / dt; k++, t += dt) {
      s += v * dt;
      out(v, run.quality);
    }
    while (v > 0) {
      v = Math.max(0, v - 8.5 * dt);
      s += v * dt;
      t += dt;
      out(v, run.quality);
    }
  }
  for (let k = 0; k < 4 / dt; k++, t += dt) out(0, GOOD);
  return lines;
}

mkdirSync(OUT, { recursive: true });
writeFileSync(`${OUT}/role-cidade.csv`, cityRide().join("\n") + "\n");
writeFileSync(`${OUT}/arrancada.csv`, dragRuns().join("\n") + "\n");
console.log("ok");
