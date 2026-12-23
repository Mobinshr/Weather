#!/usr/bin/env python3
"""Back-test forecast lead-time skill for Piranshahr against ERA5-Land.

ERA5-Land is a gridded reanalysis reference, not a direct station observation.
This report must not be described as station-verified forecast accuracy.
"""
from __future__ import annotations

import argparse
import json
import math
import os
import statistics
import sys
import time
from collections import defaultdict
from datetime import date, datetime, timedelta
from pathlib import Path
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from zoneinfo import ZoneInfo

LATITUDE = 36.6959
LONGITUDE = 45.1413
TIMEZONE = "Asia/Tehran"
LOCAL_TZ = ZoneInfo(TIMEZONE)
PREVIOUS_RUNS_URL = "https://previous-runs-api.open-meteo.com/v1/forecast"
ARCHIVE_URL = "https://archive-api.open-meteo.com/v1/archive"
MODEL_CANDIDATES = (
    "best_match",
    "ecmwf_ifs025",
    "ncep_gfs_global",
    "icon_global",
    "meteofrance_arpege_world",
)
LEADS = range(1, 8)
WET_THRESHOLD_MM = 0.1
MIN_HOURLY_COVERAGE = 18
MIN_SAMPLES_FOR_RECOMMENDATION = 60
MIN_TEMPERATURE_IMPROVEMENT_FRACTION = 0.05
MIN_PRECIPITATION_IMPROVEMENT_FRACTION = 0.05
MAX_WET_DAY_F1_DROP = 0.02


def retry_delay_seconds(retry_after: str | None, attempt: int) -> float:
    """Honor numeric Retry-After headers, otherwise use bounded exponential backoff."""
    if retry_after:
        try:
            return min(30.0, max(1.0, float(retry_after.strip())))
        except ValueError:
            pass
    return min(20.0, float(2 ** attempt))


def fetch_json(base_url: str, params: dict[str, str]) -> dict[str, Any]:
    url = base_url + "?" + urlencode(params)
    request = Request(url, headers={"Accept": "application/json", "User-Agent": "QandilForecastValidation/1.0"})
    last_error: Exception | None = None
    for attempt in range(3):
        try:
            with urlopen(request, timeout=45) as response:
                payload = response.read(8 * 1024 * 1024 + 1)
            last_error = None
            break
        except HTTPError as error:
            retryable = error.code in (408, 425, 429) or 500 <= error.code <= 599
            if not retryable or attempt == 2:
                raise RuntimeError(f"API request failed ({base_url}): HTTP {error.code}") from error
            last_error = error
            if error.headers:
                time.sleep(retry_delay_seconds(error.headers.get("Retry-After"), attempt))
            else:
                time.sleep(retry_delay_seconds(None, attempt))
        except (URLError, TimeoutError) as error:
            last_error = error
            if attempt < 2:
                time.sleep(retry_delay_seconds(None, attempt))
    if last_error is not None:
        raise RuntimeError(f"API request failed after 3 attempts ({base_url}): {last_error}") from last_error
    if len(payload) > 8 * 1024 * 1024:
        raise RuntimeError("API response exceeded the 8 MiB safety limit")
    try:
        data = json.loads(payload.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as error:
        raise RuntimeError(f"API returned invalid JSON: {error}") from error
    if not isinstance(data, dict):
        raise RuntimeError("API response was not a JSON object")
    if "error" in data:
        raise RuntimeError(str(data.get("reason") or data.get("error")))
    return data


def _number(value: Any) -> float | None:
    if value is None or isinstance(value, bool):
        return None
    try:
        number = float(value)
    except (TypeError, ValueError):
        return None
    return number if math.isfinite(number) else None


def aggregate_daily(
    times: list[Any],
    temperatures: list[Any],
    precipitation: list[Any],
    min_coverage: int = MIN_HOURLY_COVERAGE,
) -> dict[str, dict[str, float]]:
    """Aggregate valid hourly values into local-calendar-day verification rows."""
    grouped: dict[str, dict[str, list[float]]] = defaultdict(lambda: {"temperature": [], "precipitation": []})
    for index, raw_time in enumerate(times):
        if not isinstance(raw_time, str) or len(raw_time) < 10:
            continue
        day = raw_time[:10]
        temp = _number(temperatures[index]) if index < len(temperatures) else None
        rain = _number(precipitation[index]) if index < len(precipitation) else None
        if temp is not None:
            grouped[day]["temperature"].append(temp)
        if rain is not None:
            grouped[day]["precipitation"].append(max(0.0, rain))

    result: dict[str, dict[str, float]] = {}
    for day, values in grouped.items():
        temps = values["temperature"]
        rain = values["precipitation"]
        if len(temps) < min_coverage or len(rain) < min_coverage:
            continue
        result[day] = {
            "tmax": max(temps),
            "tmin": min(temps),
            "precipitation_mm": sum(rain),
        }
    return result


def build_reference(
    temperature_hourly: dict[str, Any],
    precipitation_hourly: dict[str, Any],
) -> dict[str, dict[str, float]]:
    """Join temperature from ERA5-Land and precipitation from ERA5 by local date."""
    temperature_times = temperature_hourly["time"]
    precipitation_times = precipitation_hourly["time"]
    temperature_days = aggregate_daily(
        temperature_times,
        temperature_hourly.get("temperature_2m", []),
        [0.0] * len(temperature_times),
    )
    precipitation_days = aggregate_daily(
        precipitation_times,
        [0.0] * len(precipitation_times),
        precipitation_hourly.get("precipitation", []),
    )
    shared_dates = set(temperature_days).intersection(precipitation_days)
    return {
        day: {
            "tmax": temperature_days[day]["tmax"],
            "tmin": temperature_days[day]["tmin"],
            "precipitation_mm": precipitation_days[day]["precipitation_mm"],
        }
        for day in sorted(shared_dates)
    }


def select_alternatives(
    baseline: dict[str, Any],
    alternatives: list[dict[str, Any]],
) -> tuple[dict[str, Any] | None, dict[str, Any] | None]:
    """Select only alternatives with meaningful, balanced gains."""
    if baseline["samples"] < MIN_SAMPLES_FOR_RECOMMENDATION:
        return None, None

    temperature_candidates = [
        row for row in alternatives
        if row["samples"] >= MIN_SAMPLES_FOR_RECOMMENDATION
        and row["temperature_mae_c"] <= baseline["temperature_mae_c"] *
            (1.0 - MIN_TEMPERATURE_IMPROVEMENT_FRACTION)
    ]
    best_temperature = min(
        temperature_candidates, key=lambda row: row["temperature_mae_c"]
    ) if temperature_candidates else None

    # Rainfall quantity and wet-day detection are complementary. Do not
    # recommend a model that lowers MAE by missing substantially more wet days.
    precipitation_candidates = [
        row for row in alternatives
        if row["samples"] >= MIN_SAMPLES_FOR_RECOMMENDATION
        and row["precipitation_mae_mm"] <= baseline["precipitation_mae_mm"] *
            (1.0 - MIN_PRECIPITATION_IMPROVEMENT_FRACTION)
        and row["wet_day_f1"] >= baseline["wet_day_f1"] - MAX_WET_DAY_F1_DROP
    ]
    best_rain = min(
        precipitation_candidates, key=lambda row: row["precipitation_mae_mm"]
    ) if precipitation_candidates else None
    return best_temperature, best_rain


def score_pairs(
    forecast: dict[str, dict[str, float]],
    reference: dict[str, dict[str, float]],
) -> dict[str, float | int] | None:
    shared_days = sorted(set(forecast).intersection(reference))
    if not shared_days:
        return None

    max_errors: list[float] = []
    min_errors: list[float] = []
    rain_errors: list[float] = []
    hits = false_alarms = misses = 0

    for day in shared_days:
        predicted = forecast[day]
        observed = reference[day]
        max_errors.append(predicted["tmax"] - observed["tmax"])
        min_errors.append(predicted["tmin"] - observed["tmin"])
        rain_errors.append(predicted["precipitation_mm"] - observed["precipitation_mm"])

        predicted_wet = predicted["precipitation_mm"] >= WET_THRESHOLD_MM
        observed_wet = observed["precipitation_mm"] >= WET_THRESHOLD_MM
        if predicted_wet and observed_wet:
            hits += 1
        elif predicted_wet and not observed_wet:
            false_alarms += 1
        elif not predicted_wet and observed_wet:
            misses += 1

    precision = hits / (hits + false_alarms) if hits + false_alarms else 0.0
    recall = hits / (hits + misses) if hits + misses else 0.0
    f1 = (2 * precision * recall / (precision + recall)) if precision + recall else 0.0
    max_mae = statistics.fmean(abs(value) for value in max_errors)
    min_mae = statistics.fmean(abs(value) for value in min_errors)
    return {
        "samples": len(shared_days),
        "temperature_max_mae_c": round(max_mae, 3),
        "temperature_min_mae_c": round(min_mae, 3),
        "temperature_mae_c": round((max_mae + min_mae) / 2, 3),
        "temperature_max_bias_c": round(statistics.fmean(max_errors), 3),
        "temperature_min_bias_c": round(statistics.fmean(min_errors), 3),
        "precipitation_mae_mm": round(statistics.fmean(abs(value) for value in rain_errors), 3),
        "wet_day_precision": round(precision, 3),
        "wet_day_recall": round(recall, 3),
        "wet_day_f1": round(f1, 3),
        "wet_day_hits": hits,
        "wet_day_false_alarms": false_alarms,
        "wet_day_misses": misses,
    }


def _hourly_payload(data: dict[str, Any]) -> dict[str, Any]:
    hourly = data.get("hourly")
    if not isinstance(hourly, dict):
        raise RuntimeError("API response has no hourly data")
    times = hourly.get("time")
    if not isinstance(times, list) or not times:
        raise RuntimeError("API returned an empty hourly time series")
    return hourly


def build_report(days: int = 180) -> dict[str, Any]:
    if days < 60 or days > 365:
        raise ValueError("days must be between 60 and 365")

    today = datetime.now(LOCAL_TZ).date()
    # ERA5-Land is typically available about five days behind real time.
    # Keep an additional three-day buffer for delivery delays and incomplete daily rows.
    end_day = today - timedelta(days=8)
    start_day = end_day - timedelta(days=days - 1)
    start_text, end_text = start_day.isoformat(), end_day.isoformat()

    common_archive_params = {
        "latitude": str(LATITUDE),
        "longitude": str(LONGITUDE),
        "start_date": start_text,
        "end_date": end_text,
        "timezone": TIMEZONE,
        "cell_selection": "land",
    }
    # ERA5-Land provides the finer-grid temperature reference. It does not expose
    # precipitation in Open-Meteo's historical variable matrix, so rainfall is
    # verified separately against ERA5, which does provide hourly precipitation.
    era5_land = fetch_json(
        ARCHIVE_URL,
        {**common_archive_params, "hourly": "temperature_2m", "models": "era5_land"},
    )
    era5 = fetch_json(
        ARCHIVE_URL,
        {**common_archive_params, "hourly": "precipitation", "models": "era5"},
    )
    temperature_hourly = _hourly_payload(era5_land)
    precipitation_hourly = _hourly_payload(era5)
    reference = build_reference(temperature_hourly, precipitation_hourly)
    if not reference:
        temp_count = len(temperature_hourly.get("time", []))
        rain_count = len(precipitation_hourly.get("time", []))
        raise RuntimeError(
            "No overlapping complete reference days. "
            f"ERA5-Land hourly rows={temp_count}; ERA5 hourly rows={rain_count}; "
            f"window={start_text}..{end_text}"
        )

    results: list[dict[str, Any]] = []
    skipped_models: list[dict[str, str]] = []
    variables = ",".join(
        variable
        for lead in LEADS
        for variable in (f"temperature_2m_previous_day{lead}", f"precipitation_previous_day{lead}")
    )

    for model in MODEL_CANDIDATES:
        try:
            data = fetch_json(
                PREVIOUS_RUNS_URL,
                {
                    "latitude": str(LATITUDE),
                    "longitude": str(LONGITUDE),
                    "start_date": start_text,
                    "end_date": end_text,
                    "hourly": variables,
                    "timezone": TIMEZONE,
                    "models": model,
                    "cell_selection": "land",
                },
            )
            hourly = _hourly_payload(data)
            for lead in LEADS:
                forecast = aggregate_daily(
                    hourly["time"],
                    hourly.get(f"temperature_2m_previous_day{lead}", []),
                    hourly.get(f"precipitation_previous_day{lead}", []),
                )
                metrics = score_pairs(forecast, reference)
                if metrics is None:
                    continue
                results.append({"model": model, "lead_days": lead, **metrics})
        except Exception as error:  # one unavailable model must not hide all other comparisons
            skipped_models.append({"model": model, "reason": str(error)[:350]})

    baseline = [row for row in results if row["model"] == "best_match"]
    if not baseline:
        skipped_details = "; ".join(
            f"{item['model']}: {item['reason']}" for item in skipped_models
        ) or "no model supplied a usable previous-run series"
        raise RuntimeError(
            "No valid Best Match baseline was returned; refusing to produce an empty accuracy report. "
            f"Successful model/lead rows={len(results)}. Skipped models: {skipped_details}"
        )

    recommendations: list[dict[str, Any]] = []
    for lead in LEADS:
        base = next((row for row in baseline if row["lead_days"] == lead), None)
        if not base or base["samples"] < MIN_SAMPLES_FOR_RECOMMENDATION:
            continue
        alternatives = [
            row for row in results
            if row["lead_days"] == lead
            and row["model"] != "best_match"
            and row["samples"] >= MIN_SAMPLES_FOR_RECOMMENDATION
        ]
        if not alternatives:
            continue

        best_temperature, best_rain = select_alternatives(base, alternatives)

        recommendations.append({
            "lead_days": lead,
            "minimum_samples": MIN_SAMPLES_FOR_RECOMMENDATION,
            "temperature_minimum_improvement_percent": 5.0,
            "best_match_temperature_mae_c": base["temperature_mae_c"],
            "best_alternative_temperature_model": best_temperature["model"] if best_temperature else None,
            "best_alternative_temperature_mae_c": best_temperature["temperature_mae_c"] if best_temperature else None,
            "temperature_improvement_percent": round(
                (base["temperature_mae_c"] - best_temperature["temperature_mae_c"])
                / max(base["temperature_mae_c"], 0.001) * 100, 1
            ) if best_temperature else None,
            "best_match_precipitation_mae_mm": base["precipitation_mae_mm"],
            "best_match_wet_day_f1": base["wet_day_f1"],
            "best_alternative_precipitation_model": best_rain["model"] if best_rain else None,
            "best_alternative_precipitation_mae_mm": best_rain["precipitation_mae_mm"] if best_rain else None,
            "best_alternative_wet_day_f1": best_rain["wet_day_f1"] if best_rain else None,
            "precipitation_minimum_improvement_percent": 5.0,
            "maximum_allowed_wet_day_f1_drop": MAX_WET_DAY_F1_DROP,
            "precipitation_improvement_percent": round(
                (base["precipitation_mae_mm"] - best_rain["precipitation_mae_mm"])
                / max(base["precipitation_mae_mm"], 0.001) * 100, 1
            ) if best_rain else None,
            "automatic_model_switch": False,
        })

    return {
        "generated_at": datetime.now(LOCAL_TZ).isoformat(),
        "location": {
            "name": "Piranshahr",
            "country": "Iran",
            "latitude": LATITUDE,
            "longitude": LONGITUDE,
            "timezone": TIMEZONE,
        },
        "period": {"start": start_text, "end": end_text, "days_requested": days},
        "reference": {
            "temperature": {
                "name": "ERA5-Land",
                "grid_resolution_km": 11,
                "type": "gridded_reanalysis",
            },
            "precipitation": {
                "name": "ERA5",
                "grid_resolution_km": 25,
                "type": "gridded_reanalysis",
            },
            "is_station_observation": False,
            "note": (
                "Temperature is compared with ERA5-Land and precipitation with ERA5 because "
                "the ERA5-Land variable matrix does not provide precipitation. These are "
                "gridded reanalysis references, not direct observations from Piranshahr WMO "
                "station 40724; the grids have different spatial resolutions."
            ),
            "url": "https://archive-api.open-meteo.com/v1/archive",
        },
        "forecast_source": {
            "name": "Open-Meteo Previous Runs API",
            "url": PREVIOUS_RUNS_URL,
            "lead_time_definition": "previous_dayN is the forecast issued N days before the valid hour",
        },
        "sampled_reference_days": len(reference),
        "metrics": sorted(results, key=lambda row: (row["lead_days"], row["model"])),
        "recommendations": recommendations,
        "automatic_model_switch": False,
        "skipped_models": skipped_models,
    }


def render_summary(report: dict[str, Any]) -> str:
    rows = report["metrics"]
    lines = [
        "## Piranshahr forecast skill check",
        "",
        f"Reference window: {report['period']['start']} to {report['period']['end']}",
        f"Reference days: {report['sampled_reference_days']} (ERA5-Land temperature + ERA5 precipitation; not station observations)",
        "",
        "| Lead | Model | Samples | Temp MAE | Tmax MAE | Tmin MAE | Precip MAE | Wet-day F1 |",
        "|---:|---|---:|---:|---:|---:|---:|---:|",
    ]
    for row in rows:
        lines.append(
            f"| {row['lead_days']}d | {row['model']} | {row['samples']} | "
            f"{row['temperature_mae_c']:.2f}°C | {row['temperature_max_mae_c']:.2f}°C | "
            f"{row['temperature_min_mae_c']:.2f}°C | {row['precipitation_mae_mm']:.2f}mm | "
            f"{row['wet_day_f1']:.2f} |"
        )
    if report["skipped_models"]:
        lines.extend(["", "Unavailable models:"])
        lines.extend(f"- {item['model']}: {item['reason']}" for item in report["skipped_models"])
    lines.extend([
        "",
        "**Important:** this is a model-to-reanalysis comparison. It is not a claim of verified accuracy against station observations.",
        "No model is automatically selected from this report.",
    ])
    return "\n".join(lines) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--days", type=int, default=180, help="back-test window (60–365 days)")
    parser.add_argument("--output", type=Path, default=Path("forecast-accuracy.json"))
    args = parser.parse_args()

    report = build_report(args.days)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    summary = render_summary(report)
    print(summary)
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_path:
        with open(summary_path, "a", encoding="utf-8") as stream:
            stream.write(summary)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as error:
        print(f"Forecast validation failed: {error}", file=sys.stderr)
        raise SystemExit(1)
