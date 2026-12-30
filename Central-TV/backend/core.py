"""Pure routing and protocol helpers for the private Central da TV skill."""
import re
import unicodedata

APPS = {
    "youtube": r"youtube|you tube|smart\s*tube",
    "internet": r"internet|navegador(?:\s+internet)?",
    "tv": r"tv|televis[aã]o|see\s*you",
}
ACTIONS = {"open", "play", "search", "tune"}
CHANNELS = {"globo", "rede globo", "sbt", "record", "rede record", "band", "bandeirantes", "rede tv", "redetv", "tv brasil"}

def norm(text):
    return " ".join(re.sub(r"[^a-z0-9]+", " ", "".join(
        c for c in unicodedata.normalize("NFD", text.lower()) if unicodedata.category(c) != "Mn"
    )).split())

def route(action, value):
    if action not in ACTIONS or not isinstance(value, str):
        return None
    q = value.strip().strip(" .!?")
    if len(q) > 240 or any(ord(c) < 32 for c in q):
        return None
    if not q:
        return None
    # Target suffix has priority over prefix. Preserve accents in the actual content query.
    target = None
    for app, pattern in APPS.items():
        match = re.search(r"\s+(?:no|na|pelo|pela|em)\s+(?:" + pattern + r")$", q, re.I)
        if match:
            target, q = app, q[:match.start()].strip()
            break
    if target is None:
        for app, pattern in APPS.items():
            match = re.match(r"^(?:(?:o|a)\s+)?(?:" + pattern + r")(?:\s*:\s*|\s+|$)", q, re.I)
            if match:
                target, q = app, q[match.end():].strip()
                break
    n = re.sub(r"^(?:o|a) ", "", norm(q))
    if target is None and (n in CHANNELS or n.startswith("canal ")):
        target = "tv"
    if target is None and re.fullmatch(r"(?:multicanais|multinacionais)(?: (?:hd|im|1|2))?", n):
        target = "internet"
    if target is None:
        return None
    if target in ("tv", "internet"):
        q = re.sub(r"^(?:o|a)\s+", "", q, flags=re.I).strip()
    if target == "internet":
        q = re.sub(r"^multinacionais\b", "Multicanais", q, flags=re.I)
    if target == "tv":
        q = re.sub(r"^canal\s+", "", q, flags=re.I)
    # Opening without content is permitted; other actions require a target query.
    if not q and action != "open":
        return None
    return {"app": target, "action": action, "query": q}
