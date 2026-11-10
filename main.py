import os, secrets
import psycopg
from dotenv import load_dotenv
from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel
from security import check_password

load_dotenv()
app = FastAPI(title="ResourceWise")

sessions = {}  # token -> who is logged in (in memory, fine for the skeleton)

def get_conn():
    return psycopg.connect(os.environ["DATABASE_URL"])

class LoginIn(BaseModel):
    email: str
    password: str

@app.get("/health")
def health():
    with get_conn() as conn:
        n = conn.execute("SELECT count(*) FROM events").fetchone()[0]
    return {"status": "ok", "events": n}

@app.post("/login")
def login(body: LoginIn):
    with get_conn() as conn:
        row = conn.execute(
            "SELECT id, school_id, name, password_hash FROM users WHERE email = %s",
            (body.email,),
        ).fetchone()
    if row is None or not check_password(body.password, row[3]):
        raise HTTPException(status_code=401, detail="Wrong email or password")
    token = secrets.token_hex(16)
    sessions[token] = {"user_id": row[0], "school_id": row[1], "name": row[2]}
    return {"token": token, "name": row[2], "school_id": row[1]}

def current_user(authorization: str = Header(default="")):
    user = sessions.get(authorization.removeprefix("Bearer "))
    if user is None:
        raise HTTPException(status_code=401, detail="Not logged in")
    return user

@app.get("/me")
def me(user=Depends(current_user)):
    return user

import hashlib, json
from datetime import datetime, timezone

class ItemIn(BaseModel):
    name: str
    category: str
    quantity: int

def fingerprint(prev_hash, transfer_id, event_type, user_id, school_id, data):
    body = {"transfer_id": transfer_id, "event_type": event_type,
            "user_id": user_id, "school_id": school_id, "data": data}
    text = prev_hash + json.dumps(body, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(text.encode("utf-8")).hexdigest()

def add_event(conn, transfer_id, event_type, user, data):
    prev = conn.execute(
        "SELECT hash FROM events WHERE transfer_id = %s ORDER BY id DESC LIMIT 1",
        (transfer_id,),
    ).fetchone()
    prev_hash = prev[0] if prev else ""
    data = {**data, "ts": datetime.now(timezone.utc).isoformat(timespec="seconds")}
    user_id = str(user["user_id"])
    school_id = str(user["school_id"])
    new_hash = fingerprint(prev_hash, transfer_id, event_type, user_id, school_id, data)
    conn.execute(
        "INSERT INTO events (transfer_id, event_type, user_id, school_id, data, prev_hash, hash) "
        "VALUES (%s, %s, %s, %s, %s, %s, %s)",
        (transfer_id, event_type, user_id, school_id,
         json.dumps(data), prev_hash, new_hash),
    )

@app.post("/items")
def list_item(body: ItemIn, user=Depends(current_user)):
    if body.quantity < 1:
        raise HTTPException(status_code=400, detail="Quantity must be at least 1")
    with get_conn() as conn:
        item_id = conn.execute(
            "INSERT INTO items (school_id, listed_by, name, category, quantity) "
            "VALUES (%s, %s, %s, %s, %s) RETURNING id",
            (user["school_id"], user["user_id"], body.name, body.category, body.quantity),
        ).fetchone()[0]
        add_event(conn, f"item-{item_id}", "ITEM_LISTED", user,
                  {"name": body.name, "category": body.category, "quantity": body.quantity})
    return {"item_id": item_id, "status": "listed"}

@app.post("/items/{item_id}/confirm")
def confirm_item(item_id: int, user=Depends(current_user)):
    with get_conn() as conn:
        row = conn.execute(
            "SELECT school_id, listed_by, status FROM items WHERE id = %s", (item_id,)
        ).fetchone()
        if row is None or row[0] != user["school_id"]:
            raise HTTPException(status_code=404, detail="Item not found")
        if row[1] == user["user_id"]:
            raise HTTPException(status_code=403, detail="You cannot confirm your own listing")
        if row[2] != "listed":
            raise HTTPException(status_code=409, detail="Item is not waiting for confirmation")
        conn.execute(
            "UPDATE items SET status = 'confirmed', confirmed_by = %s "
            "WHERE id = %s AND status = 'listed'",
            (user["user_id"], item_id),
        )
        add_event(conn, f"item-{item_id}", "ITEM_CONFIRMED", user, {"item_id": item_id})
    return {"item_id": item_id, "status": "confirmed"}

class NeedIn(BaseModel):
    category: str
    quantity: int

@app.post("/needs")
def post_need(body: NeedIn, user=Depends(current_user)):
    if body.quantity < 1:
        raise HTTPException(status_code=400, detail="Quantity must be at least 1")
    with get_conn() as conn:
        need_id = conn.execute(
            "INSERT INTO needs (school_id, requested_by, category, quantity) "
            "VALUES (%s, %s, %s, %s) RETURNING id",
            (user["school_id"], user["user_id"], body.category, body.quantity),
        ).fetchone()[0]
        item = conn.execute(
            "SELECT id FROM items WHERE status = 'confirmed' AND school_id <> %s "
            "AND category = %s AND quantity >= %s ORDER BY created_at LIMIT 1",
            (user["school_id"], body.category, body.quantity),
        ).fetchone()
        if item is None:
            return {"need_id": need_id, "status": "open", "matched_item_id": None}
        item_id = item[0]
        updated = conn.execute(
            "UPDATE items SET status = 'matched' WHERE id = %s AND status = 'confirmed'",
            (item_id,),
        ).rowcount
        if updated == 0:
            return {"need_id": need_id, "status": "open", "matched_item_id": None}
        conn.execute(
            "UPDATE needs SET status = 'matched', matched_item_id = %s WHERE id = %s",
            (item_id, need_id),
        )
        add_event(conn, f"item-{item_id}", "ITEM_MATCHED", user,
                  {"need_id": need_id, "item_id": item_id})
    return {"need_id": need_id, "status": "matched", "matched_item_id": item_id}

@app.post("/items/{item_id}/claim")
def claim_item(item_id: int, user=Depends(current_user)):
    with get_conn() as conn:
        need = conn.execute(
            "SELECT id, school_id FROM needs WHERE matched_item_id = %s AND status = 'matched'",
            (item_id,),
        ).fetchone()
        if need is None or need[1] != user["school_id"]:
            raise HTTPException(status_code=404, detail="Nothing to claim")
        updated = conn.execute(
            "UPDATE items SET status = 'claimed', claimed_by_school = %s "
            "WHERE id = %s AND status = 'matched'",
            (user["school_id"], item_id),
        ).rowcount
        if updated == 0:
            raise HTTPException(status_code=409, detail="Item already claimed")
        conn.execute("UPDATE needs SET status = 'claimed' WHERE id = %s", (need[0],))
        add_event(conn, f"item-{item_id}", "ITEM_CLAIMED", user,
                  {"item_id": item_id, "need_id": need[0]})
    return {"item_id": item_id, "status": "claimed"}

@app.post("/items/{item_id}/handoff-code")
def issue_code(item_id: int, user=Depends(current_user)):
    with get_conn() as conn:
        row = conn.execute(
            "SELECT school_id, status FROM items WHERE id = %s", (item_id,)
        ).fetchone()
        if row is None or row[0] != user["school_id"]:
            raise HTTPException(status_code=404, detail="Item not found")
        if row[1] != "claimed":
            raise HTTPException(status_code=409, detail="Item has not been claimed yet")
        code = str(secrets.randbelow(900000) + 100000)
        code_hash = hashlib.sha256(code.encode()).hexdigest()
        conn.execute(
            "INSERT INTO handoffs (item_id, code_hash, issued_by, expires_at) "
            "VALUES (%s, %s, %s, now() + interval '24 hours')",
            (item_id, code_hash, user["user_id"]),
        )
        add_event(conn, f"item-{item_id}", "HANDOFF_CODE_ISSUED", user, {"item_id": item_id})
    return {"item_id": item_id, "code": code, "expires_in_hours": 24}

class CodeIn(BaseModel):
    code: str

MAX_WRONG_TRIES = 5

@app.post("/items/{item_id}/handoff-confirm")
def confirm_handoff(item_id: int, body: CodeIn, user=Depends(current_user)):
    with get_conn() as conn:
        item = conn.execute(
            "SELECT status, claimed_by_school FROM items WHERE id = %s", (item_id,)
        ).fetchone()
        if item is None or item[1] != user["school_id"]:
            raise HTTPException(status_code=404, detail="Nothing to receive")
        if item[0] != "claimed":
            raise HTTPException(status_code=409, detail="Item is not ready for handoff")
        h = conn.execute(
            "SELECT id, code_hash FROM handoffs "
            "WHERE item_id = %s AND used = false AND expires_at > now() "
            "ORDER BY id DESC LIMIT 1",
            (item_id,),
        ).fetchone()
        if h is None:
            raise HTTPException(status_code=400, detail="No valid code. Ask the giving school for a new one")
        given = hashlib.sha256(body.code.strip().encode()).hexdigest()
        if not secrets.compare_digest(given, h[1]):
            # Count the wrong guess. After MAX_WRONG_TRIES the code is marked used,
            # so the giver has to issue a new one.
            locked = conn.execute(
                "UPDATE handoffs SET failed_attempts = failed_attempts + 1, "
                "used = (used OR failed_attempts + 1 >= %s) "
                "WHERE id = %s RETURNING used",
                (MAX_WRONG_TRIES, h[0]),
            ).fetchone()[0]
            conn.commit()  # save the count before raising, or the error would undo it
            if locked:
                raise HTTPException(
                    status_code=400,
                    detail="Too many wrong tries. Ask the giving school for a new code",
                )
            raise HTTPException(status_code=400, detail="Wrong code")
        used = conn.execute(
            "UPDATE handoffs SET used = true WHERE id = %s AND used = false", (h[0],)
        ).rowcount
        if used == 0:
            raise HTTPException(status_code=409, detail="Code already used")
        conn.execute(
            "UPDATE items SET status = 'completed' WHERE id = %s AND status = 'claimed'",
            (item_id,),
        )
        add_event(conn, f"item-{item_id}", "HANDOFF_COMPLETED", user, {"item_id": item_id})
    return {"item_id": item_id, "status": "completed"}
