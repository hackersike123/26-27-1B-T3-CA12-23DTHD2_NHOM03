import hashlib
import hmac
import re
import secrets

ITERATIONS = 600_000
USERNAME = re.compile(r"[a-z0-9_]{3,32}")


def password_digest(password, salt, iterations):
    return hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iterations)


def hash_password(password):
    salt = secrets.token_bytes(16)
    return f"{ITERATIONS}${salt.hex()}${password_digest(password, salt, ITERATIONS).hex()}"


def verify_password(password, encoded):
    iterations, salt, digest = encoded.split("$")
    actual = password_digest(password, bytes.fromhex(salt), int(iterations))
    return hmac.compare_digest(actual, bytes.fromhex(digest))


def token_digest(token):
    return hashlib.sha256(token.encode("utf-8")).digest()
