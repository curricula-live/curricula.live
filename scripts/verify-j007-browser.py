"""Browser acceptance for the J007 release candidate and the public rollout."""
import argparse
import csv
import json
from pathlib import Path
import subprocess
import unicodedata
from urllib.parse import quote

from playwright.sync_api import expect, sync_playwright


parser = argparse.ArgumentParser()
parser.add_argument("base_url")
parser.add_argument("output", type=Path)
parser.add_argument("--textbook")
parser.add_argument("--local-cdn", action="store_true")
parser.add_argument("--require-reviewed", action="store_true")
args = parser.parse_args()
args.output.mkdir(parents=True, exist_ok=True)

concepts = [
    "binary-search", "prime-number", "array-one-dimensional", "matrix", "control-flow-iteration",
    "control-flow-selection", "sorting-problem", "divisibility", "stack-data-structure", "dijkstra-s-algorithm",
]
resource_counts = dict(zip(concepts, [28, 7, 112, 3, 22, 15, 54, 9, 0, 0]))
note = "Matematică — compară creșterea secvențelor."
draft_key = "curricula.planner.draft.v1"


def pdf_text(file):
    return unicodedata.normalize("NFKC", subprocess.check_output(["pdftotext", "-layout", file, "-"], text=True))


def raster(file, prefix, page=1):
    subprocess.run(["pdftoppm", "-png", "-r", "105", "-f", str(page), "-singlefile", file,
                    args.output / prefix], check=True)


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
    context = browser.new_context(base_url=args.base_url, viewport={"width":1280, "height":900})
    page = context.new_page()
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    if args.local_cdn:
        url = "https://cdn.jsdelivr.net/npm/htmx.org@2.0.11/dist/htmx.min.js"
        script = subprocess.check_output(["curl", "-fsSL", url])
        context.route(url, lambda route: route.fulfill(content_type="text/javascript", body=script))

    page.goto("/")
    expect(page.locator("#home-suggestions a").first).to_be_visible(timeout=14000)
    assert all(suggestion.startswith("/concepts/") for suggestion in page.locator("#home-suggestions a")
               .evaluate_all("(nodes) => nodes.map(node => node.getAttribute('href'))"))
    for query, label in [("binary numbers", "Binary number representation"), ("arrays", "Array (data structure)")]:
        page.goto("/search?category=concepts&q=" + quote(query))
        expect(page.locator(".legacy-result-title").first).to_have_text(label)
        expect(page.locator(".legacy-concept-result .legacy-result-meta")).to_have_count(0)
        expect(page.get_by_text("Archive search is unavailable", exact=False)).to_have_count(0)
    page.goto("/search?category=concepts&q=binry+serch")
    expect(page.get_by_role("combobox")).to_have_value("binry serch")
    page.get_by_role("link", name="Binary search", exact=True).click()
    expect(page.locator(".legacy-result-title").first).to_have_text("Binary search")

    seen_direct = False
    seen_contextual = False
    reviewed = 0
    for slug, count in resource_counts.items():
        response = page.goto("/concepts/" + slug)
        assert response.status == 200, slug
        exercises = page.locator("#learning-resources")
        reviewed += page.locator(".scientific-entries > li").count()
        if count:
            page.get_by_role("navigation", name="Concept views").get_by_role("link", name="Exercises").click()
            expect(exercises).to_be_visible()
            expect(exercises.locator("ul.resource-list > li")).to_have_count(min(count, 3))
            if count > 3:
                expect(exercises.get_by_role("link", name=f"Explore all {count} resources")).to_be_visible()
            seen_direct |= "Direct practice" in exercises.inner_text()
            seen_contextual |= "Related topic / possible approach" in exercises.inner_text()
        else:
            expect(exercises).to_have_count(0)
        page.locator("article [data-collect-iri]").first.click()
    assert seen_direct and seen_contextual
    if args.require_reviewed:
        assert reviewed > 0, "Qualified structured article content was absent"

    page.goto("/concepts/binary-search")
    page.get_by_role("navigation", name="Concept views").get_by_role("link", name="Connections").click()
    expect(page.locator("#connections").get_by_text("Foundations and structure")).to_be_visible()
    expect(page.locator("#connections").get_by_text("Applications and dependents")).to_be_visible()
    page.get_by_role("navigation", name="Concept views").get_by_role("link", name="Graph").click()
    graph = page.frame_locator(".concept-graph-frame")
    expect(graph.locator("svg .graph-node").first).to_be_visible(timeout=14000)
    graph.locator("#graph-direction").select_option("applications")
    assert page.url.endswith("#graph")
    page.get_by_role("navigation", name="Concept views").get_by_role("link", name="Overview").click()
    expect(page.locator(".concept-graph-frame")).not_to_be_visible()

    page.goto("/concepts/binary-search/graph")
    expect(page.locator("svg .graph-node").first).to_be_visible(timeout=14000)
    assert page.locator("svg .graph-node").count() <= 13
    page.goto("/concepts/binary-search")
    page.get_by_role("link", name="Teacher Planning").click()
    frame = page.frame_locator("#teacher-planning-drawer iframe")
    frame.get_by_role("spinbutton", name="Lessons per week").fill("2")
    frame.get_by_role("spinbutton", name="Lessons per week").press("Tab")
    settings = frame.locator("#calendar-settings")
    frame.get_by_text("Plan settings", exact=True).click()
    for name,value in [("school","Școala Gimnazială"),("teacher","Ștefania Mureșan"),
                       ("title","Introducere în programare"),("subject","Informatică"),("group","IX A"),
                       ("timetable","1,0,1,0,0,0,0"),("excluded","2026-09-16")]:
        settings.locator(f"[name={name}]").fill(value)
    settings.locator("[name=county]").select_option("2027-02-15")
    settings.get_by_role("button", name="Save settings").click()
    expect(frame.locator('[data-slot^="2026-09-16"]')).to_have_count(0)
    frame.get_by_text("Plan settings", exact=True).click()
    frame.locator(".calendar-library summary").click()
    expect(frame.locator("#calendar-collection button")).to_have_count(10)
    slots = frame.locator("[data-slot]")
    form = frame.locator("#calendar-lesson")
    editor = frame.locator("#calendar-editor")
    binary = frame.locator("#calendar-collection").get_by_role("button", name="Binary search", exact=True)
    prime = frame.locator("#calendar-collection").get_by_role("button", name="Prime number", exact=True)
    binary.click()
    slots.nth(0).click()
    expect(slots.nth(0)).to_contain_text("Binary search")
    prime.click()
    slots.nth(1).click()
    slots.nth(2).click()
    prime.click()
    binary.click()

    def edit(index, title, activity, interdisciplinary=False, duration=None, duplicate=False):
        slots.nth(index).click()
        expect(editor).to_be_visible()
        form.locator("[name=label]").fill(title)
        form.locator("[name=type]").select_option(activity)
        if interdisciplinary or duration:
            form.get_by_text("Objectives, activities and duration", exact=True).click()
            form.locator("[name=objectives]").fill("Explică o strategie de căutare.")
        if interdisciplinary:
            form.get_by_text("Cross-curricular connections", exact=True).click()
            form.locator("[name=crossCurricular]").fill(note)
        if duration:
            form.locator("[name=minutes]").fill(str(duration))
        form.get_by_role("button", name="Save and duplicate" if duplicate else "Save lesson", exact=True).click()

    edit(0,"Introducere în algoritmi","Teaching")
    edit(1,"Consolidare","Consolidation")
    edit(2,"Exerciții de căutare","Exercises",interdisciplinary=True,duplicate=True)
    edit(5,"Test de căutare","Test",duration=50)
    edit(6,"Evaluare extinsă","Exam",duration=60)
    expect(frame.locator("#calendar-conflicts")).to_contain_text("60 minutes needs an extended period")
    expect(frame.locator("[data-slot]").filter(has_text="Evaluare extinsă")).to_have_count(0)
    slots.nth(2).drag_to(slots.nth(1))

    def draft():
        return page.evaluate("(key) => JSON.parse(localStorage.getItem(key))", draft_key)

    lessons = [item for unit in draft()["units"] for item in unit["items"]]
    assert len(lessons) == 6 and all(item["type"] not in ["Assessment", "Revision", "Contingency"] for item in lessons)
    assert sum(item["type"] == "Test" and item["minutes"] == 50 and bool(item["slot"]) for item in lessons) == 1
    assert sum(len(item["concepts"]) > 1 for item in lessons) >= 2
    assert sum(item.get("crossCurricular") == note for item in lessons) == 2

    page.once("dialog", lambda prompt: prompt.accept())
    frame.get_by_role("spinbutton", name="Lessons per week").fill("1")
    frame.get_by_role("spinbutton", name="Lessons per week").press("Tab")
    assert sum(len(unit["items"]) for unit in draft()["units"]) == 6
    frame.get_by_text("Plan settings", exact=True).click()
    settings.locator("[name=timetable]").fill("1,0,1,0,0,0,0")
    settings.get_by_role("button", name="Save settings").click()
    expect(frame.locator("[data-slot]").filter(has_text="Test de căutare")).to_have_count(1)

    page.get_by_role("button", name="Expand", exact=True).click()
    page.screenshot(path=args.output / "planner-expanded.png")
    page.get_by_role("button", name="Return to article").click()
    page.get_by_role("button", name="Close planning").click()
    page.goto("/planner")
    page.reload()
    expect(page.locator("[data-slot]").filter(has_text="Test de căutare")).to_have_count(1)

    def download(button):
        with page.expect_download() as downloaded:
            page.get_by_role("button", name=button, exact=True).click()
        file = args.output / downloaded.value.suggested_filename
        downloaded.value.save_as(file)
        return file

    romanian = download("Download PDF")
    assert "PROIECT" in pdf_text(romanian) and "Matematică" in pdf_text(romanian)
    raster(romanian,"annual-ro")
    page.get_by_text("Plan settings", exact=True).click()
    standalone = page.locator("#calendar-settings")
    standalone.locator("[name=language]").select_option("en")
    standalone.get_by_role("button", name="Save settings").click()
    english = download("Download PDF")
    assert "Annual teaching plan" in pdf_text(english) and "Test de căutare" in pdf_text(english)
    raster(english,"annual-en")
    page.get_by_text("Plan settings", exact=True).click()
    page.get_by_text("Teaching units, starters and exports", exact=True).click()
    draft_file = download("Export draft")
    csv_file = download("Export CSV")
    ics_file = download("Export calendar")
    exported = json.loads(draft_file.read_text())["draft"]
    assert exported["schemaVersion"] == 2 and exported["calendarSchemaVersion"] == 3
    assert exported["units"][0]["items"][0]["label"] == "Introducere în algoritmi"
    assert exported["units"][0]["items"][-1]["label"] == "Evaluare extinsă"
    assert note in draft_file.read_text() and all(item["concepts"] is not None for unit in exported["units"] for item in unit["items"])
    with csv_file.open() as file:
        csv_rows = list(csv.DictReader(file))
    assert note in [row["Cross-curricular connections"] for row in csv_rows]
    assert "20260916" not in ics_file.read_text() and ics_file.read_text().count("BEGIN:VEVENT") == 5
    print_file = args.output / "annual-print.pdf"
    page.pdf(path=print_file, prefer_css_page_size=True)
    assert "Matematică" in pdf_text(print_file) and "Annual teaching plan" in pdf_text(print_file)
    raster(print_file,"annual-print")

    for width in [1280, 768, 390]:
        test_page = context.new_page()
        test_page.set_viewport_size({"width":width,"height":920})
        test_page.goto("/search")
        test_page.keyboard.press("Tab")
        expect(test_page.get_by_role("link", name="Skip to content")).to_be_focused()
        skip = test_page.locator(".skip-link").bounding_box()
        brand = test_page.locator(".site-brand").bounding_box()
        assert skip["y"] + skip["height"] <= brand["y"], width
        test_page.keyboard.press("Enter")
        expect(test_page.locator("#content")).to_be_focused()
        test_page.keyboard.press("Tab")
        assert test_page.locator("#content :focus").count() == 1
        test_page.goto("/planner")
        assert test_page.evaluate("document.documentElement.scrollWidth <= innerWidth")
        test_page.screenshot(path=args.output / f"planner-{width}.png")
        test_page.close()

    if args.textbook:
        book = context.new_page()
        book.goto(args.textbook)
        expect(book.locator("h1")).to_have_text("Algorithms and programs")
        book.locator("#present").click()
        book.keyboard.press("ArrowRight")
        expect(book.locator("#classroom")).to_be_visible()
        book.keyboard.press("Escape")
        book.locator(".menu summary").click()
        book.locator("#import").set_input_files(draft_file)
        expect(book.locator("h1")).to_have_text("Introducere în algoritmi")
        assert book.locator("#nav a").count() == 6
        reference = book.locator(".concept[data-iri$='/binary-search']").first
        expect(reference).to_be_visible()
        reference.locator("summary").first.click()
        reference.get_by_text("Exercise references", exact=True).click()
        expect(reference.locator(".live details[open] li a").first).to_be_visible()
        book.screenshot(path=args.output / "textbook-import.png")
    assert not errors, errors
    summary = {"resources":resource_counts,"reviewedEntriesOnSampledPages":reviewed,
               "viewports":[1280,768,390],"textbookImport":bool(args.textbook),"pageErrors":errors}
    (args.output / "acceptance.json").write_text(json.dumps(summary,indent=2) + "\n")
    print(json.dumps(summary))
    browser.close()
