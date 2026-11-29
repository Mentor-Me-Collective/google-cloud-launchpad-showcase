"""ResourceWise photo service: the only part of the app that runs on Cloud Run.

POST /items/{item_id}/photo   (item ids look like I013)
  1. Verify the user's Supabase login token (with Supabase)
  2. Check the item is in the user's school, the user is its lister,
     and its status is still 'submitted' (no photo swaps after approval)
  3. Run photo_security.process_upload() (all the security checks)
  4. ACCEPT -> 200: photo in items/, photo_ref + photo_hash saved in one transaction
     HOLD   -> 202: photo in held/ for approver review (7-day lifecycle); database not updated
     REJECT -> 400: nothing stored
GET /health -> {"status": "ok"}
"""
import os
import re

import psycopg
import requests
from fastapi import FastAPI, File, Header, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

import photo_security as ps

# Confirmed with Lucas against appbuild's items_guard (Nov 25)
UPLOAD_STATUS = "submitted"          # photos only before an approver confirms the item
ITEM_ID = re.compile(r"I\d{3,6}")    # item ids look like I013; anything else is refused

MAX_UPLOAD = ps.MAX_BYTES + 1  # read at most 5 MB + 1 byte, so huge uploads can't fill memory

app = FastAPI(title="ResourceWise photo service", docs_url=None, redoc_url=None, openapi_url=None)

_origins = [o.strip() for o in os.environ.get("ALLOWED_ORIGINS", "").split(",") if o.strip()]
if _origins:
    app.add_middleware(
        CORSMiddleware,
        allow_origins=_origins,
        allow_methods=["POST"],
        allow_headers=["Authorization"],
    )


@app.middleware("http")
async def security_headers(request, call_next):
    response = await call_next(request)
    response.headers["X-Content-Type-Options"] = "nosniff"
    response.headers["X-Frame-Options"] = "DENY"
    response.headers["Content-Security-Policy"] = "default-src 'none'; frame-ancestors 'none'"
    response.headers["Referrer-Policy"] = "no-referrer"
    response.headers["Strict-Transport-Security"] = "max-age=31536000; includeSubDomains"
    response.headers["Cache-Control"] = "no-store"
    return response


def get_conn():
    return psycopg.connect(os.environ["DATABASE_URL"])


def verify_user(authorization):
    """Ask Supabase who owns this login token. Returns the user's id, or raises 401."""
    if not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="sign in required")
    token = authorization[len("Bearer "):].strip()
    if not token:
        raise HTTPException(status_code=401, detail="sign in required")
    try:
        resp = requests.get(
            f"{os.environ['SUPABASE_URL']}/auth/v1/user",
            headers={"Authorization": f"Bearer {token}", "apikey": os.environ["SUPABASE_ANON_KEY"]},
            timeout=10,
        )
    except Exception:
        raise HTTPException(status_code=503, detail="could not verify sign-in; please try again")
    if resp.status_code != 200:
        raise HTTPException(status_code=401, detail="sign in required")
    return str(resp.json()["id"])


def load_user_school(conn, user_id):
    row = conn.execute(
        "SELECT school_id FROM profiles WHERE id::text = %s", (user_id,)
    ).fetchone()
    return None if row is None else row[0]


def load_item(conn, item_id):
    return conn.execute(
        "SELECT listed_by, status, school_id FROM items WHERE item_id = %s", (item_id,)
    ).fetchone()


def record_photo_event(conn, item_id, user_id, photo_ref, photo_hash):
    # Lucas (Nov 25): events has no hash chain yet and ITEM_PHOTO_ADDED may not be an
    # allowed type, so this is skipped for now. photo_security's decision log still records it.
    return None


def save_photo(conn, item_id, user_id, school_id, photo_ref, photo_hash):
    # rw.internal token lets this save past items_guard (no auth.uid() here), so every
    # rule items_guard would check is repeated in the WHERE below.
    token = os.environ["RW_INTERNAL_TOKEN"]  # from Secret Manager: rw-internal-token
    with conn.transaction():
        conn.execute("SELECT set_config('rw.internal', %s, true)", (token,))
        cur = conn.execute(
            "UPDATE items SET photo_ref = %s, photo_hash = %s "
            "WHERE item_id = %s AND listed_by::text = %s AND school_id = %s AND status = %s",
            (photo_ref, photo_hash, item_id, user_id, school_id, UPLOAD_STATUS),
        )
        if cur.rowcount != 1:
            raise HTTPException(status_code=409, detail="item changed; please try again")
        record_photo_event(conn, item_id, user_id, photo_ref, photo_hash)


@app.post("/items/{item_id}/photo")
async def upload_photo(
    item_id: str,
    file: UploadFile = File(...),
    authorization: str = Header(default=""),
):
    user_id = verify_user(authorization)
    if not ITEM_ID.fullmatch(item_id):
        raise HTTPException(status_code=404, detail="item not found")

    with get_conn() as conn:
        user_school = load_user_school(conn, user_id)
        row = load_item(conn, item_id)
    if user_school is None:
        raise HTTPException(status_code=403, detail="your account isn't linked to a school")
    if row is None:
        raise HTTPException(status_code=404, detail="item not found")
    lister, status, item_school = row
    if item_school != user_school:
        raise HTTPException(status_code=403, detail="this item belongs to a different school")
    if lister is None or str(lister) != user_id:
        raise HTTPException(status_code=403, detail="only the person who listed this item can add its photo")
    if status != UPLOAD_STATUS:
        raise HTTPException(status_code=409, detail="photos can only be added before the item is approved")

    data = await file.read(MAX_UPLOAD)
    result = ps.process_upload(data, item_id)
    if result["decision"] == "REJECT":
        return JSONResponse(result, status_code=400)
    if result["decision"] == "HOLD_FOR_REVIEW":
        return JSONResponse(result, status_code=202)

    with get_conn() as conn:
        save_photo(conn, item_id, user_id, user_school, result["photo_ref"], result["photo_hash"])
    return JSONResponse(result, status_code=200)


@app.get("/health")
def health():
    return {"status": "ok"}
