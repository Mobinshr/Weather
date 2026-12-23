import unittest

from forecast_validation import aggregate_daily, build_reference, retry_delay_seconds, score_pairs, select_alternatives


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

    def test_rainfall_recommendation_rejects_f1_regression(self):
        baseline = {
            "samples": 180,
            "temperature_mae_c": 1.5,
            "precipitation_mae_mm": 2.0,
            "wet_day_f1": 0.70,
        }
        alternative = {
            "samples": 180,
            "temperature_mae_c": 1.44,
            "precipitation_mae_mm": 1.2,
            "wet_day_f1": 0.60,
        }

        best_temperature, best_rain = select_alternatives(baseline, [alternative])

        self.assertIsNone(best_temperature)
        self.assertIsNone(best_rain)

    def test_rainfall_recommendation_accepts_balanced_improvement(self):
        baseline = {
            "samples": 180,
            "temperature_mae_c": 1.5,
            "precipitation_mae_mm": 2.0,
            "wet_day_f1": 0.70,
        }
        alternative = {
            "samples": 180,
            "temperature_mae_c": 1.46,
            "precipitation_mae_mm": 1.7,
            "wet_day_f1": 0.69,
        }

        best_temperature, best_rain = select_alternatives(baseline, [alternative])

        self.assertIsNone(best_temperature)
        self.assertIs(best_rain, alternative)

    def test_model_recommendation_requires_minimum_sample_count(self):
        baseline = {
            "samples": 30,
            "temperature_mae_c": 1.5,
            "precipitation_mae_mm": 2.0,
            "wet_day_f1": 0.70,
        }
        alternative = {
            "samples": 30,
            "temperature_mae_c": 1.0,
            "precipitation_mae_mm": 1.0,
            "wet_day_f1": 0.8,
        }

        self.assertEqual(select_alternatives(baseline, [alternative]), (None, None))

    def test_no_shared_dates_returns_none(self):
        self.assertIsNone(score_pairs({}, {}))

    def test_retry_after_is_honored_and_backoff_is_bounded(self):
        self.assertEqual(retry_delay_seconds("7", 0), 7.0)
        self.assertEqual(retry_delay_seconds("0", 0), 1.0)
        self.assertEqual(retry_delay_seconds("invalid", 4), 16.0)
        self.assertEqual(retry_delay_seconds(None, 8), 20.0)


if __name__ == "__main__":
    unittest.main()
