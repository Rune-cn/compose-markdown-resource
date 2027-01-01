"""Run the official CommonMark and GitHub Flavored Markdown examples on the JVM."""
import base64
import hashlib
import html
from html.parser import HTMLParser
import json
import os
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "build" / "specs"
SOURCES = {
    "commonmark.json": ("https://spec.commonmark.org/0.31.2/spec.json",
        "d431b29d97b6f73e69d547109cf5081578fac931e72afe95639ebe766c1b2a20"),
    "gfm.html": ("https://github.github.com/gfm/",
        "b153d814fdfc8624bb6da7449162c1cd707a637f7d1c1b636eb44b9cf63fa220"),
}


def read_spec(filename):
    url, checksum = SOURCES[filename]
    path = OUT / filename
    if not path.exists():
        with urllib.request.urlopen(url, timeout=45) as response:
            data = response.read()
    else:
        data = path.read_bytes()
    if hashlib.sha256(data).hexdigest() != checksum:
        raise ValueError(f"Unexpected digest for {url}. Check the version and extractor before updating.")
    if not path.exists():
        path.write_bytes(data)
    return data.decode("utf-8")


def gfm_examples():
    # The published HTML marks spaces with spans and represents tabs with arrows.
    source = read_spec("gfm.html")
    pattern = re.compile(
        r'<div class="example" id="example-(\d+)">'
        r'(?:(?!<div class="example").)*?'
        r'<code class="language-markdown">(.*?)</code></pre>'
        r'.*?<code class="language-html">(.*?)</code></pre>', re.S,
    )
    def clean(s):
        return html.unescape(re.sub('<[^>]*>', '', s)).replace('→', '\t')
    for match in pattern.finditer(source):
        section = source[source.rindex('<span class="number">', 0, match.start()):]
        title = clean(section.split('</span>', 1)[1].split('</h', 1)[0]).strip()
        yield dict(example=int(match[1]), section=title, markdown=clean(match[2]), html=clean(match[3]))


def suites():
    for suite, cases, count in [
        ("CommonMark", json.loads(read_spec("commonmark.json")), 652),
        ("GFM", list(gfm_examples()), 677),
    ]:
        if [c["example"] for c in cases] != list(range(1, count + 1)):
            raise ValueError(f"Invalid {suite} example sequence")
        for case in cases:
            yield dict(suite=suite, **case)


class HTMLTokens(HTMLParser):
    """Keep all data and comments, normalize references, attribute order and void-tag syntax."""
    void = set("area base br col embed hr img input link meta param source track wbr".split())

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.tokens = []

    def handle_starttag(self, tag, attrs):
        self.tokens.append(("start", tag, sorted(attrs, key=lambda a: a[0])))

    def handle_startendtag(self, tag, attrs):
        self.handle_starttag(tag, attrs)
        if tag not in self.void:
            self.handle_endtag(tag)

    def handle_endtag(self, tag):
        self.tokens.append(("end", tag))

    def handle_data(self, data):
        self.tokens.append(("text", data))

    def handle_comment(self, data):
        self.tokens.append(("comment", data))

    def handle_decl(self, decl):
        self.tokens.append(("decl", decl))

    def handle_pi(self, data):
        self.tokens.append(("pi", data))


def normalize(source):
    parser = HTMLTokens()
    parser.feed(source)
    parser.close()
    return parser.tokens


def report(cases):
    captures = sum(c["height"] > 0 for c in cases)
    extended = sum(c["extended_height"] > 0 for c in cases)
    lines = ["# Markdown conformance", "",
             f"Compose measured {len(cases)} examples at 320 dp. Pixel capture succeeded for "
             f"{captures} non-empty viewports. {len(cases) - captures} measured zero height.", "",
             f"Default Extended mode measured all {len(cases)} examples again. Pixel capture succeeded for "
             f"{extended} non-empty viewports. {len(cases) - extended} measured zero height. "
             "These are layout checks, not pixel comparisons.", "",
             "Chapter uses the base dialect outside extension sections. Fixed uses all GFM extensions "
             "throughout the GFM suite. Default uses Extended for both suites, including additional syntax. "
             "Exact compares HTML strings. HTML compares tokens, preserving text, nesting and attributes.", "",
             "| Suite / section | Examples | Chapter exact | Chapter HTML | Fixed exact | Fixed HTML | Default exact | Default HTML |",
             "|---|---:|---:|---:|---:|---:|---:|---:|"]
    for name in ("CommonMark", "GFM"):
        group = [c for c in cases if c["suite"] == name]
        sections = dict.fromkeys(c["section"] for c in group)
        for title in [None, *sections]:
            part = [c for c in group if not title or c["section"] == title]
            result = [sum(c[k] for c in part) for k in ("strict", "equivalent", "fixed_strict", "fixed_equivalent",
                                               "extended_strict", "extended_equivalent")]
            lines.append("| " + " | ".join(map(str, [title or "**" + name + "**", len(part), *result])) + " |")
            if title is None:
                print(lines[-1])
    lines.extend(["", "## Differences", ""])
    links = {"CommonMark": "https://spec.commonmark.org/0.31.2/", "GFM": "https://github.github.com/gfm/"}
    for c in cases:
        if c["strict"] and c["fixed_strict"]:
            continue
        suite, n = c["suite"], c["example"]
        def status(key):
            return "exact" if c[key + "strict"] else "equivalent" if c[key + "equivalent"] else "diff"
        lines.append(f"- [{suite} {n}]({links[suite]}#example-{n}) {c['section']} "
                     f"— chapter {status('')}, fixed {status('fixed_')}")
    lines.extend(["", "## Default (Extended) differences by section", ""])
    for name in ("CommonMark", "GFM"):
        group = [c for c in cases if c["suite"] == name and not c["extended_equivalent"]]
        for section in dict.fromkeys(c["section"] for c in group):
            numbers = [c["example"] for c in group if c["section"] == section]
            links_in_section = ", ".join(f"[{n}]({links[name]}#example-{n})" for n in numbers)
            lines.append(f"- {name} · {section} — {links_in_section}")
    (OUT / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    (OUT / "results.json").write_text(json.dumps(cases, ensure_ascii=False, indent=2), encoding="utf-8")
    if any(not c["equivalent"] for c in cases):
        raise SystemExit("Chapter conformance failures. See build/specs/results.json")
    if "--strict-fixed" in sys.argv and any(not c["fixed_equivalent"] for c in cases):
        raise SystemExit("Fixed mode differences. See build/specs/results.json")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    cases = list(suites())
    with (OUT / "input.tsv").open("w", encoding="utf-8", newline="\n") as f:
        for c in cases:
            src = base64.b64encode(c["markdown"].encode()).decode()
            print(c["suite"], c["example"], c["section"], src, sep="\t", file=f)
    if "--prepare" in sys.argv:
        return
    if "--report" not in sys.argv:
        wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
        subprocess.run([str(wrapper), ":shared:jvmTest", "-PmarkdownSpecs=true",
                        "--tests", "*SpecTest", *(a for a in sys.argv[1:] if a != "--strict-fixed")],
                       cwd=ROOT, check=True)
    rows = (OUT / "actual.tsv").read_text(encoding="utf-8").splitlines()
    if len(rows) != len(cases):
        raise ValueError("Incomplete results")
    for c, row in zip(cases, rows):
        suite, n, chapter, fixed, width, height, default, default_width, default_height = row.split("\t")
        if suite != c["suite"] or int(n) != c["example"]:
            raise ValueError("Mismatched example id")
        c["width"], c["height"] = int(width), int(height)
        c["extended_width"], c["extended_height"] = int(default_width), int(default_height)
        for prefix, data in (("", chapter), ("fixed_", fixed), ("extended_", default)):
            actual = base64.b64decode(data, validate=True).decode()
            c[prefix + "actual"] = actual
            exact = c[prefix + "strict"] = c["html"] == actual
            c[prefix + "equivalent"] = exact or normalize(c["html"]) == normalize(actual)
    report(cases)


if __name__ == "__main__":
    main()
