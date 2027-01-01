# Markdown conformance

Compose measured 1329 examples at 320 dp. Pixel capture succeeded for 1318 non-empty viewports. 11 measured zero height.

Default Extended mode measured all 1329 examples again. Pixel capture succeeded for 1318 non-empty viewports. 11 measured zero height. These are layout checks, not pixel comparisons.

Chapter uses the base dialect outside extension sections. Fixed uses all GFM extensions throughout the GFM suite. Default uses Extended for both suites, including additional syntax. Exact compares HTML strings. HTML compares tokens, preserving text, nesting and attributes.

| Suite / section | Examples | Chapter exact | Chapter HTML | Fixed exact | Fixed HTML | Default exact | Default HTML |
|---|---:|---:|---:|---:|---:|---:|---:|
| **CommonMark** | 652 | 652 | 652 | 652 | 652 | 643 | 643 |
| Tabs | 11 | 11 | 11 | 11 | 11 | 11 | 11 |
| Backslash escapes | 13 | 13 | 13 | 13 | 13 | 13 | 13 |
| Entity and numeric character references | 17 | 17 | 17 | 17 | 17 | 17 | 17 |
| Precedence | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Thematic breaks | 19 | 19 | 19 | 19 | 19 | 19 | 19 |
| ATX headings | 18 | 18 | 18 | 18 | 18 | 18 | 18 |
| Setext headings | 27 | 27 | 27 | 27 | 27 | 27 | 27 |
| Indented code blocks | 12 | 12 | 12 | 12 | 12 | 12 | 12 |
| Fenced code blocks | 29 | 29 | 29 | 29 | 29 | 29 | 29 |
| HTML blocks | 44 | 44 | 44 | 44 | 44 | 38 | 38 |
| Link reference definitions | 27 | 27 | 27 | 27 | 27 | 27 | 27 |
| Paragraphs | 8 | 8 | 8 | 8 | 8 | 8 | 8 |
| Blank lines | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Block quotes | 25 | 25 | 25 | 25 | 25 | 25 | 25 |
| List items | 48 | 48 | 48 | 48 | 48 | 48 | 48 |
| Lists | 26 | 26 | 26 | 26 | 26 | 26 | 26 |
| Inlines | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Code spans | 22 | 22 | 22 | 22 | 22 | 22 | 22 |
| Emphasis and strong emphasis | 132 | 132 | 132 | 132 | 132 | 132 | 132 |
| Links | 90 | 90 | 90 | 90 | 90 | 90 | 90 |
| Images | 22 | 22 | 22 | 22 | 22 | 22 | 22 |
| Autolinks | 19 | 19 | 19 | 19 | 19 | 16 | 16 |
| Raw HTML | 20 | 20 | 20 | 20 | 20 | 20 | 20 |
| Hard line breaks | 15 | 15 | 15 | 15 | 15 | 15 | 15 |
| Soft line breaks | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| Textual content | 3 | 3 | 3 | 3 | 3 | 3 | 3 |
| **GFM** | 677 | 675 | 677 | 667 | 669 | 665 | 667 |
| Tabs | 11 | 11 | 11 | 11 | 11 | 11 | 11 |
| Precedence | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Thematic breaks | 19 | 19 | 19 | 19 | 19 | 19 | 19 |
| ATX headings | 18 | 18 | 18 | 18 | 18 | 18 | 18 |
| Setext headings | 27 | 27 | 27 | 27 | 27 | 27 | 27 |
| Indented code blocks | 12 | 12 | 12 | 12 | 12 | 12 | 12 |
| Fenced code blocks | 29 | 29 | 29 | 29 | 29 | 29 | 29 |
| HTML blocks | 43 | 43 | 43 | 38 | 38 | 38 | 38 |
| Link reference definitions | 28 | 28 | 28 | 28 | 28 | 28 | 28 |
| Paragraphs | 8 | 8 | 8 | 8 | 8 | 8 | 8 |
| Blank lines | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Tables (extension) | 8 | 8 | 8 | 8 | 8 | 8 | 8 |
| Block quotes | 25 | 25 | 25 | 25 | 25 | 25 | 25 |
| List items | 48 | 48 | 48 | 48 | 48 | 48 | 48 |
| Task list items (extension) | 2 | 0 | 2 | 0 | 2 | 0 | 2 |
| Lists | 26 | 26 | 26 | 26 | 26 | 26 | 26 |
| Inlines | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Backslash escapes | 13 | 13 | 13 | 13 | 13 | 13 | 13 |
| Entity and numeric character references | 17 | 17 | 17 | 17 | 17 | 17 | 17 |
| Code spans | 22 | 22 | 22 | 22 | 22 | 22 | 22 |
| Emphasis and strong emphasis | 131 | 131 | 131 | 131 | 131 | 131 | 131 |
| Strikethrough (extension) | 3 | 3 | 3 | 3 | 3 | 3 | 3 |
| Links | 87 | 87 | 87 | 87 | 87 | 87 | 87 |
| Images | 22 | 22 | 22 | 22 | 22 | 22 | 22 |
| Autolinks | 19 | 19 | 19 | 16 | 16 | 16 | 16 |
| Autolinks (extension) | 14 | 14 | 14 | 14 | 14 | 14 | 14 |
| Raw HTML | 21 | 21 | 21 | 21 | 21 | 19 | 19 |
| Disallowed Raw HTML (extension) | 1 | 1 | 1 | 1 | 1 | 1 | 1 |
| Hard line breaks | 15 | 15 | 15 | 15 | 15 | 15 | 15 |
| Soft line breaks | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| Textual content | 3 | 3 | 3 | 3 | 3 | 3 | 3 |

## Differences

- [GFM 140](https://github.github.com/gfm/#example-140) HTML blocks — chapter exact, fixed diff
- [GFM 141](https://github.github.com/gfm/#example-141) HTML blocks — chapter exact, fixed diff
- [GFM 142](https://github.github.com/gfm/#example-142) HTML blocks — chapter exact, fixed diff
- [GFM 145](https://github.github.com/gfm/#example-145) HTML blocks — chapter exact, fixed diff
- [GFM 147](https://github.github.com/gfm/#example-147) HTML blocks — chapter exact, fixed diff
- [GFM 279](https://github.github.com/gfm/#example-279) Task list items (extension) — chapter equivalent, fixed equivalent
- [GFM 280](https://github.github.com/gfm/#example-280) Task list items (extension) — chapter equivalent, fixed equivalent
- [GFM 617](https://github.github.com/gfm/#example-617) Autolinks — chapter exact, fixed diff
- [GFM 620](https://github.github.com/gfm/#example-620) Autolinks — chapter exact, fixed diff
- [GFM 621](https://github.github.com/gfm/#example-621) Autolinks — chapter exact, fixed diff

## Default (Extended) differences by section

- CommonMark · HTML blocks — [170](https://spec.commonmark.org/0.31.2/#example-170), [171](https://spec.commonmark.org/0.31.2/#example-171), [172](https://spec.commonmark.org/0.31.2/#example-172), [173](https://spec.commonmark.org/0.31.2/#example-173), [176](https://spec.commonmark.org/0.31.2/#example-176), [178](https://spec.commonmark.org/0.31.2/#example-178)
- CommonMark · Autolinks — [608](https://spec.commonmark.org/0.31.2/#example-608), [611](https://spec.commonmark.org/0.31.2/#example-611), [612](https://spec.commonmark.org/0.31.2/#example-612)
- GFM · HTML blocks — [140](https://github.github.com/gfm/#example-140), [141](https://github.github.com/gfm/#example-141), [142](https://github.github.com/gfm/#example-142), [145](https://github.github.com/gfm/#example-145), [147](https://github.github.com/gfm/#example-147)
- GFM · Autolinks — [617](https://github.github.com/gfm/#example-617), [620](https://github.github.com/gfm/#example-620), [621](https://github.github.com/gfm/#example-621)
- GFM · Raw HTML — [649](https://github.github.com/gfm/#example-649), [650](https://github.github.com/gfm/#example-650)
