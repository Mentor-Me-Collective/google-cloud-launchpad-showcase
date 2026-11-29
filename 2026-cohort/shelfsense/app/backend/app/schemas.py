from __future__ import annotations

from datetime import date
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator


def to_camel(value: str) -> str:
    first, *rest = value.split("_")
    return first + "".join(part.capitalize() for part in rest)


class ApiModel(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class GoogleLoginRequest(ApiModel):
    id_token: str = Field(min_length=20)


class LocalLoginRequest(ApiModel):
    email: str


class LocalRegisterRequest(ApiModel):
    email: str
    shop_name: str


class AuthenticatedUser(ApiModel):
    email: str
    shop_id: str
    shop_name: str


class AuthResponse(ApiModel):
    token: str
    expires_at: str
    user: AuthenticatedUser


class ProductResponse(ApiModel):
    id: str
    name: str
    unit: str
    unit_plural: str
    pack: str
    unit_cost: float
    shelf_life_days: int
    unit_weight_kg: float
    image: str


class StockCheckRequest(ApiModel):
    request_id: str = Field(min_length=8, max_length=100)
    product_id: str
    units: int = Field(ge=0, le=500)
    expiry_date: date
    check_date: date = Field(alias="date")
    label_read_by: Literal["manual", "ai"] = "manual"
    base_checked_at: str | None = None


class StockCheckResponse(ApiModel):
    id: str
    request_id: str
    product_id: str
    units: int
    expiry_date: date
    check_date: date = Field(alias="date")
    label_read_by: Literal["manual", "ai"]
    checked_at: str


class ActionCardResponse(ApiModel):
    id: str
    product_id: str
    date: date
    action: Literal["ORDER", "HOLD", "DISCOUNT", "MOVE_TO_FRONT"]
    quantity: int | None = None
    discount_pct: int | None = None
    reason: str
    reason_source: Literal["nvidia", "template"] = "template"
    confidence: Literal["High", "Medium", "Low"]
    expected_waste_if_nothing: int
    forecast: float
    units_on_hand: int
    days_to_expiry: int


class DecisionRequest(ApiModel):
    request_id: str = Field(min_length=8, max_length=100)
    card_id: str
    decision: Literal["approve", "edit", "reject"]
    edited_quantity: int | None = Field(default=None, ge=0, le=500)
    edited_action: Literal["ORDER", "HOLD", "DISCOUNT", "MOVE_TO_FRONT"] | None = None


class DecisionResponse(ApiModel):
    id: str
    request_id: str
    card_id: str
    revision: int
    decision: Literal["approve", "edit", "reject"]
    edited_quantity: int | None = None
    edited_action: str | None = None
    original_card: dict[str, object]
    final_card: dict[str, object]
    decided_at: str


class OutcomeRequest(ApiModel):
    request_id: str = Field(min_length=8, max_length=100)
    card_id: str
    sold_out: bool | None = None
    units_sold: int | None = Field(default=None, ge=0)
    units_wasted: int | None = Field(default=None, ge=0)


class OutcomeResponse(ApiModel):
    id: str
    request_id: str
    card_id: str
    sold_out: bool | None
    units_sold: int | None
    units_wasted: int | None
    rating: Literal["right", "too_much", "too_little", "mixed", "unscored"]
    recorded_at: str


class CardGenerationRequest(ApiModel):
    date: date


class SessionRevokeRequest(ApiModel):
    email: str | None = None


class StockCheckQuery(ApiModel):
    from_date: date | None = None
    to_date: date | None = None

    @field_validator("to_date")
    @classmethod
    def to_not_before_from(cls, value: date | None, info: object) -> date | None:
        from_date = getattr(info, "data", {}).get("from_date")
        if value is not None and from_date is not None and value < from_date:
            raise ValueError("to must be on or after from.")
        return value
