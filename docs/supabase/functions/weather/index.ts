// 孤島求生 · 天氣（競賽版 0.83.1）— Supabase Edge Function `weather`
//
// The app's 「島上的天氣」 for Taiwan's 22 counties and cities, from the Central Weather
// Administration's open data (政府資料開放授權條款: free, commercial use allowed, credit
// 「中央氣象署」):
//   F-C0032-001  今明 36 小時天氣預報 — the sky (晴 / 多雲 / 陰), fog, thunder, snow
//   O-A0002-001  自動雨量站 — rain in the past 10 minutes and hour, near each city's seat
// Both are read at most once every 10 minutes and kept in public.weather_cache
// (docs/supabase/weather.sql), so the agency sees ~300 requests a day however many players
// there are. The phone takes all 22 at once and picks its own city, so the city a player
// chose never leaves the phone. The app turns each city's numbers into a kind of weather
// (domain/Weather.kt, WeatherRules.combine).
//
// Deploy (docs/supabase/README.md 10a-16): Edge Functions → Deploy a new function → name
// `weather`, paste this file, turn "Verify JWT" off (it's public, read-only weather), and add the
// secret CWA_API_KEY (the agency's 授權碼). Local check: node --experimental-strip-types test.ts

/** Each city's seat (WGS84), where its rain is read; names as the agency writes them (臺). */
export const SEATS: Record<string, [number, number]> = {
  "基隆市": [25.1276, 121.7392], "臺北市": [25.0375, 121.5637], "新北市": [25.012, 121.4657],
  "桃園市": [24.9937, 121.301], "新竹市": [24.8138, 120.9675], "新竹縣": [24.8383, 121.0177],
  "苗栗縣": [24.5602, 120.8214], "臺中市": [24.1477, 120.6736], "彰化縣": [24.0758, 120.544],
  "南投縣": [23.9157, 120.6639], "雲林縣": [23.7093, 120.5431], "嘉義市": [23.4801, 120.4491],
  "嘉義縣": [23.459, 120.3329], "臺南市": [22.9999, 120.227], "高雄市": [22.6273, 120.3014],
  "屏東縣": [22.669, 120.4862], "宜蘭縣": [24.757, 121.7533], "花蓮縣": [23.9871, 121.6015],
  "臺東縣": [22.7583, 121.1444], "澎湖縣": [23.5655, 119.5793], "金門縣": [24.4342, 118.3172],
  "連江縣": [26.1597, 119.9497],
};

/** Rain gauges within this distance of a seat count for it… */
const NEAR_KM = 10;
/** …or, with fewer than MIN_GAUGES there, the nearest ones within this distance. */
const FAR_KM = 25;
const MIN_GAUGES = 3;
/** Readings older than this (a gauge that stopped reporting) are left out. */
const MAX_AGE_MS = 60 * 60 * 1000;

export type CityWeather = {
  /** The forecast for now, in the agency's words (「陰時多雲短暫陣雨」), or null. */
  wx: string | null;
  /** The middle (median) rain of the gauges used, in mm: past 10 minutes and past hour. */
  rain10: number | null;
  rain1h: number | null;
  /** How many gauges were used (0: no rain reading, only the forecast). */
  gauges: number;
};

export type WeatherReply = { updatedAt: string; cities: Record<string, CityWeather> };

/** "2026-11-14 18:00:00" in Taiwan time, as milliseconds. */
function taipeiMs(s: string): number {
  return Date.parse(s.trim().replace(" ", "T") + "+08:00");
}

/** A rain figure; missing or negative (the agency's -99 / -998 for "no data") is null, "T" (trace) a little. */
function rainOf(v: unknown): number | null {
  if (typeof v !== "string" && typeof v !== "number") return null;
  if (String(v).trim().toUpperCase() === "T") return 0.1;
  const n = Number(v);
  return Number.isFinite(n) && n >= 0 ? n : null;
}

function km(a: [number, number], b: [number, number]): number {
  const r = Math.PI / 180;
  const dLat = (b[0] - a[0]) * r;
  const dLon = (b[1] - a[1]) * r;
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(a[0] * r) * Math.cos(b[0] * r) * Math.sin(dLon / 2) ** 2;
  return 6371 * 2 * Math.asin(Math.sqrt(h));
}

function median(xs: number[]): number | null {
  if (xs.length === 0) return null;
  const s = [...xs].sort((a, b) => a - b);
  const m = Math.floor(s.length / 2);
  return s.length % 2 ? s[m] : (s[m - 1] + s[m]) / 2;
}

/** The two replies, boiled down to what the app needs for each of the 22 cities. */
// deno-lint-ignore no-explicit-any
export function reduceWeather(forecast: any, rain: any, nowMs: number): WeatherReply {
  const wx: Record<string, string> = {};
  for (const loc of forecast?.records?.location ?? []) {
    // deno-lint-ignore no-explicit-any
    const times: any[] = (loc?.weatherElement ?? []).find((e: any) => e?.elementName === "Wx")?.time ?? [];
    // The block holding now; before the first one starts (just after a new forecast), the first.
    const now = times.find((t) => taipeiMs(t.startTime) <= nowMs && nowMs < taipeiMs(t.endTime)) ?? times[0];
    const name = now?.parameter?.parameterName;
    if (typeof loc?.locationName === "string" && typeof name === "string") wx[loc.locationName] = name;
  }

  type Gauge = { at: [number, number]; r10: number; r1h: number };
  const gauges: Gauge[] = [];
  for (const s of rain?.records?.Station ?? []) {
    // deno-lint-ignore no-explicit-any
    const wgs = (s?.GeoInfo?.Coordinates ?? []).find((c: any) => c?.CoordinateName === "WGS84");
    const lat = Number(wgs?.StationLatitude);
    const lon = Number(wgs?.StationLongitude);
    const obs = Date.parse(s?.ObsTime?.DateTime ?? "");
    const r10 = rainOf(s?.RainfallElement?.Past10Min?.Precipitation);
    const r1h = rainOf(s?.RainfallElement?.Past1hr?.Precipitation);
    if (!Number.isFinite(lat) || !Number.isFinite(lon) || r10 === null || r1h === null) continue;
    if (!Number.isFinite(obs) || nowMs - obs > MAX_AGE_MS) continue;
    gauges.push({ at: [lat, lon], r10, r1h });
  }

  const cities: Record<string, CityWeather> = {};
  for (const [name, seat] of Object.entries(SEATS)) {
    const byDistance = gauges.map((g) => ({ g, d: km(seat, g.at) })).sort((a, b) => a.d - b.d);
    let used = byDistance.filter((x) => x.d <= NEAR_KM);
    if (used.length < MIN_GAUGES) used = byDistance.filter((x) => x.d <= FAR_KM).slice(0, MIN_GAUGES);
    cities[name] = {
      wx: wx[name] ?? null,
      rain10: median(used.map((x) => x.g.r10)),
      rain1h: median(used.map((x) => x.g.r1h)),
      gauges: used.length,
    };
  }
  return { updatedAt: new Date(nowMs).toISOString(), cities };
}

// ---- The function itself (Supabase's Deno runtime only; the tests above run in Node) ----------

const CACHE_MS = 10 * 60 * 1000;
const CWA = "https://opendata.cwa.gov.tw/api/v1/rest/datastore";

// deno-lint-ignore no-explicit-any
declare const Deno: any;

async function serve(): Promise<Response> {
  const url = Deno.env.get("SUPABASE_URL");
  const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const cwaKey = Deno.env.get("CWA_API_KEY");
  const db = (path: string, init: RequestInit = {}) =>
    fetch(`${url}/rest/v1/${path}`, {
      ...init,
      headers: {
        apikey: service,
        // A legacy (JWT) service key also goes in Authorization; the new sb_secret_ keys must not.
        ...(String(service).startsWith("eyJ") ? { Authorization: `Bearer ${service}` } : {}),
        "Content-Type": "application/json",
        ...(init.headers ?? {}),
      },
    });
  const reply = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), {
      status,
      headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "public, max-age=300" },
    });

  // Fresh enough: straight from the cache.
  const cached = await db("weather_cache?id=eq.1&select=data,updated_at").then((r) => (r.ok ? r.json() : [])).catch(() => []);
  const row = cached?.[0];
  if (row && Date.now() - Date.parse(row.updated_at) < CACHE_MS) return reply(row.data);

  if (!cwaKey) return row ? reply(row.data) : reply({ error: "no_cwa_key" }, 503);
  const key = String(cwaKey).trim(); // a pasted space or line break is dropped
  // Whatever goes into a message or the log has the key masked.
  const masked = (e: unknown) => String(e instanceof Error ? e.message : e).split(key).join("***").slice(0, 300);
  try {
    // The key goes in a header, so it's never part of a URL (errors print URLs); if the agency
    // turns the header down, once more with it in the query string, as its own examples do.
    const get = async (id: string) => {
      let r = await fetch(`${CWA}/${id}?format=JSON`, { headers: { Authorization: key } });
      if (r.status === 401 || r.status === 403) {
        await r.body?.cancel();
        r = await fetch(`${CWA}/${id}?format=JSON&Authorization=${encodeURIComponent(key)}`);
      }
      if (!r.ok) throw new Error(`${id}: HTTP ${r.status} ${(await r.text()).slice(0, 120)}`);
      return r.json();
    };
    const [forecast, rain] = await Promise.all([get("F-C0032-001"), get("O-A0002-001")]);
    const data = reduceWeather(forecast, rain, Date.now());
    await db("weather_cache", {
      method: "POST",
      headers: { Prefer: "resolution=merge-duplicates" },
      body: JSON.stringify({ id: 1, data, updated_at: data.updatedAt }),
    });
    return reply(data);
  } catch (e) {
    // The agency is down: the last reading, if there is one (the app hides old weather by itself).
    // With none, the reason (key masked) so the owner can tell a wrong key from a network fault.
    const detail = masked(e);
    console.error(detail);
    return row ? reply(row.data) : reply({ error: "cwa_unavailable", detail }, 502);
  }
}

if (typeof Deno !== "undefined") Deno.serve(() => serve());
