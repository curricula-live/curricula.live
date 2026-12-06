#!/usr/bin/env python3
"""Loopback-only J004 browser qualification, including renderer-only RDF projections.

The real API must have no production authorization. The fixture envelope is
produced by Pass6ScientificArticleIntegrationTests and is never passed to the
production authorization loader. A test proxy replaces only documentation
responses for fixture cases; all other responses come from the real API.
"""
import argparse
import json
import os
from pathlib import Path
import subprocess
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, unquote, urlsplit
from urllib.request import urlopen
from urllib.error import HTTPError
from playwright.sync_api import sync_playwright, expect

BASE_IRI = "https://curricula.live/id/formal-sciences/concept/"
MANIFEST = "e5b133d4f6ab984725599aac21a866b4017ba62e4d3195acdd23b73351b9c401"
p = argparse.ArgumentParser()
p.add_argument("--api", required=True)
p.add_argument("--java", required=True)
p.add_argument("--web-jar", required=True)
p.add_argument("--fixtures", type=Path, required=True)
p.add_argument("--output", type=Path, required=True)
p.add_argument("--chromium", default="/usr/bin/chromium")
p.add_argument("--port", type=int, default=19344)
a = p.parse_args()
assert urlsplit(a.api).hostname == "127.0.0.1"
fixtures = json.loads(a.fixtures.read_text())
assert fixtures["fixtureOnly"] is True and fixtures["manifestSha256"] == MANIFEST
cases = fixtures["cases"]
assert sum(len(c["scientificArticle"]["entries"]) for c in cases.values()) == 70
a.output.mkdir(parents=True, exist_ok=True)
test_mode = False

class Proxy(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass
    def do_GET(self):
        path = urlsplit(self.path)
        match = None
        if path.path == "/api/v1/concepts/by-iri/documentation":
            match = parse_qs(path.query).get("iri", [None])[0]
        elif path.path.startswith("/api/v1/concepts/") and path.path.endswith("/documentation"):
            match = BASE_IRI + unquote(path.path.split("/")[4])
        if test_mode and match in cases:
            body = json.dumps(cases[match], ensure_ascii=False).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json; charset=utf-8")
        else:
            try:
                with urlopen(a.api + self.path, timeout=30) as response:
                    body = response.read()
                    self.send_response(response.status)
                    self.send_header("Content-Type", response.headers.get("Content-Type", "application/json"))
            except HTTPError as error:
                body = error.read()
                self.send_response(error.code)
                self.send_header("Content-Type", error.headers.get("Content-Type", "application/json"))
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

proxy = ThreadingHTTPServer(("127.0.0.1", 0), Proxy)
threading.Thread(target=proxy.serve_forever, daemon=True).start()
base = f"http://127.0.0.1:{a.port}"
with (a.output / "web.log").open("w") as log:
    web = subprocess.Popen([a.java, "-jar", a.web_jar, "--server.address=127.0.0.1", f"--server.port={a.port}"],
        env={**os.environ, "CURRICULA_API_URL": f"http://127.0.0.1:{proxy.server_port}"}, stdout=log, stderr=subprocess.STDOUT)
    try:
        for _ in range(60):
            try:
                with urlopen(base + "/actuator/health", timeout=1) as r:
                    if r.status == 200:
                        break
            except OSError:
                time.sleep(1)
        else:
            raise RuntimeError("Test web did not start")
        publication = json.load(urlopen(a.api + "/api/v1/knowledge/publication"))
        assert publication["manifestSha256"] == MANIFEST and publication["concepts"] == 4252
        for iri in cases:
            slug = iri.rsplit("/", 1)[-1]
            raw = json.load(urlopen(a.api + f"/api/v1/concepts/{slug}/documentation"))
            assert "scientificArticle" not in raw, slug
        with sync_playwright() as pw:
            browser = pw.chromium.launch(executable_path=a.chromium, args=["--no-sandbox"])
            results = []
            for device, width, height in [("desktop", 1440, 1000), ("mobile", 390, 844)]:
                page = browser.new_page(viewport={"width": width, "height": height})
                errors = []
                page.on("pageerror", lambda e: errors.append(str(e)))
                test_mode = False
                assert page.goto(base + "/concepts/binary-addition", wait_until="domcontentloaded").status == 200
                expect(page.locator(".scientific-entries")).to_have_count(0)
                for slug in ["program-assignment", "stack-pop", "binary-search", "ontomath-pro-e2114"]:
                    assert page.goto(base + "/concepts/" + slug, wait_until="domcontentloaded").status == 200
                    expect(page.locator("h1")).to_be_visible()
                    expect(page.locator(".scientific-entries")).to_have_count(0)
                    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth"), slug
                    if slug == "program-assignment":
                        expect(page.locator("#article-cross-references")).to_contain_text("Expression (programming)")
                        expect(page.locator("#recommended-learning-context")).to_contain_text("Program variable")
                        expect(page.locator(".curriculum-placements").first).to_be_visible()
                    if slug == "stack-pop":
                        expect(page.locator("#recommended-learning-context")).to_contain_text("Stack")
                page.screenshot(path=a.output / f"{device}-sparse.png")
                test_mode = True
                for slug in ["binary-addition", "binary-search", "logic-absorption-law", "math-circle-area", "program-assignment"]:
                    assert page.goto(base + "/concepts/" + slug, wait_until="domcontentloaded").status == 200
                    expected = cases[BASE_IRI + slug]["scientificArticle"]["entries"]
                    expect(page.locator(".scientific-entries > li")).to_have_count(len(expected))
                    for entry in expected:
                        expect(page.get_by_role("heading", name=entry["title"], exact=True)).to_be_visible()
                    if slug == "binary-addition":
                        expect(page.get_by_text("Derivation and premises", exact=True)).to_be_visible()
                        page.get_by_text("Derivation and premises", exact=True).first.click()
                        expect(page.get_by_text("Exhaustion of single-column bit inputs", exact=False)).to_be_visible()
                    if slug == "binary-search":
                        expect(page.locator(".scientific-conditions").first).to_be_visible()
                    if slug == "logic-absorption-law":
                        expect(page.locator(".article-notation").first).to_be_visible()
                    if slug == "program-assignment":
                        expect(page.get_by_role("heading", name="Curriculum placements", exact=True)).to_be_visible()
                    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth"), slug
                    page.screenshot(path=a.output / f"{device}-{slug}-fixture.png", full_page=True)
                    results.append({"device": device, "slug": slug, "fixtureEntries": len(expected)})
                assert not errors, errors
                page.close()
            browser.close()
        (a.output / "results.json").write_text(json.dumps(results, indent=2))
        print("PASS real Pass 6 default-deny and 10 desktop/mobile renderer fixture checks")
    finally:
        web.terminate()
        try:
            web.wait(timeout=15)
        except subprocess.TimeoutExpired:
            web.kill()
        proxy.shutdown()
