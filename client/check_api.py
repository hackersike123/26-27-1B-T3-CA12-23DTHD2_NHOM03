"""Run Java integration tests against a disposable instance of the team's Flask API."""
import os
import shutil
import subprocess
import sys
import tempfile
import threading
from pathlib import Path

from werkzeug.serving import make_server

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT.parent))
from server.app import create_app


def main():
    maven = shutil.which("mvn")
    if not maven:
        sys.exit("Maven is required on PATH")
    # Never run the tests against a configured LAN server.
    env = os.environ.copy()
    env.pop("CHAT_TLS_HOST", None)
    env.pop("CHAT_CERT", None)
    env.pop("CHAT_TEST_KEY", None)
    tls = None
    if "--tls" in sys.argv:
        cert = os.path.abspath(os.environ["CHAT_TEST_CERT"])
        tls = (cert, os.environ["CHAT_TEST_KEY"])
        env.update(CHAT_TLS_HOST="127.0.0.1", CHAT_CERT=cert)
    with tempfile.TemporaryDirectory() as tmp:
        app = create_app({"DATABASE": os.path.join(tmp, "test.sqlite3")})
        with make_server("127.0.0.1", 0, app, threaded=True, ssl_context=tls) as server:
            thread = threading.Thread(target=server.serve_forever)
            thread.start()
            try:
                subprocess.run([maven, "test", f"-Dtest.port={server.server_port}"],
                               cwd=ROOT, check=True, env=env)
            finally:
                server.shutdown()
                thread.join()


if __name__ == "__main__":
    main()
