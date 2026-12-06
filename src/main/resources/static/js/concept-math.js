// The data contract uses explicit TeX delimiters. Ordinary currency and source code stay literal.
const math = Array.from(document.querySelectorAll("[data-math]"))
  .filter(element => /\\\(|\\\[/.test(element.textContent));
if (math.length) {
  window.MathJax = {
    loader: { load: ["ui/safe"] },
    tex: { inlineMath: [["\\(", "\\)"]], displayMath: [["\\[", "\\]"]], packages: { "[-]": ["autoload", "require"] } },
    startup: { typeset: false, pageReady: () => MathJax.typesetPromise(math) }
  };
  const loader = document.createElement("script");
  loader.src = "https://cdn.jsdelivr.net/npm/mathjax@3.2.2/es5/tex-chtml.js";
  loader.integrity = "sha384-AHAnt9ZhGeHIrydA1Kp1L7FN+2UosbF7RQg6C+9Is/a7kDpQ1684C2iH2VWil6r4";
  loader.crossOrigin = "anonymous";
  document.head.append(loader);
}
