"""Qualify the calendar, concept workflow and downloaded PDFs in Chromium."""
import argparse
import json
from pathlib import Path
import subprocess
import unicodedata

from playwright.sync_api import expect, sync_playwright


parser = argparse.ArgumentParser()
parser.add_argument("base_url")
parser.add_argument("output", type=Path)
parser.add_argument("--chromium", default="/usr/bin/chromium")
parser.add_argument("--require-exercises", action="store_true")
args = parser.parse_args()
args.output.mkdir(parents=True, exist_ok=True)
concepts = [
    "binary-search", "prime-number", "array-one-dimensional", "matrix", "control-flow-iteration",
    "control-flow-selection", "stack-data-structure", "opencs-c16028",
]

with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path=args.chromium, args=["--no-sandbox"])
    page = browser.new_page(base_url=args.base_url, viewport={"width": 1440, "height": 950})
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    page.on("console", lambda message: errors.append(message.text) if message.type == "error" else None)
    if not args.require_exercises:
        # Let the shell use the managed proxy for the existing integrity-pinned dependency.
        htmx_url = "https://cdn.jsdelivr.net/npm/htmx.org@2.0.11/dist/htmx.min.js"
        htmx = subprocess.check_output(["curl", "-fsSL", htmx_url])
        page.route(htmx_url, lambda route: route.fulfill(content_type="text/javascript", body=htmx))
    page.goto("/")
    expect(page.locator("#home-suggestions a").first).to_be_visible(timeout=12000)
    assert 1 <= page.locator("#home-suggestions a").count() <= 4
    assert all(url.startswith("/concepts/") for url in page.locator("#home-suggestions a").evaluate_all(
        "(links) => links.map(link => link.getAttribute('href'))"
    ))
    expect(page.get_by_text("Open teacher workspace", exact=True)).to_have_count(0)

    resources = {}
    for slug in concepts:
        response = page.goto("/concepts/" + slug)
        assert response.status == 200, slug
        resources[slug] = page.locator("#learning-resources .resource-list > li").count()
        if args.require_exercises:
            assert resources[slug], f"No published resources on {slug}"

    page.goto("/concepts/binary-search")
    expect(page.locator("#connections").get_by_text("Foundations and structure")).to_be_visible()
    expect(page.locator("#connections").get_by_text("Applications and dependents")).to_be_visible()
    graph = page.locator("#neighborhood-dialog")
    initial_url = page.url
    page.get_by_role("link", name="Explore relationship graph").click()
    expect(graph).to_be_visible()
    expect(graph.locator(".neighborhood-node").first).to_be_visible(timeout=12000)
    graph.locator("[data-perspective]").select_option("applications")
    expect(graph.locator(".neighborhood-node").nth(1)).to_be_visible()
    graph.locator(".neighborhood-node").nth(1).click()
    picked = graph.locator('.neighborhood-node[aria-pressed="true"]').get_attribute("data-iri")
    page.screenshot(path=args.output / "expanded-graph.png")
    page.keyboard.press("Escape")
    assert page.url == initial_url
    expect(page.get_by_role("link", name="Explore relationship graph")).to_be_focused()
    assert page.locator('#concept-neighborhood .neighborhood-node[aria-pressed="true"]').get_attribute("data-iri") == picked
    page.locator("article [data-collect-iri]").first.click()

    page.goto("/concepts/prime-number")
    bookmark = page.locator("article [data-collect-iri]").first
    bookmark.click()
    expect(bookmark).to_have_attribute("aria-pressed", "true")
    bookmark.click()
    expect(bookmark).to_have_attribute("aria-pressed", "false")
    bookmark.click()
    page.goto("/concepts/array-one-dimensional")
    page.locator("article [data-collect-iri]").first.click()

    page.get_by_role("link", name="Teacher Planning").click()
    expect(page.locator("#teacher-planning-drawer")).to_be_visible()
    frame = page.frame_locator("#teacher-planning-drawer iframe")
    frame.get_by_role("spinbutton", name="Lessons per week").fill("2")
    frame.get_by_role("spinbutton", name="Lessons per week").press("Tab")
    frame.get_by_text("Plan settings", exact=True).click()
    frame.get_by_label("County break").select_option("2027-02-15")
    frame.get_by_label("School", exact=True).fill("Școala Gimnazială")
    frame.get_by_label("Teacher", exact=True).fill("Ștefania Mureșan")
    frame.get_by_label("Class", exact=True).fill("VII B")
    frame.get_by_label("Subject", exact=True).fill("Informatică")
    frame.get_by_role("button", name="Save settings").click()
    expect(frame.locator("#calendar-capacity")).to_have_text("0 of 72 lessons planned")
    frame.get_by_text("Plan settings", exact=True).click()
    frame.get_by_text("Collected concepts", exact=False).first.click()
    binary = frame.get_by_role("button", name="Binary search", exact=True)
    prime = frame.get_by_role("button", name="Prime number", exact=True)
    slots = frame.locator("[data-slot]")
    binary.drag_to(slots.nth(0))
    binary.click()
    prime.click()
    slots.nth(1).click()
    binary.click()
    prime.click()
    expect(frame.locator("#calendar-capacity")).to_have_text("2 of 72 lessons planned")
    slots.nth(1).click()
    expect(frame.locator("#calendar-editor")).to_be_visible()
    frame.locator('#calendar-lesson select[name="type"]').select_option("Exercises")
    frame.get_by_label("Lesson title", exact=True).fill("Exerciții de căutare")
    frame.get_by_text("Objectives, activities and duration", exact=True).click()
    frame.get_by_label("Learning objectives or verified competencies").fill("Explică invarianta căutării.")
    frame.get_by_role("button", name="Save and duplicate", exact=True).click()
    expect(frame.locator("#calendar-capacity")).to_have_text("3 of 72 lessons planned")

    slots.nth(0).drag_to(slots.nth(1))
    expect(slots.nth(0)).to_contain_text("Exerciții de căutare")
    state = page.evaluate("JSON.parse(localStorage.getItem('curricula.planner.draft.v1'))")
    assert sorted(len(item["concepts"]) for unit in state["units"] for item in unit["items"]) == [1, 2, 2]
    frame.get_by_role("spinbutton", name="Lessons per week").fill("1")
    frame.get_by_role("spinbutton", name="Lessons per week").press("Tab")
    expect(frame.get_by_role("heading", name="Lessons to place")).to_be_visible()
    frame.get_by_role("spinbutton", name="Lessons per week").fill("2")
    frame.get_by_role("spinbutton", name="Lessons per week").press("Tab")
    expect(frame.locator("#calendar-capacity")).to_have_text("3 of 72 lessons planned")

    page.get_by_role("button", name="Expand", exact=True).click()
    expect(page.locator("#teacher-planning-drawer")).to_have_class("is-expanded")
    page.screenshot(path=args.output / "calendar-desktop.png")
    with page.expect_download() as downloading:
        frame.get_by_role("button", name="Download PDF").click()
    pdf = args.output / downloading.value.suggested_filename
    downloading.value.save_as(pdf)
    text = unicodedata.normalize("NFKC", subprocess.check_output(["pdftotext", "-layout", pdf, "-"], text=True))
    for expected in ["Planificare calendaristică anuală", "Școala Gimnazială", "Ștefania Mureșan", "VII B",
                     "Exerciții de căutare", "Explică invarianta", "căutării.", "72", "PROIECT"]:
        assert expected in text, expected
    subprocess.run(["pdftoppm", "-r", "115", "-png", "-f", "1", "-singlefile", pdf,
                    args.output / "annual-plan-page-1"], check=True)

    page.get_by_role("button", name="Return to article").click()
    page.get_by_role("navigation", name="Primary navigation").get_by_role("link", name="Concepts", exact=True).click()
    expect(page.locator("#teacher-planning-drawer")).to_be_visible()
    expect(frame.locator("#calendar-capacity")).to_have_text("3 of 72 lessons planned")
    page.reload()
    expect(frame.locator("#calendar-capacity")).to_have_text("3 of 72 lessons planned")
    page.goto("/planner")
    expect(page.locator("#calendar-capacity")).to_have_text("3 of 72 lessons planned")
    for width in [820, 390]:
        page.set_viewport_size({"width": width, "height": 850})
        assert page.evaluate("document.documentElement.scrollWidth <= window.innerWidth")
        page.screenshot(path=args.output / f"calendar-{width}.png")
    page.set_viewport_size({"width": 390, "height": 850})
    page.goto("/concepts/binary-search/graph")
    expect(page.locator("#concept-graph")).to_be_visible()
    if not page.locator("#teacher-planning-drawer").is_visible():
        page.get_by_role("link", name="Teacher Planning").click()
    expect(frame.locator("#calendar-capacity")).to_have_text("3 of 72 lessons planned")
    page.get_by_role("button", name="Expand", exact=True).click()
    assert frame.locator("html").evaluate("(el) => el.scrollWidth <= el.clientWidth")
    page.screenshot(path=args.output / "drawer-mobile.png")
    assert not errors, errors
    print(json.dumps({"workflow": "passed", "exercise_counts": resources, "pdf": str(pdf)}, ensure_ascii=False))
    browser.close()
