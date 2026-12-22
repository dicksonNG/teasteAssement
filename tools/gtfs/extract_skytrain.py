#!/usr/bin/env python3
"""Extract the SkyTrain network (stations + adjacent-station ride times) from the TransLink GTFS feed.

Usage (from the repo root):   python3 tools/gtfs/extract_skytrain.py [path/to/google_transit.zip]
Reads the zip directly (no unzip), streams the big stop_times.txt, and rewrites
shared/src/commonMain/kotlin/com/example/teasteassement/feature/transit/data/skytrain/SkyTrainNetworkData.kt
"""
import csv, io, statistics, sys, zipfile
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ZIP = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "tools/gtfs/input/google_transit.zip"
OUT = ROOT / "shared/src/commonMain/kotlin/com/example/teasteassement/feature/transit/data/skytrain/SkyTrainNetworkData.kt"
ROUTES = {"30053": "EXPO", "30052": "MILLENNIUM", "13686": "CANADA"}  # route_type == 1
LINE_ORDER = ["EXPO", "MILLENNIUM", "CANADA"]


def rows(z, name):
    with z.open(name) as f:
        yield from csv.DictReader(io.TextIOWrapper(f, encoding="utf-8-sig", newline=""))


def secs(t):
    h, m, s = t.split(":")
    return int(h) * 3600 + int(m) * 60 + int(s)


def clean_name(n):
    for suffix in (" Station", " Stn"):
        if n.endswith(suffix):
            n = n[: -len(suffix)]
    return n.strip()


z = zipfile.ZipFile(ZIP)
route_type = {r["route_id"]: r["route_type"] for r in rows(z, "routes.txt")}
for rid in ROUTES:
    assert route_type.get(rid) == "1", f"route {rid} is not route_type 1"

trip_line = {}
trip_dir = {}
trip_head = {}
for t in rows(z, "trips.txt"):
    if t["route_id"] in ROUTES:
        trip_line[t["trip_id"]] = ROUTES[t["route_id"]]
        trip_dir[t["trip_id"]] = t["direction_id"]
        trip_head[t["trip_id"]] = t["trip_headsign"]
stops = {s["stop_id"]: s for s in rows(z, "stops.txt")}


def station_of(stop_id):
    s = stops[stop_id]
    return s["parent_station"] or stop_id


# trip_id -> [(seq, station, arrival, departure)]
trips = defaultdict(list)
for r in rows(z, "stop_times.txt"):
    line = trip_line.get(r["trip_id"])
    if line is None or not r["arrival_time"]:
        continue
    trips[r["trip_id"]].append((int(r["stop_sequence"]), station_of(r["stop_id"]), secs(r["arrival_time"]), secs(r["departure_time"])))

seg_samples = defaultdict(list)  # (line, a, b) a<b -> seconds
station_lines = defaultdict(set)
for tid, st in trips.items():
    line = trip_line[tid]
    st.sort()
    seq = []
    for _, sid, arr, dep in st:
        if seq and seq[-1][0] == sid:
            seq[-1] = (sid, seq[-1][1], dep)  # collapse repeated stop (e.g. unload-only platform)
        else:
            seq.append((sid, arr, dep))
    for sid, _, _ in seq:
        station_lines[sid].add(line)
    for (a, _, dep_a), (b, arr_b, dep_b) in zip(seq, seq[1:]):
        if a == b:
            continue
        if line == "EXPO":
            # Expo segments are oriented "outbound" (away from Waterfront, direction_id 0): from -> to.
            pair = (a, b) if trip_dir[tid] == "0" else (b, a)
        else:
            pair = tuple(sorted((a, b)))
        key = (line,) + pair
        seg_samples[key].append(dep_b - dep_a)

# Expo branches. The trunk (Waterfront .. Columbia) is shared; King George and Production Way-University
# branches are told apart by which stations their headsigns visit. A station seen only by one branch is
# branch-only; a segment touching a branch-only station belongs to that branch, every other segment to both (None).
branch_stops = {"KING_GEORGE": set(), "PRODUCTION_WAY": set()}
for tid, st in trips.items():
    head = trip_head[tid]
    if trip_line[tid] != "EXPO":
        continue
    if "King George" in head:
        branch_stops["KING_GEORGE"].update(sid for _, sid, _, _ in st)
    elif "Production Way" in head:
        branch_stops["PRODUCTION_WAY"].update(sid for _, sid, _, _ in st)
only = {
    "KING_GEORGE": branch_stops["KING_GEORGE"] - branch_stops["PRODUCTION_WAY"],
    "PRODUCTION_WAY": branch_stops["PRODUCTION_WAY"] - branch_stops["KING_GEORGE"],
}


def branch_of(line, a, b):
    if line != "EXPO":
        return None
    for name, ids in only.items():
        if a in ids or b in ids:
            return name
    return None


stations = {}
for sid, lines in station_lines.items():
    parent = stops[sid]
    members = [s for s in stops.values() if s["parent_station"] == sid and s["location_type"] == "0"]
    if parent["location_type"] == "1":
        lat, lon = float(parent["stop_lat"]), float(parent["stop_lon"])
    else:
        pts = members or [parent]
        lat = sum(float(p["stop_lat"]) for p in pts) / len(pts)
        lon = sum(float(p["stop_lon"]) for p in pts) / len(pts)
    stations[sid] = (clean_name(parent["stop_name"]), lat, lon, lines)

segments = []
for (line, a, b), samples in seg_samples.items():
    minutes = round(statistics.median(samples) / 60 * 10) / 10
    segments.append((line, a, b, max(minutes, 0.5), branch_of(line, a, b)))
segments.sort(key=lambda s: (LINE_ORDER.index(s[0]), s[1], s[2]))

cal = list(rows(z, "calendar.txt"))
feed = f"service dates {min(c['start_date'] for c in cal)}-{max(c['end_date'] for c in cal)}"

sorted_ids = sorted(stations, key=lambda i: (stations[i][0], i))
with open(OUT, "w", encoding="utf-8") as f:
    f.write(f"""// GENERATED FILE - do not edit by hand.
// Source: tools/gtfs/extract_skytrain.py reading TransLink GTFS (google_transit.zip); {feed}.
// Contains information licensed under the Open Government Licence - TransLink.
// Re-run the tool when TransLink changes the SkyTrain network (see tools/gtfs/README.md).
package com.example.teasteassement.feature.transit.data.skytrain

import com.example.teasteassement.feature.transit.domain.model.ExpoBranch
import com.example.teasteassement.feature.transit.domain.model.TransitLine

internal object SkyTrainNetworkData {{
    const val FEED_INFO: String = "{feed}"

    class RawStation(val id: String, val name: String, val latitude: Double, val longitude: Double, val lines: Set<TransitLine>)

    /**
     * Adjacent stations on one line; [minutes] is the median scheduled ride time (departure to departure).
     * Expo segments run from -> to away from Waterfront; [branch] is null for the shared trunk and non-Expo lines.
     */
    class RawSegment(
        val line: TransitLine,
        val fromId: String,
        val toId: String,
        val minutes: Double,
        val branch: ExpoBranch? = null,
    )

    val stations: List<RawStation> = listOf(
""")
    for sid in sorted_ids:
        n, lat, lon, lines = stations[sid]
        ls = ", ".join(f"TransitLine.{l}" for l in LINE_ORDER if l in lines)
        f.write(f'        RawStation("{sid}", "{n}", {lat:.6f}, {lon:.6f}, setOf({ls})),\n')
    f.write("    )\n\n    val segments: List<RawSegment> = listOf(\n")
    for line, a, b, m, br in segments:
        extra = f", ExpoBranch.{br}" if br else ""
        f.write(f'        RawSegment(TransitLine.{line}, "{a}", "{b}", {m}{extra}),\n')
    f.write("    )\n}\n")

print(f"Wrote {OUT.relative_to(ROOT)} ({feed}); {len(trips)} trips read")
for line in LINE_ORDER:
    ns = sum(1 for s in stations.values() if line in s[3])
    ng = sum(1 for s in segments if s[0] == line)
    print(f"  {line}: {ns} stations, {ng} segments")
for br in only:
    print(f"  Expo {br}: {sum(1 for s in segments if s[4] == br)} branch segments; only-stations: {sorted(stations[i][0] for i in only[br] if i in stations)}")
print(f"  Expo trunk (both): {sum(1 for s in segments if s[0] == 'EXPO' and s[4] is None)} segments")
print(f"  total unique stations: {len(stations)}, segments: {len(segments)}")
