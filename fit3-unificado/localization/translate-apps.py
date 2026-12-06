import json
from pathlib import Path
import re
from sys import argv

dictionary = json.loads(Path(argv[1]).read_text(encoding="utf-8"))
activity = Path(argv[2])
source = activity.read_text(encoding="utf-8")
seen = set()

def translate(match):
    value = json.loads(match[2])
    if value not in dictionary:
        return match[0]
    seen.add(value)
    return match[1] + json.dumps(dictionary[value], ensure_ascii=True)

source = re.sub(r'^(\s*const-string(?:/jumbo)? [^,]+, )("(?:[^"\\]|\\.)*")',
                translate, source, flags=re.MULTILINE)
if missing := dictionary.keys() - seen:
    raise SystemExit(f"Translations do not match the original app: {sorted(missing)}")
activity.write_text(source, encoding="utf-8")
