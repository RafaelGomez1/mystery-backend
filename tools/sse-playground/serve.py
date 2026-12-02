#!/usr/bin/env python3
import functools
import sys
import threading
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit

ROOT = Path(__file__).resolve().parent
ROLES = [
    ("Lead detective", "localhost", 5173, "lead.html"),
    ("Display", "127.0.0.1", 8002, "display.html"),
    ("Detective", "mystery.localhost", 8003, "detective.html"),
]


class QuietHandler(SimpleHTTPRequestHandler):
    default_page = "index.html"

    def do_GET(self):
        self.path = self._with_default_page(self.path)
        super().do_GET()

    def do_HEAD(self):
        self.path = self._with_default_page(self.path)
        super().do_HEAD()

    def _with_default_page(self, path):
        parsed = urlsplit(path)
        if parsed.path == "/":
            return urlunsplit(("", "", "/" + self.default_page, parsed.query, ""))
        return path

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def log_message(self, format, *args):
        pass


def main():
    servers = []
    for name, _host, port, page in ROLES:
        handler_class = type("RoleHandler", (QuietHandler,), {"default_page": page})
        handler = functools.partial(handler_class, directory=str(ROOT))
        try:
            servers.append(ThreadingHTTPServer(("0.0.0.0", port), handler))
        except OSError as error:
            print(f"Cannot bind port {port} for {name}: {error}", file=sys.stderr)
            if port == 5173:
                print("5173 is the Auth0 callback port: stop whatever uses it (the real frontend dev server?).", file=sys.stderr)
            for started in servers:
                started.server_close()
            sys.exit(1)

    for server in servers:
        threading.Thread(target=server.serve_forever, daemon=True).start()

    origins = ",".join(f"http://{host}:{port}" for _name, host, port, _page in ROLES)
    print("SSE playground running. Open each page in the same browser (separate hostnames keep separate cookies):\n")
    for name, host, port, page in ROLES:
        print(f"  {name:<15} http://{host}:{port}/{page}")
    print("\nStart the backend with these variables (local only):\n")
    print("  COOKIE_SECURE=false")
    print(f"  CORS_ALLOWED_ORIGINS={origins}")
    print("\nCtrl-C to stop.")
    try:
        threading.Event().wait()
    except KeyboardInterrupt:
        pass
    finally:
        for server in servers:
            server.shutdown()
            server.server_close()


if __name__ == "__main__":
    main()
