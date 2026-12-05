import unittest

from forecast_validation import aggregate_daily, build_reference, score_pairs


class ForecastValidationTests(unittest.TestCase):
    def test_daily_aggregation_uses_local_calendar_date_and_nonnegative_precipitation(self):
        times = [f"2026-12-01T{hour:02d}:00" for hour in range(24)]
        temperatures = list(range(24))
        precipitation = [0.1] * 24
        precipitation[4] = -1.0

        result = aggregate_daily(times, temperatures, precipitation)

        self.assertEqual(set(result), {"2026-12-01"})
        self.assertEqual(result["2026-12-01"]["tmax"], 23.0)
        self.assertEqual(result["2026-12-01"]["tmin"], 0.0)
        self.assertAlmostEqual(result["2026-12-01"]["precipitation_mm"], 2.3)

    def test_incomplete_days_are_excluded(self):
        times = [f"2026-12-01T{hour:02d}:00" for hour in range(10)]
        result = aggregate_daily(times, [5.0] * 10, [0.0] * 10)
        self.assertEqual(result, {})


    def test_reference_joins_era5_land_temperature_and_era5_precipitation(self):
        times = [f"2026-12-01T{hour:02d}:00" for hour in range(24)]
        temperature_hourly = {
            "time": times,
            "temperature_2m": list(range(24)),
        }
        precipitation_hourly = {
            "time": times,
            "precipitation": [0.25] * 24,
        }

        reference = build_reference(temperature_hourly, precipitation_hourly)

        self.assertEqual(set(reference), {"2026-12-01"})
        self.assertEqual(reference["2026-12-01"]["tmax"], 23.0)
        self.assertEqual(reference["2026-12-01"]["tmin"], 0.0)
        self.assertAlmostEqual(reference["2026-12-01"]["precipitation_mm"], 6.0)

    def test_scores_calculate_temperature_and_rain_metrics(self):
        forecast = {
            "2026-12-01": {"tmax": 11.0, "tmin": 2.0, "precipitation_mm": 2.0},
            "2026-12-02": {"tmax": 8.0, "tmin": 1.0, "precipitation_mm": 0.0},
        }
        reference = {
            "2026-12-01": {"tmax": 10.0, "tmin": 4.0, "precipitation_mm": 1.0},
            "2026-12-02": {"tmax": 10.0, "tmin": 0.0, "precipitation_mm": 0.0},
        }

        metrics = score_pairs(forecast, reference)

        self.assertIsNotNone(metrics)
        self.assertEqual(metrics["samples"], 2)
        self.assertEqual(metrics["temperature_max_mae_c"], 1.5)
        self.assertEqual(metrics["temperature_min_mae_c"], 1.5)
        self.assertEqual(metrics["temperature_mae_c"], 1.5)
        self.assertEqual(metrics["precipitation_mae_mm"], 0.5)
        self.assertEqual(metrics["wet_day_precision"], 1.0)
        self.assertEqual(metrics["wet_day_recall"], 1.0)
        self.assertEqual(metrics["wet_day_f1"], 1.0)

    def test_no_shared_dates_returns_none(self):
        self.assertIsNone(score_pairs({}, {}))


if __name__ == "__main__":
    unittest.main()
