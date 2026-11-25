"""Build Dias Fofos: inline art.js into the page.
   dist/index.html  -> standalone file (open in any browser, or host on GitHub Pages)
   argv[1] (optional) -> artifact body (no doctype; the claude.ai viewer adds the skeleton)"""
import pathlib, sys
here = pathlib.Path(__file__).parent
art = (here / 'art.js').read_text()
assert '</script' not in art
body = (here / 'app.src.html').read_text().replace('/*ART*/', art)
head = ('<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">'
        '<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">'
        '<style>:root{padding-top:env(safe-area-inset-top,0px);padding-bottom:env(safe-area-inset-bottom,0px);box-sizing:border-box;height:100%}</style>'
        '</head><body>')
(here / 'index.html').write_text(head + body + '</body></html>')
if len(sys.argv) > 1:
    pathlib.Path(sys.argv[1]).write_text(body)
print('ok', len(body))
