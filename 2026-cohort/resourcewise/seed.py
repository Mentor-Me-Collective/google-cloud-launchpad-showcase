import os
import psycopg
from dotenv import load_dotenv
from security import hash_password

load_dotenv()

schools = ["Sunrise Primary", "Hillcrest High"]
users = [
    ("Sunrise Primary", "Teacher A1", "a1@sunrise.test"),
    ("Sunrise Primary", "Teacher A2", "a2@sunrise.test"),
    ("Hillcrest High", "Teacher B1", "b1@hillcrest.test"),
    ("Hillcrest High", "Teacher B2", "b2@hillcrest.test"),
]

with psycopg.connect(os.environ["DATABASE_URL"]) as conn:
    ids = {}
    for s in schools:
        row = conn.execute(
            "INSERT INTO schools (name) VALUES (%s) RETURNING id", (s,)
        ).fetchone()
        ids[s] = row[0]
    for school, name, email in users:
        conn.execute(
            "INSERT INTO users (school_id, name, email, password_hash) VALUES (%s, %s, %s, %s)",
            (ids[school], name, email, hash_password("demo1234")),
        )

print("Seeded", len(ids), "schools and", len(users), "users")