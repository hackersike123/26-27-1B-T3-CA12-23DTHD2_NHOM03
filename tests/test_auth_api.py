import sqlite3
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from server.app import create_app
from server.auth import verify_password


class AuthApiTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.database = Path(directory.name) / "auth.sqlite3"
        app = create_app({"TESTING": True, "DATABASE": self.database})
        self.client = app.test_client()
        self.credentials = {"username": "alice", "password": "a long passphrase"}

    def register(self):
        return self.client.post("/api/register", json=self.credentials)

    def login(self):
        return self.client.post("/api/login", json=self.credentials)

    def test_account_session_and_logout(self):
        self.assertEqual(self.client.get("/api/health").json, {"status": "ok"})
        self.assertEqual(self.register().status_code, 201)
        self.assertEqual(self.register().status_code, 409)
        login = self.login()
        self.assertEqual(login.status_code, 200)
        self.assertEqual(login.headers["Cache-Control"], "no-store")
        headers = {"Authorization": "Bearer " + login.json["token"]}
        self.assertEqual(self.client.get("/api/me", headers=headers).json["username"], "alice")
        self.assertEqual(self.client.post("/api/logout", headers=headers).status_code, 204)
        self.assertEqual(self.client.get("/api/me", headers=headers).status_code, 401)

    def test_invalid_input_and_credentials(self):
        for body in ([], {}, {"username": "A", "password": "short"}):
            with self.subTest(body=body):
                self.assertEqual(self.client.post("/api/register", json=body).status_code, 400)
        self.assertEqual(self.register().status_code, 201)
        for username in ("alice", "unknown"):
            response = self.client.post(
                "/api/login", json={"username": username, "password": "wrong password"}
            )
            self.assertEqual((response.status_code, response.json), (401, {"error": "invalid_credentials"}))
        self.assertEqual(self.client.get("/api/me").status_code, 401)

    def test_passwords_have_unique_salts_and_tokens_are_stored_as_digests(self):
        self.assertEqual(self.register().status_code, 201)
        second_user = self.credentials | {"username": "bob"}
        self.assertEqual(self.client.post("/api/register", json=second_user).status_code, 201)
        token = self.login().json["token"]
        connection = sqlite3.connect(self.database)
        self.addCleanup(connection.close)
        hashes = [row[0] for row in connection.execute("SELECT password_hash FROM users")]
        self.assertEqual(len(set(hashes)), 2)
        for encoded in hashes:
            self.assertTrue(verify_password(self.credentials["password"], encoded))
        saved_token = connection.execute("SELECT token_hash FROM sessions").fetchone()[0]
        self.assertEqual(len(saved_token), 32)
        self.assertNotEqual(saved_token, token.encode())

    def test_expired_session_is_rejected(self):
        self.assertEqual(self.register().status_code, 201)
        with patch("server.app.time.time", return_value=100):
            login = self.login()
        headers = {"Authorization": "Bearer " + login.json["token"]}
        with patch("server.app.time.time", return_value=login.json["expires_at"]):
            self.assertEqual(self.client.get("/api/me", headers=headers).status_code, 401)
