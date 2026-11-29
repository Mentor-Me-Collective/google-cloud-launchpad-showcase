from __future__ import annotations

import os
from dataclasses import dataclass
from datetime import date, datetime
from pathlib import Path
from zoneinfo import ZoneInfo

from dotenv import load_dotenv


BACKEND_ROOT = Path(__file__).resolve().parents[1]
load_dotenv(BACKEND_ROOT / ".env", override=False)


@dataclass(frozen=True)
class Settings:
    database_path: Path
    google_client_id: str
    google_client_ids: tuple[str, ...] = ()
    local_auth: bool = False
    session_days: int = 30
    max_stock_units: int = 500
    max_expiry_days: int = 60
    firestore_emulator_host: str = ""
    pubsub_emulator_host: str = ""
    google_cloud_project: str = "shelfsense-local"
    storage_endpoint: str = ""
    storage_bucket: str = "shelfsense-labels"
    timezone: str = "Africa/Johannesburg"
    data_backend: str = "sqlite"
    storage_backend: str = "memory"
    cors_allowed_origins: tuple[str, ...] = ("*",)
    nvidia_api_key: str = ""
    nvidia_base_url: str = "https://integrate.api.nvidia.com/v1"
    nvidia_text_model: str = "nvidia/nemotron-3.5-lightning-30b-a3b"
    nvidia_comparison_text_model: str = "nvidia/nemotron-3.5-bolt-e4b"
    nvidia_timeout_seconds: float = 8.0
    nvidia_daily_user_cap: int = 100
    nvidia_demo_session_cap: int = 20
    nvidia_daily_global_cap: int = 300

    @classmethod
    def from_env(cls) -> Settings:
        raw_path = os.environ.get(
            "SHELF_SENSE_DB_PATH",
            str(BACKEND_ROOT / "data" / "shelfsense.sqlite3"),
        )
        client_ids = tuple(
            dict.fromkeys(
                item.strip()
                for item in os.environ.get("GOOGLE_CLIENT_IDS", "").split(",")
                if item.strip()
            )
        )
        default_client_id = os.environ.get("GOOGLE_CLIENT_ID", "").strip()
        if default_client_id and default_client_id not in client_ids:
            client_ids = (default_client_id, *client_ids)
        cors_origins = tuple(
            item.strip()
            for item in os.environ.get("CORS_ALLOWED_ORIGINS", "*").split(",")
            if item.strip()
        ) or ("*",)
        return cls(
            database_path=Path(raw_path),
            google_client_id=default_client_id or (client_ids[0] if client_ids else ""),
            google_client_ids=client_ids,
            local_auth=os.environ.get("SHELF_SENSE_LOCAL_AUTH", "").strip().lower() == "true",
            session_days=30,
            firestore_emulator_host=os.environ.get("FIRESTORE_EMULATOR_HOST", "").strip(),
            pubsub_emulator_host=os.environ.get("PUBSUB_EMULATOR_HOST", "").strip(),
            google_cloud_project=os.environ.get("GOOGLE_CLOUD_PROJECT", "shelfsense-local").strip() or "shelfsense-local",
            storage_endpoint=os.environ.get("STORAGE_ENDPOINT", "").strip(),
            storage_bucket=os.environ.get("STORAGE_BUCKET", "shelfsense-labels").strip(),
            timezone=os.environ.get("SHELF_SENSE_TIMEZONE", "Africa/Johannesburg").strip() or "Africa/Johannesburg",
            data_backend=os.environ.get("SHELF_SENSE_DATA_BACKEND", "sqlite").strip().lower() or "sqlite",
            storage_backend=os.environ.get("STORAGE_BACKEND", "memory").strip().lower() or "memory",
            cors_allowed_origins=cors_origins,
            nvidia_api_key=os.environ.get("NVIDIA_API_KEY", "").strip(),
            nvidia_base_url=os.environ.get("NVIDIA_BASE_URL", "https://integrate.api.nvidia.com/v1").strip() or "https://integrate.api.nvidia.com/v1",
            nvidia_text_model=os.environ.get("NVIDIA_TEXT_MODEL", "nvidia/nemotron-3.5-lightning-30b-a3b").strip() or "nvidia/nemotron-3.5-lightning-30b-a3b",
            nvidia_comparison_text_model=os.environ.get("NVIDIA_COMPARISON_TEXT_MODEL", "nvidia/nemotron-3.5-bolt-e4b").strip() or "nvidia/nemotron-3.5-bolt-e4b",
            nvidia_timeout_seconds=float(os.environ.get("NVIDIA_TIMEOUT_SECONDS", "8.0") or "8.0"),
            nvidia_daily_user_cap=int(os.environ.get("NVIDIA_DAILY_USER_CAP", "100") or "100"),
            nvidia_demo_session_cap=int(os.environ.get("NVIDIA_DEMO_SESSION_CAP", "20") or "20"),
            nvidia_daily_global_cap=int(os.environ.get("NVIDIA_DAILY_GLOBAL_CAP", "300") or "300"),
        )

    def local_date(self) -> date:
        """Return the shop's calendar date, independent of the host/container timezone."""
        try:
            return datetime.now(ZoneInfo(self.timezone)).date()
        except Exception as exc:
            raise ValueError(f"Invalid SHELF_SENSE_TIMEZONE: {self.timezone}") from exc
