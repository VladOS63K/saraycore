#!/usr/bin/env python3
"""Serve the newest SarayCore release jar on 0.0.0.0:8890 at /.

The jar is resolved per request, so dropping a newer build into
~/saraycore/releases is picked up without restarting this server.
"""
import glob
import http.server
import os
import re
import socketserver

REPO = os.path.expanduser("~/saraycore/releases")
BIND = "0.0.0.0"
PORT = 8890


def newest_jar():
    jars = glob.glob(os.path.join(REPO, "saraycore-*.jar"))
    if not jars:
        return None

    def key(path):
        m = re.search(r"saraycore-([0-9.]+)\.jar$", os.path.basename(path))
        if not m:
            return ()
        return tuple(int(part) for part in m.group(1).split(".") if part.isdigit())

    return max(jars, key=key)


class Handler(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def _jar(self):
        return newest_jar()

    def do_HEAD(self):
        self._respond(body=False)

    def do_GET(self):
        self._respond(body=True)

    def _respond(self, body):
        path = self._jar()
        if path is None:
            self.send_response(404)
            self.send_header("Content-Type", "text/plain")
            self.send_header("Content-Length", "0")
            self.end_headers()
            return
        data = open(path, "rb").read()
        self.send_response(200)
        self.send_header("Content-Type", "application/java-archive")
        self.send_header("Content-Disposition",
                         'attachment; filename="%s"' % os.path.basename(path))
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        if body:
            self.wfile.write(data)

    def log_message(self, fmt, *args):
        print("%s %s" % (self.address_string(), fmt % args), flush=True)


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


if __name__ == "__main__":
    with Server((BIND, PORT), Handler) as httpd:
        print("serving %s at http://%s:%d/" % (newest_jar(), BIND, PORT), flush=True)
        httpd.serve_forever()
