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
    with tempfile.TemporaryDirectory() as tmp:
        app = create_app({"DATABASE": os.path.join(tmp, "test.sqlite3")})
        with make_server("127.0.0.1", 0, app, threaded=True) as server:
            thread = threading.Thread(target=server.serve_forever)
            thread.start()
            try:
                subprocess.run([maven, "test", f"-Dtest.port={server.server_port}"],
                               cwd=ROOT, check=True)
            finally:
                server.shutdown()
                thread.join()


if __name__ == "__main__":
    main()
