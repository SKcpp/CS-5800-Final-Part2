#!/usr/bin/env python3
"""Offline stand-in for api.tvmaze.com, serving the test fixtures (Severance, id 44933).
Usage:  python3 scripts/fake-tvmaze.py            (listens on http://localhost:9000)
Then start catalog-service with TVMAZE_URL=http://localhost:9000 (or host.docker.internal:9000 from Docker)."""
import http.server, os
DIR = os.path.join(os.path.dirname(__file__), "..", "acceptance-tests", "src", "test", "resources", "tvmaze")
ROUTES = {"/search/shows": "search-severance.json", "/shows/44933": "show-44933.json",
          "/shows/44933/episodes": "episodes-44933.json"}

class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        name = ROUTES.get(self.path.split("?")[0])
        body = open(os.path.join(DIR, name), "rb").read() if name else b'{"status":404}'
        self.send_response(200 if name else 404)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

print("Fake TVmaze on http://localhost:9000")
http.server.ThreadingHTTPServer(("0.0.0.0", 9000), Handler).serve_forever()
