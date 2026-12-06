#!/usr/bin/env python3
"""Chromium checks and paired screenshots against the same pinned RDF API."""
import argparse
import json
from pathlib import Path
import subprocess
from urllib.parse import urlparse

from playwright.sync_api import expect, sync_playwright


CONCEPTS = {
    "ontomath-pro-e2114": "elementary mathematics",
    "binary-heap": "data structures",
    "extended-gcd-modular-inverse": "number theory",
    "heap-sort": "algorithms",
    "many-one-reduction": "complexity",
    "dpll-algorithm": "logic",
    "word-ram-fuel-bounded-execution": "formal verification",
    "cartesian-product": "mathematics",
    "kruskal-s-algorithm": "reviewed formal evidence",
}
VIEWS = {"desktop": (1440, 1000), "tablet": (768, 1024), "mobile": (390, 844)}
PAGES = {
    "number": "/concepts/ontomath-pro-e2114",
    "number-connections": "/concepts/ontomath-pro-e2114?view=connections",
    "binary-heap": "/concepts/binary-heap",
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--before", required=True)
    parser.add_argument("--after", required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--chromium", default="/usr/bin/chromium")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    results = {"articles": {}, "viewports": VIEWS, "workflows": []}

    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(executable_path=args.chromium, args=["--no-sandbox"])
        page = browser.new_page(viewport={"width": 1440, "height": 1000})
        errors = []
        page.on("pageerror", lambda error: errors.append(str(error)))
        for slug, subject in CONCEPTS.items():
            assert page.goto(f"{args.after}/concepts/{slug}").status == 200, slug
            expect(page.locator("body > header")).to_have_count(1)
            expect(page.locator("body > footer")).to_have_count(1)
            expect(page.locator("h1")).to_be_visible()
            results["articles"][slug] = {"subject": subject, "title": page.locator("h1").inner_text()}

        for device, (width, height) in VIEWS.items():
            page.set_viewport_size({"width": width, "height": height})
            for name, route in PAGES.items():
                for label, base in (("before", args.before), ("after", args.after)):
                    assert page.goto(base + route).status == 200, (base, route)
                    if label == "after":
                        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
                    page.screenshot(path=args.output / f"{label}-{name}-{device}.png")

        page.set_viewport_size({"width": 1440, "height": 1000})
        graph = args.after + "/concepts/binary-heap/graph"
        assert page.goto(graph).status == 200
        expect(page.locator("#graph-status")).to_contain_text("directed statements", timeout=25000)
        expect(page.locator("#concept-graph path[marker-end]").first).to_be_visible()
        with page.expect_response(lambda response: "depth=1" in response.url and response.ok):
            page.locator("#graph-depth").select_option("1")
        expect(page.locator("#graph-status")).to_contain_text("directed statements")
        with page.expect_response(lambda response: "kind=scientific" in response.url and response.ok):
            page.locator("#graph-kind").select_option("scientific")
        expect(page.locator("#graph-status")).to_contain_text("directed statements")
        page.locator("#graph-direction").select_option("incoming")
        expect(page.locator(".graph-statement-list button").first).to_contain_text("Incoming")
        expect(page.locator(".graph-statement-list button", has_text="Outgoing")).to_have_count(0)
        page.locator("#graph-zoom-in").click()
        page.get_by_role("button", name="Reset view").click()
        page.get_by_role("button", name="Fit to view").click()
        page.screenshot(path=args.output / "after-binary-heap-graph-desktop.png")
        results["workflows"].append("Graph depth, type, direction, zoom, fit and directed edges")

        page.set_viewport_size({"width": 390, "height": 844})
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
        page.get_by_role("button", name="Expand one hop").click()
        expect(page.locator("#graph-status")).to_contain_text("directed statements")
        page.screenshot(path=args.output / "after-binary-heap-graph-mobile.png")
        results["workflows"].append("Mobile graph and bounded neighborhood expansion")

        page.set_viewport_size({"width": 1440, "height": 1000})
        page.goto(args.after + "/concepts/binary-heap?view=connections")
        expect(page.get_by_role("heading", name="Derived taxonomy")).to_be_visible()
        page.get_by_text("Derivation premises", exact=True).first.click()
        expect(page.get_by_text("Rule applied.", exact=False).first).to_be_visible()
        results["workflows"].append("Two asserted premises and the applied SKOS rule")

        page.goto(args.after + "/concepts/kruskal-s-algorithm")
        page.get_by_role("link", name="Inspect formal evidence").click()
        expect(page.locator(".formal-list li").first).to_be_visible()
        page.locator(".formal-list li a").first.click()
        expect(page.locator(".formal-statement")).to_be_visible()
        page.screenshot(path=args.output / "after-formal-declaration-desktop.png")
        results["workflows"].append("Reviewed alignment and exact declaration signature")

        page.goto(args.after + "/concepts/binary-heap?view=provenance")
        expect(page.get_by_role("heading", name="Provenance")).to_be_visible()
        page.locator(".article-section details summary").first.click()
        expect(page.locator(".article-metadata").first).to_be_visible()
        results["workflows"].append("Technical provenance and assertion witness")

        # Synthetic TeX checks only the renderer. The fixture never reaches the API.
        def supply_math(route):
            response = route.fetch()
            markup = response.text().replace("</article>", r'<p id="test-math" data-math>\(x^2\)</p></article>')
            route.fulfill(response=response, body=markup)

        def relay_pinned_math(route):
            # Chromium can use the environment's egress policy through curl.
            path = urlparse(route.request.url).path
            assert path.startswith("/npm/mathjax@3.2.2/")
            body = subprocess.check_output(["curl", "-fsSL", "--max-time", "15", route.request.url])
            content_type = "font/woff" if path.endswith(".woff") else "application/javascript"
            route.fulfill(body=body, content_type=content_type, headers={"access-control-allow-origin": "*"})

        math_page = browser.new_page()
        math_page.route(f"{args.after}/concepts/binary-heap", supply_math)
        math_page.route("https://cdn.jsdelivr.net/npm/mathjax@3.2.2/**", relay_pinned_math)
        math_page.goto(args.after + "/concepts/binary-heap")
        expect(math_page.locator("#test-math mjx-container")).to_be_visible(timeout=25000)
        results["workflows"].append("Pinned MathJax renderer with explicit inline TeX")
        assert not errors, errors
        browser.close()
    (args.output / "browser-checks.json").write_text(json.dumps(results, indent=2) + "\n")


if __name__ == "__main__":
    main()
