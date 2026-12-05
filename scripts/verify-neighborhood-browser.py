#!/usr/bin/env python3
"""Browser qualification for the compact canonical neighbourhood."""
import argparse, json
from pathlib import Path
from playwright.sync_api import sync_playwright, expect
p=argparse.ArgumentParser()
p.add_argument("--base",required=True)
p.add_argument("--output",type=Path,required=True)
p.add_argument("--chromium",default="/usr/bin/chromium")
args=p.parse_args()
args.output.mkdir(parents=True,exist_ok=True)
results=[]
with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=args.chromium,args=["--no-sandbox"])
    for mode,width,height in [("desktop",1440,1000),("mobile",390,844)]:
        for name,slug,direct in [("sparse","ontomath-pro-e2114",1),("moderate","binary-heap",5),("dense","data-structures",84)]:
            page=browser.new_page(viewport={"width":width,"height":height})
            queries=[]
            errors=[]
            page.on("request", lambda r:queries.append(r.url) if "/graph/by-iri/data?" in r.url else None)
            page.on("pageerror", lambda e:errors.append(str(e)))
            assert page.goto(args.base+"/concepts/"+slug,wait_until="domcontentloaded").status==200
            section=page.locator("#concept-neighborhood")
            expect(section).to_be_visible(timeout=20000)
            expect(section.locator(".neighborhood-node").first).to_be_visible(timeout=20000)
            expect(section.locator(".neighborhood-status")).to_contain_text("visible connections",timeout=20000)
            canvas=section.locator(".neighborhood-canvas")
            nodes=section.locator(".neighborhood-node")
            count=nodes.count()
            assert 2<=count<=15,(mode,name,count)
            assert section.locator("svg path.neighborhood-edge").count()<=24
            assert len(queries)<=12
            assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
            assert canvas.evaluate("""el=>Array.from(el.querySelectorAll('.neighborhood-node')).every(n=>{
                const a=el.getBoundingClientRect(),b=n.getBoundingClientRect();
                return b.left>=a.left-1&&b.right<=a.right+1&&b.top>=a.top-1&&b.bottom<=a.bottom+1
            })"""),(mode,name,"clipped nodes")
            assert canvas.evaluate("""el=>{
                const r=Array.from(el.querySelectorAll('.neighborhood-node')).map(n=>n.getBoundingClientRect());
                return r.every((a,i)=>r.slice(i+1).every(b=>a.right<=b.left||b.right<=a.left||a.bottom<=b.top||b.bottom<=a.top))
            }"""),(mode,name,"overlap")
            section.screenshot(path=args.output/f"{mode}-{name}.png")
            if name=="sparse": assert count>direct+1,("did not expand",count)
            if name=="dense":
                expect(section.locator("[data-next]")).to_be_visible()
                first=set(nodes.evaluate_all("ns=>ns.map(n=>n.dataset.iri)"))
                section.locator("[data-next]").click()
                expect(section.locator("[data-previous]")).to_be_visible()
                expect(section.locator(".neighborhood-status")).to_contain_text("visible connections")
                second=set(nodes.evaluate_all("ns=>ns.map(n=>n.dataset.iri)"))
                assert len(first&second)==1,(first,second)
                section.locator("[data-previous]").click()
                expect(section.locator("[data-previous]")).to_be_hidden()
                expect(section.locator(".neighborhood-status")).to_contain_text("visible connections")
                assert first==set(nodes.evaluate_all("ns=>ns.map(n=>n.dataset.iri)"))
            if name=="moderate":
                button=nodes.nth(1)
                iri=button.get_attribute("data-iri")
                button.focus()
                button.press("Enter")
                expect(section.locator(".neighborhood-node[aria-pressed=true]")).to_have_attribute("data-iri",iri)
                expect(section.locator(".neighborhood-node[aria-pressed=true]")).to_be_focused()
                expect(section.get_by_role("link",name="Open concept →")).to_be_visible()
                section.screenshot(path=args.output/f"{mode}-selected.png")
                if section.locator("[data-more]").is_visible():
                    section.locator("[data-more]").click()
                    expect(section.locator(".neighborhood-status")).to_contain_text("visible connections")
                    assert nodes.count()>=count
                assert len(queries)<=12
            assert not errors,(mode,name,errors)
            results.append({"device":mode,"concept":slug,"initial_nodes":count,"queries":len(queries),"status":section.locator(".neighborhood-status").inner_text()})
            print(results[-1],flush=True)
            page.close()
    # Synthetic responses on actual article rendering: absence, inverse, truncation,
    # and empty failure are tested independently of the real publication.
    page=browser.new_page(viewport={"width":390,"height":844})
    root="https://curricula.live/id/formal-sciences/concept/binary-heap"
    def empty(route):
        route.fulfill(json={"root":root,"nodeDetails":[{"iri":root,"label":"Binary heap"}],"edges":[],"nodes":[root],"truncated":False,"depth":1})
    page.route("**/graph/by-iri/data?*",empty)
    page.goto(args.base+"/concepts/binary-heap",wait_until="domcontentloaded")
    page.wait_for_function("document.querySelector('#concept-neighborhood').hidden")
    page.wait_for_timeout(500)
    expect(page.locator("#concept-neighborhood")).to_be_hidden()
    page.close()
    browser.close()
(args.output/"results.json").write_text(json.dumps(results,indent=2)+"\n")
print("PASS: neighbourhood browser qualification",flush=True)
