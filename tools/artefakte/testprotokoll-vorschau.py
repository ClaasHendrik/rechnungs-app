"""Builds the read-only „Kontor Testprotokoll“ artifact (Claas's claude.ai library) from the test site.
Usage: python3 tools/testprotokoll/build.py <tmp> --full && git checkout tools/testprotokoll/hochgeladen.json
       python3 tools/artefakte/testprotokoll-vorschau.py <tmp>/testing
Then publish index.html, faelle.json and img/*.jpg, img/phone/*.jpg to artifact ada6066b-87a9-403a-866c-1f772ee3a8e1
(at most 256 files per publish_files call: send img/phone in a second call). Delete api.php first; it is not needed."""
import json, os, sys
d = sys.argv[1]
p = os.path.join(d, 'index.html'); s = open(p, encoding='utf-8').read()
start = s.index('async function api(a, body) {'); end = s.index('\n}\n', start) + 3
stub = '''/* Artifact preview: no server here. Entries live only in this browser tab and are not sent anywhere. */
async function api(a, body) {
  if (a === "load") return {role: "tester", name: "Vorschau", tester: "Vorschau", log: []};
  if (a === "save") return {entry: {...body, t: undefined, at: new Date().toISOString()}};
  return {};
}
'''
s = s[:start] + stub + s[end:]
s = s.replace('if (!code) return center("Bitte verwenden Sie Ihren persönlichen Link.");', '')
s = s.replace('<title>Kontor Testprotokoll</title>', '<title>Kontor Testprotokoll</title>\n<meta name="claude:search" content="Read-only preview of the Kontor test protocol: the test cases per app with steps and screenshots, as testers see them. Pick an app and a case on the left and read what to check. Entries made here are not stored; testers use their personal link on the real site.">', 1)
build = json.load(open(os.path.join(d, 'faelle.json'), encoding='utf-8'))['build']
s = s.replace('<body>', f'<body>\n<p style="margin:0;padding:8px 16px;background:#fbefd6;color:#1f1d1a;font:14px/1.4 system-ui,sans-serif">Vorschau (Build {build}): Einträge werden hier nicht gespeichert. Tester nutzen ihren persönlichen Link.</p>', 1)
open(p, 'w', encoding='utf-8').write(s)
if os.path.exists(os.path.join(d, 'api.php')): os.remove(os.path.join(d, 'api.php'))
print('ok', build)
