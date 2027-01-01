import base64
import json
from collections import defaultdict
from queue import Empty, Full, Queue
from threading import Lock

from flask_sock import Sock

from .auth import USERNAME


def valid_blob(value, minimum, maximum):
    if not isinstance(value, str):
        return False
    try:
        data = base64.b64decode(value, validate=True)
        return minimum <= len(data) <= maximum and base64.b64encode(data).decode() == value
    except ValueError:
        return False


def install_friends(app, db, current_user):
    db().executescript("""
        CREATE TABLE IF NOT EXISTS invitations (
            sender TEXT NOT NULL REFERENCES users(username),
            recipient TEXT NOT NULL REFERENCES users(username),
            PRIMARY KEY(sender, recipient),
            CHECK(sender <> recipient)
        );
    """)
    # Only the owning WebSocket thread writes to its socket.
    peers = defaultdict(dict)
    keys = {}
    lock = Lock()

    def snapshot(name):
        rows = db().execute("""
            SELECT recipient AS peer, 1 AS outgoing FROM invitations WHERE sender=?
            UNION ALL
            SELECT sender AS peer, 0 AS outgoing FROM invitations WHERE recipient=?
            ORDER BY peer
        """, (name, name))
        directions = defaultdict(set)
        for row in rows:
            directions[row["peer"]].add(row["outgoing"])
        contacts = []
        with lock:
            for peer, flags in directions.items():
                state = "friends" if len(flags) == 2 else ("sent" if 1 in flags else "received")
                public = sorted({keys[w] for w in peers.get(peer, {}) if w in keys})
                contacts.append(dict(name=peer, state=state, keys=public if state == "friends" else [],
                                     online=state == "friends" and peer in peers))
        return {"type": "contacts", "contacts": contacts}

    def handle(name, ws, raw):
        try:
            command = json.loads(raw) if isinstance(raw, str) else None
        except (ValueError, RecursionError):
            command = None
        if not isinstance(command, dict):
            return "invalid"
        action = command.get("type")
        if action == "publish":
            if set(command) != {"type", "key"} or not valid_blob(command["key"], 32, 32):
                return "invalid"
            with lock:
                keys[ws] = command["key"]
            return None
        target = command.get("to")
        if not isinstance(target, str) or not USERNAME.fullmatch(target) or target == name:
            return "invalid"
        with db() as connection:
            if action == "add":
                if not connection.execute("SELECT 1 FROM users WHERE username=?", (target,)).fetchone():
                    return "unknown"
                connection.execute("INSERT OR IGNORE INTO invitations VALUES (?, ?)", (name, target))
            elif action == "remove":
                connection.execute("""
                    DELETE FROM invitations WHERE (sender=? AND recipient=?)
                    OR (sender=? AND recipient=?)
                """, (name, target, target, name))
            elif action in ("ping", "chat"):
                event = {"type": action, "from": name}
                if action == "chat":
                    if (set(command) != {"type", "to", "key", "box"}
                            or not valid_blob(command["key"], 32, 32)
                            or not valid_blob(command["box"], 49, 1072)):
                        return "invalid"
                    with lock:
                        if ws not in keys:
                            return "no_key"
                        event.update(key=keys[ws], box=command["box"])
                if not connection.execute("""
                    SELECT 1 FROM invitations a JOIN invitations b
                    ON a.sender=b.recipient AND a.recipient=b.sender
                    WHERE a.sender=? AND a.recipient=?
                """, (name, target)).fetchone():
                    return "forbidden"
                with lock:
                    if not peers.get(target):
                        return "offline"
                    if action == "chat" and not any(
                            keys.get(w) == command["key"] for w in peers[target]):
                        return "key_changed"
                    delivered = False
                    for recipient, inbox in peers[target].items():
                        if action == "chat" and keys.get(recipient) != command["key"]:
                            continue
                        try:
                            inbox.put_nowait(event)
                            delivered = True
                        except Full:
                            continue
                    if not delivered:
                        return "busy"
            else:
                return "invalid"
        return None

    @Sock(app).route("/api/ws")
    def events(ws):
        user = current_user()
        if user is None:
            ws.close(reason=1008)
            return
        name = user["username"]
        inbox = Queue(maxsize=32)
        with lock:
            peers[name][ws] = inbox
        previous = None
        try:
            while ws.connected:
                if current_user() is None:
                    ws.close(reason=1008)
                    return
                state = snapshot(name)
                if state != previous:
                    ws.send(json.dumps(state))
                    previous = state
                try:
                    event = inbox.get_nowait()
                    if any(c["name"] == event["from"] and c["state"] == "friends"
                           for c in state["contacts"]):
                        ws.send(json.dumps(event))
                except Empty:
                    pass
                raw = ws.receive(timeout=0.5)
                if raw is None:
                    continue
                if current_user() is None:
                    ws.close(reason=1008)
                    return
                error = handle(name, ws, raw)
                if error:
                    ws.send(json.dumps({"type": "error", "code": error}))
                else:
                    ws.send(json.dumps({"type": "ok"}))
        finally:
            with lock:
                keys.pop(ws, None)
                del peers[name][ws]
                if not peers[name]:
                    del peers[name]
