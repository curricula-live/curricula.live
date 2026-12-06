#!/usr/bin/env python3
"""Real browser + HTTP checks of the RC5 web application. No Selenium dependency."""
import argparse, base64, hashlib, json, os, re, subprocess, tempfile, time
from pathlib import Path
from urllib.parse import urlencode, urlsplit, parse_qs
from urllib.request import build_opener, ProxyHandler, Request
from urllib.error import HTTPError

OPENER = build_opener(ProxyHandler({}))
BASE = "https://curricula.live/id/formal-sciences/concept/"
REV = "https://curricula.live/id/formal-sciences/formal/tcslib/revision/0fbb65f2072e5cea340e1f69e0bdcd57cd56945b/declaration/"
SLUGS = ["kruskal-s-algorithm","many-one-reduction","cartesian-product","word-ram-fuel-bounded-execution","boolean-circuit-satisfiability","singleton-bound","p-versus-np-separation-conjecture","dpll-algorithm"]

def http(url, method="GET", body=None, headers=None):
    req=Request(url, data=body, method=method, headers=headers or {})
    try:
        with OPENER.open(req,timeout=30) as r: return r.status,r.read()
    except HTTPError as e: return e.code,e.read()

def route(path, **kw): return path+"?"+urlencode(kw)

class Browser:
    def __init__(self, port, chromium, driver):
        self.base=f"http://127.0.0.1:{port}"
        self.p=subprocess.Popen([driver,f"--port={port}"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        self.session=None
        for _ in range(100):
            try:
                if http(self.base+"/status")[0]==200: break
            except OSError: pass
            time.sleep(.1)
        self.session=self.call("POST","/session",{"capabilities":{"alwaysMatch":{"browserName":"chrome","goog:chromeOptions":{"binary":chromium,"args":["--headless=new","--disable-dev-shm-usage","--window-size=1280,900"]}}}})["sessionId"]
    def call(self,method,path,body=None):
        code,data=http(self.base+path,method,json.dumps(body).encode() if body is not None else None,{"Content-Type":"application/json"})
        value=json.loads(data)["value"]
        if code>=400: raise AssertionError(str(value))
        return value
    def execute(self,script,*args):
        return self.call("POST",f"/session/{self.session}/execute/sync",{"script":script,"args":list(args)})
    def go(self,url):
        self.call("POST",f"/session/{self.session}/url",{"url":url})
    def click(self,selector):
        el=self.call("POST",f"/session/{self.session}/element",{"using":"css selector","value":selector})
        self.call("POST",f"/session/{self.session}/element/{next(iter(el.values()))}/click",{})
    def until(self,script,seconds=15):
        for _ in range(seconds*5):
            if self.execute(script): return
            time.sleep(.2)
        raise AssertionError(script)
    def close(self):
        try:
            if self.session:self.call("DELETE",f"/session/{self.session}")
        finally:self.p.terminate();self.p.wait(timeout=15)

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--web",required=True);p.add_argument("--reviewed",type=Path,required=True)
    p.add_argument("--chromium",default="/usr/bin/chromium");p.add_argument("--driver",default="chromedriver")
    p.add_argument("--driver-port",type=int,default=19517);p.add_argument("--evidence",type=Path,required=True)
    p.add_argument("--htmx",type=Path,help="Local relay of exact SRI-pinned upstream script; only if CDN unavailable")
    args=p.parse_args()
    web=args.web.rstrip("/")
    data=json.loads(args.reviewed.read_text()); rows={d["revision_id"]:d for d in data["declarations"]}
    evidence={"checks":[],"htmx_transport":"CDN","scientific_workflows":[]}
    def passed(name,**kw):
        evidence["checks"].append({"name":name,**kw});print("PASS",name,flush=True)
    b=Browser(args.driver_port,args.chromium,args.driver)
    try:
        for slug in SLUGS:
            started=time.perf_counter();b.go(web+"/concepts/"+slug)
            expected=[a for a in data["alignments"] if a["concept"]==BASE+slug]
            if not expected:
                assert not b.execute("return !!document.querySelector('#formal-knowledge')")
                b.go(web+route("/formal/evidence", concept=BASE+slug))
                assert b.execute("return document.querySelector('#formal-knowledge').innerText").find(
                    "does not establish that no formalization exists elsewhere") >= 0
                passed("Sparse concept omits formal section", slug=slug)
                continue
            assert b.execute("return !!document.querySelector('#formal-knowledge a')")
            if not b.execute("return typeof htmx !== 'undefined'"):
                if not args.htmx:raise AssertionError("CDN HTMX unavailable; supply exact pinned asset")
                content=args.htmx.read_bytes()
                assert base64.b64encode(hashlib.sha384(content).digest()).decode()=="2OatzQy1H+Zd/IIrjr1TcuDGqLXeHhbooAyJY1KdQMKnr4LZ22k31GBLdYKHmVjg"
                # Load only the exact SRI-verified script in the test browser.
                b.execute("const s=document.createElement('script');s.text=arguments[0];document.head.appendChild(s);htmx.process(document.body);",content.decode())
                evidence["htmx_transport"]="SRI-verified local test relay"
            b.execute("window.__samePage=1;window.__swaps=0;document.body.addEventListener('htmx:afterSwap',()=>window.__swaps++);")
            b.click("#formal-knowledge a")
            b.until("return window.__swaps > 0 && window.__samePage === 1")
            actual=b.execute("return [...document.querySelectorAll('#formal-knowledge .formal-list li a')].map(a=>({href:a.href,name:a.textContent}))")
            assert {parse_qs(urlsplit(a["href"]).query)["revision"][0] for a in actual}=={a["revision_id"] for a in expected},slug
            text=b.execute("return document.querySelector('#formal-knowledge').innerText")
            if not expected:assert "does not establish that no formalization exists elsewhere" in text
            else:
                assert f"{len(expected)} reviewed alignments" in text
                for a in expected:assert a["role"] in text and rows[a["revision_id"]]["formal_system"] in text
            for link in actual:
                rid=parse_qs(urlsplit(link["href"]).query)["revision"][0]
                record=rows[rid];b.go(link["href"])
                assert b.execute("return document.querySelector('h1').textContent")==record["name"]
                assert b.execute("return document.querySelector('.formal-statement').textContent")==record["elaborated_type"],rid
                if record.get("source_url"):
                    assert b.execute("return [...document.links].some(a=>a.href===arguments[0])",record["source_url"]),rid
                if record.get("direct_admission"):
                    assert "does not establish that the mathematical conjecture is solved" in b.execute("return document.body.innerText")
                if record["name"]=="WordRAM.exec":
                    assert b.execute("return !![...document.links].find(a=>a.textContent==='Next dependencies')")
                    b.click("nav[aria-label='Dependency pages'] a:last-child")
                    assert "offset=25" in b.execute("return location.search")
                    target=b.execute("return [...document.links].find(a=>a.textContent.endsWith('/WordRAM.Instr.reject'))?.href")
                    assert target
                    b.click("a[href*='WordRAM.Instr.reject']")
                    assert b.execute("return document.querySelector('h1').textContent")=="WordRAM.Instr.reject"
                    assert b.execute("return document.querySelector('.formal-statement').textContent")=="WordRAM.Instr"
                    assert "no reviewed concept alignment" in b.execute("return document.body.innerText")
                    passed("native dependency through second dependency page")
                    b.go(web+route("/formal/declaration",revision=REV+"does-not-exist",nativeLookup="true"))
                    assert "outside the selected local native shards" in b.execute("return document.body.innerText")
                    b.go(web+route("/formal/declaration",revision=REV+"WordRAM.Instr.reject"))
                    assert "outside the reviewed projection" in b.execute("return document.body.innerText")
                    b.click("a[href*='nativeLookup=true']")
                    assert b.execute("return document.querySelector('h1').textContent")=="WordRAM.Instr.reject"
            evidence["scientific_workflows"].append({"concept":slug,"alignments":len(expected),"elapsed_seconds":round(time.perf_counter()-started,3)})
            passed("browser "+slug)
        for path,marker in [("/search?q=Kruskal","Kruskal"),("/concepts/dpll-algorithm","Provenance and supporting evidence"),("/concepts/dpll-algorithm/graph","concept-graph.js"),("/concepts/dpll-algorithm?view=curriculum","Curriculum"),("/concepts/dpll-algorithm?view=pedagogical","Pedagogical"),("/concepts/by-iri?"+urlencode({"iri":BASE+"dpll-algorithm"}),"Formal knowledge")]:
            code,raw=http(web+path);assert code==200 and marker in raw.decode(),path
            passed(path)
        for path in ["/formal/evidence?concept=file:///etc/passwd","/formal/declaration?revision=https://evil.invalid/foo","/formal/evidence?"+urlencode({"concept":BASE+"dpll-algorithm","offset":10001})]:
            assert http(web+path)[0]==400
        passed("invalid identifiers and offsets refused")
        assert http(web+"/formal/declaration","POST",b"")[0] in (403,405)
        passed("public mutation refused")
        evidence["result"]="PASS"
    finally:
        b.close();args.evidence.write_text(json.dumps(evidence,indent=2)+"\n")

if __name__=="__main__":main()

