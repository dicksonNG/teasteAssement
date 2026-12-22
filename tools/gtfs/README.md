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
- Prints station and segment counts per line.

## When to re-run

When TransLink adds or changes SkyTrain stations or timetables (new line, station opening, big schedule change).
Review the diff of the generated file; then run the tests. The generated file must not be edited by hand.

Attribution (shown in the app): Contains information licensed under the Open Government Licence - TransLink.
