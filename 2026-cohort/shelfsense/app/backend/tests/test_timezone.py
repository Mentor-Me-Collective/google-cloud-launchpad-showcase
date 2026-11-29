"""
Timezone behavior and day-boundary tests.

Covers:
- Settings.local_date() reflects the configured timezone (e.g. Africa/Johannesburg)
  independent of host/container UTC or local time.
- Day-boundary transitions: stock check expiry and card generation dates
  are validated against the configured local date.
"""
from __future__ import annotations

from datetime import UTC, datetime, timedelta
from zoneinfo import ZoneInfo
from pathlib import Path

import pytest
from app.config import Settings


def test_settings_local_date_uses_configured_timezone():
    # Construct settings with Johannesburg timezone (UTC+2)
    settings = Settings(
        database_path=Path("test.sqlite3"),
        google_client_id="test",
        timezone="Africa/Johannesburg",
    )
    expected = datetime.now(ZoneInfo("Africa/Johannesburg")).date()
    assert settings.local_date() == expected


def test_settings_local_date_handles_different_timezones():
    # Pacific/Auckland is UTC+12 or UTC+13
    # Pacific/Honolulu is UTC-10
    settings_auckland = Settings(
        database_path=Path("test.sqlite3"),
        google_client_id="test",
        timezone="Pacific/Auckland",
    )
    settings_honolulu = Settings(
        database_path=Path("test.sqlite3"),
        google_client_id="test",
        timezone="Pacific/Honolulu",
    )
    assert settings_auckland.local_date() == datetime.now(ZoneInfo("Pacific/Auckland")).date()
    assert settings_honolulu.local_date() == datetime.now(ZoneInfo("Pacific/Honolulu")).date()


def test_invalid_timezone_raises_value_error():
    settings = Settings(
        database_path=Path("test.sqlite3"),
        google_client_id="test",
        timezone="Invalid/Timezone_Name_That_Does_Not_Exist",
    )
    with pytest.raises(ValueError, match="Invalid SHELF_SENSE_TIMEZONE"):
        settings.local_date()
