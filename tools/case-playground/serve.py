#!/usr/bin/env python3
import functools
import sys
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parent
HOST = "localhost"
PORT = 5173


class QuietHandler(SimpleHTTPRequestHandler):
    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def log_message(self, format, *args):
        pass


def main():
    handler = functools.partial(QuietHandler, directory=str(ROOT))
    try:
        server = ThreadingHTTPServer(("127.0.0.1", PORT), handler)
    except OSError as error:
        print(f"Cannot bind port {PORT}: {error}", file=sys.stderr)
        print("5173 is also used by the SSE playground and the real frontend dev server: stop it first.", file=sys.stderr)
        sys.exit(1)
    print(f"Case playground running at http://{HOST}:{PORT}/\n")
    print("Start the backend with this variable (local only):\n")
    print(f"  CORS_ALLOWED_ORIGINS=http://{HOST}:{PORT}")
    print("\nCtrl-C to stop.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
