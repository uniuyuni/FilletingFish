"""Serve a fixed Filleting Fish test release and its updater on a local network."""

import argparse
from html import escape
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

APK_TYPE = "application/vnd.android.package-archive"

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("app", type=Path, help="Filleting Fish APK")
parser.add_argument("updater", type=Path, help="Updater APK")
parser.add_argument("--code", type=int, required=True, help="Filleting Fish versionCode")
parser.add_argument("--bind", default="127.0.0.1")
parser.add_argument("--port", type=int, default=8769)
args = parser.parse_args()
if not 0 < args.code <= 2_100_000_000:
    parser.error("--code must be a valid Android versionCode")
if any(path.suffix != ".apk" or not path.is_file() for path in (args.app, args.updater)):
    parser.error("app and updater must be existing .apk files")
app = args.app.read_bytes()
updater = args.updater.read_bytes()
page = f"""<!doctype html>
<html lang="ja">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Filleting Fish の更新</title>
<h1>Filleting Fish の更新</h1>
<p><a href="intent://install/{args.code}#Intent;scheme=filletingfish-update;package=com.uniuyuni.tapinstall;end">TapInstall で開く</a></p>
<p>初回のみ <a href="/TapInstall.apk">TapInstall をインストール</a>して、このページに戻ってください。</p>
<p><a href="/apk/{args.code}.apk">{escape(args.app.name)} を直接ダウンロード</a></p>
</html>
""".encode()
routes = {
    "/": (page, "text/html; charset=utf-8", None),
    "/latest": (str(args.code).encode(), "text/plain; charset=utf-8", None),
    f"/apk/{args.code}.apk": (app, APK_TYPE, "FilletingFish.apk"),
    "/TapInstall.apk": (updater, APK_TYPE, "TapInstall.apk"),
}


class UpdateHandler(BaseHTTPRequestHandler):
    def serve_route(self, include_body):
        resource = routes.get(urlsplit(self.path).path)
        if resource is None:
            self.send_error(404)
            return
        data, content_type, filename = resource
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        if filename:
            self.send_header("Content-Disposition", f'attachment; filename="{filename}"')
        self.end_headers()
        if include_body:
            self.wfile.write(data)

    def do_GET(self):
        self.serve_route(True)

    def do_HEAD(self):
        self.serve_route(False)


with ThreadingHTTPServer((args.bind, args.port), UpdateHandler) as server:
    print(f"http://{args.bind}:{server.server_port}/", flush=True)
    server.serve_forever()
