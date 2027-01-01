import secrets
import sqlite3
import time
from pathlib import Path

from flask import Flask, g, jsonify, request

from .friends import install_friends
from .auth import USERNAME, hash_password, token_digest, verify_password


SCHEMA = """
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY,
    username TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS sessions (
    token_hash BLOB PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS sessions_expiry ON sessions(expires_at);
"""


def create_app(config=None):
    app = Flask(__name__, instance_relative_config=True)
    app.config.from_mapping(
        DATABASE=str(Path(app.instance_path) / "chat.sqlite3"),
        MAX_CONTENT_LENGTH=8192,
        # Read a complete TLS record before waiting on the socket again.
        SOCK_SERVER_OPTIONS=dict(ping_interval=10, receive_bytes=65536, max_message_size=710000),
        SESSION_TTL_SECONDS=86400,
    )
    if config:
        app.config.update(config)

    database = Path(app.config["DATABASE"])
    database.parent.mkdir(parents=True, exist_ok=True)

    def db():
        if "db" not in g:
            g.db = sqlite3.connect(database)
            g.db.row_factory = sqlite3.Row
            g.db.execute("PRAGMA foreign_keys = ON")
        return g.db

    @app.teardown_appcontext
    def close_database(_error):
        connection = g.pop("db", None)
        if connection is not None:
            connection.close()

    with app.app_context():
        db().executescript(SCHEMA)

    dummy_password_hash = hash_password(secrets.token_urlsafe(32))

    def credentials():
        payload = request.get_json(silent=True)
        if not isinstance(payload, dict):
            return None
        username = payload.get("username")
        password = payload.get("password")
        if not isinstance(username, str) or not isinstance(password, str):
            return None
        try:
            password_size = len(password.encode("utf-8"))
        except UnicodeEncodeError:
            return None
        if not USERNAME.fullmatch(username) or not 1 <= password_size <= 1024:
            return None
        return username, password

    def bearer_digest():
        scheme, _, token = request.headers.get("Authorization", "").partition(" ")
        if scheme.lower() != "bearer" or not token.isascii() or len(token) != 43:
            return None
        return token_digest(token)


    @app.get("/api/health")
    def health():
        db().execute("SELECT 1").fetchone()
        return jsonify(status="ok")

    @app.post("/api/register")
    def register():
        supplied = credentials()
        if supplied is None or len(supplied[1]) < 12:
            return jsonify(error="invalid_registration"), 400
        username, password = supplied
        encoded = hash_password(password)
        with db() as connection:
            created = connection.execute(
                "INSERT INTO users(username, password_hash) VALUES (?, ?) "
                "ON CONFLICT(username) DO NOTHING RETURNING id",
                (username, encoded),
            ).fetchone()
        if created is None:
            return jsonify(error="username_taken"), 409
        return jsonify(id=created["id"], username=username), 201

    @app.post("/api/login")
    def login():
        supplied = credentials()
        if supplied is None:
            return jsonify(error="invalid_credentials"), 401
        username, password = supplied
        connection = db()
        user = connection.execute(
            "SELECT id, password_hash FROM users WHERE username = ?", (username,)
        ).fetchone()
        encoded = user["password_hash"] if user else dummy_password_hash
        if not verify_password(password, encoded) or user is None:
            return jsonify(error="invalid_credentials"), 401

        token = secrets.token_urlsafe(32)
        now = int(time.time())
        expires = now + app.config["SESSION_TTL_SECONDS"]
        with connection:
            connection.execute("DELETE FROM sessions WHERE expires_at <= ?", (now,))
            connection.execute(
                "INSERT INTO sessions(token_hash, user_id, expires_at) VALUES (?, ?, ?)",
                (token_digest(token), user["id"], expires),
            )
        response = jsonify(token=token, expires_at=expires)
        response.headers["Cache-Control"] = "no-store"
        return response

    def current_user():
        return db().execute(
            "SELECT users.id, users.username FROM sessions "
            "JOIN users ON sessions.user_id = users.id "
            "WHERE sessions.token_hash = ? AND sessions.expires_at > ?",
            (bearer_digest(), int(time.time())),
        ).fetchone()

    @app.get("/api/me")
    def me():
        user = current_user()
        if user is None:
            return jsonify(error="unauthorized"), 401
        return jsonify(id=user["id"], username=user["username"])

    @app.post("/api/logout")
    def logout():
        with db() as connection:
            connection.execute("DELETE FROM sessions WHERE token_hash = ?", (bearer_digest(),))
        return "", 204

    with app.app_context():
        install_friends(app, db, current_user)
    return app
