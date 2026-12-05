#!/usr/bin/env python3
"""Compare the shared public shell and qualify native dialogs in Chromium."""
import argparse
import json
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--base", required=True)
parser.add_argument("--output", type=Path, required=True)
parser.add_argument("--before", action="store_true")
parser.add_argument("--degraded", action="store_true")
parser.add_argument("--chromium", default="/usr/bin/chromium")
args = parser.parse_args()
args.output.mkdir(parents=True, exist_ok=True)
routes = {
    "home": "/", "search": "/search?q=binary", "graph": "/graph",
    "evidence": "/evidence", "concept": "/concepts/binary-heap",
    "concept-graph": "/concepts/binary-heap/graph",
    "formal": "/formal/evidence?concept=https%3A%2F%2Fcurricula.live%2Fid%2Fformal-sciences%2Fconcept%2Fkruskal-s-algorithm",
    "about": "/about", "privacy": "/privacy", "contact": "/contact",
}
active = {"search":"/search","concept":"/search","graph":"/graph","concept-graph":"/graph","evidence":"/evidence","formal":"/evidence"}
results = {}
with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=args.chromium, args=["--no-sandbox"])
    for device, viewport in (("desktop", {"width":1440,"height":1000}), ("mobile", {"width":390,"height":844})):
        page = browser.new_page(viewport=viewport)
        for name, route in routes.items():
            status = page.goto(args.base + route, wait_until="domcontentloaded").status
            if not args.before:
                assert status == 200 or (args.degraded and status in (404,503)), (name,status)
                expect(page.locator("body > header.site-header")).to_have_count(1)
                expect(page.locator("body > footer.site-footer")).to_have_count(1)
                assert page.evaluate("document.documentElement.scrollWidth <= innerWidth"), (device,name)
                if name in active:
                    expect(page.locator(f'.site-navigation a[href="{active[name]}"]')).to_have_attribute("aria-current","true")
            page.screenshot(path=args.output / f"{device}-{name}.png")
            results[f"{device}-{name}"] = status
        if not args.before:
            page.goto(args.base + "/")
            original = page.url
            for name in ("About","Privacy","Contact","Account"):
                trigger = page.locator(f'[data-dialog="{name.lower()}-dialog"]')
                trigger.focus()
                trigger.press("Enter")
                dialog = page.get_by_role("dialog", name=name)
                expect(dialog).to_be_visible()
                expect(dialog.get_by_role("button", name=f"Close {name}")).to_be_focused()
                for _ in range(8):
                    page.keyboard.press("Tab")
                    assert page.evaluate("document.activeElement === document.body || document.activeElement.closest('dialog[open]') !== null"), name
                page.screenshot(path=args.output / f"{device}-dialog-{name.lower()}.png")
                page.keyboard.press("Escape")
                expect(dialog).not_to_be_visible()
                expect(trigger).to_be_focused()
                assert page.url == original
                trigger.click()
                dialog.get_by_role("button", name=f"Close {name}").click()
                expect(trigger).to_be_focused()
            page.locator('[data-dialog="about-dialog"]').click()
            page.get_by_role("link", name="Open About as a page").click()
            expect(page.locator("main h1")).to_have_text("About")
            assert page.url.endswith("/about")
        page.close()
    if not args.before:
        page = browser.new_page(java_script_enabled=False)
        page.goto(args.base + "/")
        page.get_by_role("link", name="Privacy", exact=True).click()
        expect(page.locator("main h1")).to_have_text("Privacy")
        assert page.url.endswith("/privacy")
        page.close()
    browser.close()
(args.output / "results.json").write_text(json.dumps(results, indent=2) + "\n")
print(json.dumps(results))

