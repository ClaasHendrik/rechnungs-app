import json, sys, time, urllib.request
out = sys.argv[1]
jobs = [("de","FederalStates",[f"{i:02d}" for i in range(1,17)]),
        ("at","FederalProvinces",[str(i) for i in range(1,10)]),
        ("ch","Cantons",[str(i) for i in range(1,27)])]
res = {}
for cc, kind, keys in jobs:
    rows = []
    for k in keys:
        page = 1
        while True:
            url = f"https://openplzapi.org/{cc}/{kind}/{k}/Localities?page={page}&pageSize=50"
            for attempt in range(5):
                try:
                    with urllib.request.urlopen(url, timeout=40) as r:
                        total = int(r.headers.get("x-total-pages", "1")); data = json.load(r); break
                except Exception as e:
                    print("retry", url, e, file=sys.stderr); time.sleep(3*(attempt+1))
            else: raise SystemExit("failed " + url)
            rows += data
            if page >= total: break
            page += 1; time.sleep(0.15)
    res[cc] = rows
    print(cc, len(rows), file=sys.stderr)
json.dump(res, open(out, "w"), ensure_ascii=False)
