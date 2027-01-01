"""Optional independent GFM comparison. Run scripts/specs.py first."""
import json
from importlib.metadata import version

from cmarkgfm import cmark
from specs import OUT, normalize

EXTENSIONS = ["table", "autolink", "tagfilter", "strikethrough", "tasklist"]


def main():
    data = json.loads((OUT / "results.json").read_text(encoding="utf-8"))
    cases = [item for item in data if item["suite"] == "GFM"]
    if len(cases) != 677:
        raise ValueError("Run scripts/specs.py to prepare the full GFM results")
    differences = []
    shared = []
    for item in cases:
        # Preserve raw HTML for the comparison. This string never goes to a browser.
        reference = cmark.markdown_to_html_with_extensions(
            item["markdown"], options=cmark.Options.CMARK_OPT_UNSAFE, extensions=EXTENSIONS
        )
        actual = item["fixed_actual"]
        if actual != reference and normalize(actual) != normalize(reference):
            differences.append(item["example"])
        elif not item["fixed_equivalent"]:
            shared.append(item["example"])
    result = {
        "cmarkgfm": version("cmarkgfm"), "extensions": EXTENSIONS,
        "cases": len(cases), "same": len(cases) - len(differences),
        "different_from_cmark": differences, "same_as_cmark_but_different_from_spec": shared,
    }
    serialized = json.dumps(result, indent=2)
    (OUT / "reference.json").write_text(serialized + "\n", encoding="utf-8")
    print(serialized)


if __name__ == "__main__":
    main()
