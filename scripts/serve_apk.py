"""Serve one versioned APK over HTTP without exposing the project directory."""

import argparse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import quote, urlsplit

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("apk", type=Path)
parser.add_argument("--bind", default="127.0.0.1")
parser.add_argument("--port", type=int, default=8765)
args = parser.parse_args()
if args.apk.suffix != ".apk" or not args.apk.is_file():
    parser.error("apk must be an existing .apk file")
filename = quote(args.apk.name)
route = "/" + filename
package = args.apk.read_bytes()


class ApkHandler(BaseHTTPRequestHandler):
    def send_apk(self, include_body):
        if urlsplit(self.path).path != route:
            self.send_error(404)
            return
        self.send_response(200)
        self.send_header("Content-Type", "application/vnd.android.package-archive")
        self.send_header("Content-Disposition", "attachment; filename*=UTF-8''" + filename)
        self.send_header("Content-Length", str(len(package)))
        self.end_headers()
        if include_body:
            self.wfile.write(package)

    def do_GET(self):
        self.send_apk(include_body=True)

    def do_HEAD(self):
        self.send_apk(include_body=False)


with ThreadingHTTPServer((args.bind, args.port), ApkHandler) as server:
    print(f"http://{args.bind}:{server.server_port}{route}", flush=True)
    server.serve_forever()
