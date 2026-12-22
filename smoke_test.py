"""HTTP smoke test. Set APP_URL to target a running fresh instance."""
import json
import os
import time
from urllib.request import Request, urlopen
from urllib.error import HTTPError

BASE = os.environ.get("APP_URL", "http://127.0.0.1:18080").rstrip("/")

def get(path, method="GET", data=None):
    request = Request(BASE + path, method=method, data=data)
    if data is not None:
        request.add_header("Content-Type", "application/x-www-form-urlencoded")
    try:
        with urlopen(request, timeout=5) as res:
            return res.status, json.load(res)
    except HTTPError as err:
        return err.code, json.load(err)

for attempt in range(60):
    try:
        if get("/health") == (200, {"status": "ok"}):
            break
    except (OSError, ValueError):
        pass
    time.sleep(1)
else:
    raise RuntimeError("Service did not become healthy")

assert get('/incidents') == (200, [])
code, item = get('/incidents', 'POST', b'title=CI+incident&severity=HIGH')
assert code == 201 and item['status'] == 'OPEN'
path = '/incidents/' + str(item['id'])
assert get(path)[1]['severity'] == 'HIGH'
assert get(path, 'PATCH', b'status=RESOLVED')[1]['status'] == 'RESOLVED'
assert len(get('/incidents')[1]) == 1
assert get('/incidents', 'POST', b'title=')[0] == 400
assert get(path, 'PATCH', b'status=INVALID')[0] == 400
assert get('/incidents/999999')[0] == 404
print("All HTTP smoke checks passed")
