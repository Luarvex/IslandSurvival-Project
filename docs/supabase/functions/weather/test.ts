// node --experimental-strip-types test.ts — checks reduceWeather against real agency replies
// (fixtures/: F-C0032-001 and O-A0002-001 as read on 2026-11-14 around 22:10 Taiwan time).
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { reduceWeather, SEATS } from "./index.ts";

const load = (f: string) => JSON.parse(readFileSync(new URL(`./fixtures/${f}`, import.meta.url), "utf8"));
const forecast = load("F-C0032-001.json");
const rain = load("O-A0002-001.json");
const at = (s: string) => Date.parse(s);

test("all 22 cities, the forecast block holding now, and the gauges near each seat", () => {
  const r = reduceWeather(forecast, rain, at("2026-11-14T22:15:00+08:00"));
  assert.equal(Object.keys(r.cities).length, 22);
  assert.equal(Object.keys(SEATS).length, 22);
  // 臺北市 is in the reply: the block 18:00–06:00.
  assert.equal(r.cities["臺北市"].wx, "陰時多雲短暫陣雨");
  // Not in this (one-city) reply: no forecast for it.
  assert.equal(r.cities["高雄市"].wx, null);
  // 基隆's gauge sits beside the seat; dry for the past 10 minutes and hour.
  assert.deepEqual(r.cities["基隆市"], { wx: null, rain10: 0, rain1h: 0, gauges: 1 });
  // 九份二山 is ~19 km from 南投's seat: used, as fewer than three are within 10 km.
  assert.equal(r.cities["南投縣"].gauges, 1);
  // Nothing within 25 km of 高雄 in this sample: no rain reading, only the forecast.
  assert.deepEqual(r.cities["高雄市"], { wx: null, rain10: null, rain1h: null, gauges: 0 });
});

test("the next block once the first is over, and the first before any has started", () => {
  assert.equal(reduceWeather(forecast, rain, at("2026-11-15T09:00:00+08:00")).cities["臺北市"].wx, "陰短暫陣雨");
  assert.equal(reduceWeather(forecast, rain, at("2026-11-14T12:00:00+08:00")).cities["臺北市"].wx, "陰時多雲短暫陣雨");
});

test("readings over an hour old, missing (-99) and odd values are left out; T (trace) counts a little", () => {
  assert.equal(reduceWeather(forecast, rain, at("2026-11-14T23:30:00+08:00")).cities["基隆市"].gauges, 0);
  const odd = structuredClone(rain);
  odd.records.Station[1].RainfallElement.Past10Min.Precipitation = "-99";
  assert.equal(reduceWeather(forecast, odd, at("2026-11-14T22:15:00+08:00")).cities["基隆市"].gauges, 0);
  odd.records.Station[1].RainfallElement.Past10Min.Precipitation = "T";
  assert.equal(reduceWeather(forecast, odd, at("2026-11-14T22:15:00+08:00")).cities["基隆市"].rain10, 0.1);
  // Garbage in: an empty reply, not a crash.
  const empty = reduceWeather({}, null, Date.now());
  assert.equal(Object.keys(empty.cities).length, 22);
  assert.ok(Object.values(empty.cities).every((c) => c.wx === null && c.gauges === 0));
});

test("the median of several gauges, so one wet hillside doesn't make the whole city rain", () => {
  const many = structuredClone(rain);
  const base = many.records.Station[1];
  many.records.Station = [0, 0, 2.5].map((r10, i) => {
    const s = structuredClone(base);
    s.StationId = `X${i}`;
    s.RainfallElement.Past10Min.Precipitation = String(r10);
    return s;
  });
  const c = reduceWeather(forecast, many, at("2026-11-14T22:15:00+08:00")).cities["基隆市"];
  assert.equal(c.gauges, 3);
  assert.equal(c.rain10, 0);
});
