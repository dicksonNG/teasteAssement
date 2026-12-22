# SkyTrain GTFS extraction

Generates `shared/src/commonMain/kotlin/com/example/teasteassement/feature/transit/data/skytrain/SkyTrainNetworkData.kt`
(SkyTrain stations, lines and median adjacent-station ride times) for the offline transit estimate.

## Run

```
python3 tools/gtfs/extract_skytrain.py            # uses tools/gtfs/input/google_transit.zip
python3 tools/gtfs/extract_skytrain.py other.zip  # or an explicit zip
```

Python 3 standard library only; the zip is read directly (no unzip) and the ~177 MB `stop_times.txt` is streamed.
(The `kotlin` CLI is not installed on the dev Mac, so this is a Python script rather than `.main.kts`.)

## Input

Download TransLink's static GTFS (`google_transit.zip`) from the TransLink developer site and put it in
`tools/gtfs/input/`. That folder is git-ignored: never commit the raw feed.

## What it does

- SkyTrain = `route_type 1`: Expo `30053`, Millennium `30052`, Canada `13686`.
- Platforms are merged into stations through `parent_station` (stop name grouping is not needed in this feed).
- Segment minutes = median over all trips of departure(A) to departure(B) for adjacent stations.
- Expo branches: trips are classified by headsign ("King George" vs "Production Way"); a station visited by only one
  branch is branch-only, and every segment touching one is tagged `ExpoBranch.KING_GEORGE` / `PRODUCTION_WAY`.
  The shared trunk (Waterfront to Columbia) has no tag = both branches. The planner treats branches as separate
  tracks: riding through on the right train is not a transfer, changing branch at Columbia is.
- Expo segments are oriented outbound (away from Waterfront, `direction_id` 0), so `fromId -> toId` is the direction
  the planner uses for "往 Production Way-University" / "往 Waterfront" copy. Other lines use sorted ids.
- Prints station and segment counts per line plus the Expo branch breakdown.

## When to re-run

When TransLink adds or changes SkyTrain stations or timetables (new line, station opening, big schedule change).
Review the diff of the generated file; then run the tests. The generated file must not be edited by hand.

Attribution (shown in the app): Contains information licensed under the Open Government Licence - TransLink.
