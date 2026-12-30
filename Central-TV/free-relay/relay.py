"""Single private-device relay. No persistent database or billable API."""
import hashlib
import hmac
import re
import threading
import time
import uuid
from datetime import datetime

from core import route

ACTIONS = {"OpenIntent":"open", "PlayIntent":"play", "SearchIntent":"search", "TuneIntent":"tune"}
STATUSES = {"dispatched","needs_permission","not_installed","error"}
def digest(value):
    return hashlib.sha256(value.encode("utf-8")).hexdigest()

def speech(text, end=True):
    return {"version":"1.0","response":{
        "outputSpeech":{"type":"PlainText","text":text},"shouldEndSession":end,
        **({"reprompt":{"outputSpeech":{"type":"PlainText","text":"Diga abra, toque, pesquise ou sintonize, e o destino."}}} if not end else {})
    }}

class Relay:
    def __init__(self, skill_id, token_hash, pair_hash, owner_hash="", clock=time.time, on_pair=lambda _:None):
        if not re.fullmatch(r"amzn1\.ask\.skill\.[a-f0-9-]{36}", skill_id):
            raise ValueError("invalid SKILL_ID")
        if not re.fullmatch(r"[a-f0-9]{64}", token_hash):
            raise ValueError("invalid DEVICE_TOKEN_HASH")
        if owner_hash:
            if not re.fullmatch(r"[a-f0-9]{64}", owner_hash):
                raise ValueError("invalid ALEXA_OWNER_HASH")
        elif not re.fullmatch(r"[a-f0-9]{64}", pair_hash):
            raise ValueError("invalid PAIR_CODE_HASH")
        self.skill_id, self.token_hash, self.pair_hash = skill_id, token_hash, pair_hash
        self.owner_hash, self.clock, self.on_pair = owner_hash, clock, on_pair
        self.lock = threading.RLock()
        self.pair_failures = 0
        self.last_seen = 0
        self.last_status = ""
        self.pending = None
        self.replays = {}

    def authorized(self, auth):
        return bool(isinstance(auth,str) and auth.startswith("Bearer ") and len(auth)<=150
                    and hmac.compare_digest(digest(auth[7:]), self.token_hash))

    def expire(self, now):
        if self.pending and self.pending["expiresAt"] <= now:
            self.pending = None
            self.last_status = "error"

    def poll(self):
        with self.lock:
            now = int(self.clock())
            self.last_seen = now
            self.expire(now)
            return {"paired": bool(self.owner_hash), "command":self.pending.copy() if self.owner_hash and self.pending else None}

    def ack(self, data):
        if not isinstance(data,dict) or data.get("status") not in tuple(STATUSES):
            raise ValueError("invalid acknowledgment")
        if not isinstance(data.get("id"),str) or str(uuid.UUID(data["id"])) != data["id"]:
            raise ValueError("invalid acknowledgment")
        with self.lock:
            self.expire(int(self.clock()))
            if self.pending and self.pending["id"] == data["id"]:
                self.last_status = data["status"]
                self.pending = None
        return {"ok":True}

    def alexa(self, event):
        # Caller must verify the signature over raw bytes before invoking this.
        system = event.get("context", {}).get("System", {})
        session = event.get("session", {})
        request = event.get("request", {})
        app_id = system.get("application", {}).get("applicationId") or session.get("application", {}).get("applicationId")
        user = system.get("user", {}).get("userId") or session.get("user", {}).get("userId")
        if app_id != self.skill_id or not isinstance(user,str) or not user or len(user)>1024:
            raise ValueError("wrong skill or identity")
        timestamp = datetime.fromisoformat(request["timestamp"].replace("Z","+00:00"))
        if timestamp.tzinfo is None or abs(self.clock()-timestamp.timestamp()) > 150:
            raise ValueError("stale request")
        request_id = request.get("requestId")
        if not isinstance(request_id,str) or not 1<=len(request_id)<=512:
            raise ValueError("invalid request id")
        with self.lock:
            now = int(self.clock())
            self.replays = {k:v for k,v in self.replays.items() if now-v < 301}
            if request_id in self.replays or len(self.replays)>=1024:
                raise ValueError("duplicate or excessive requests")
            self.replays[request_id] = now
            self.expire(now)
            return self._command(user, request, now)

    def _command(self, user, request, now):
        if request.get("type") == "SessionEndedRequest":
            return {"version":"1.0","response":{}}
        name = request.get("intent", {}).get("name", "")
        if name in ("AMAZON.CancelIntent","AMAZON.StopIntent"):
            return speech("Até mais.")
        slots = request.get("intent", {}).get("slots", {})
        owner = digest(user)
        if name == "PairIntent":
            if self.owner_hash == owner:
                return speech("A Central da TV já está vinculada.")
            if self.owner_hash or self.pair_failures>=5:
                return speech("Vinculação indisponível. Revise a configuração da central.")
            pin = str(slots.get("code", {}).get("value","")).replace(" ","")
            if not re.fullmatch(r"[0-9]{8}",pin) or not hmac.compare_digest(digest(pin),self.pair_hash):
                self.pair_failures+=1
                return speech("Código incorreto.")
            self.owner_hash=owner
            self.pair_hash=""
            self.on_pair(owner)
            return speech("Central da TV vinculada. Agora você pode enviar comandos.")
        if self.owner_hash != owner:
            return speech("Vincule a Central da TV com o código de configuração.")
        if request.get("type")=="LaunchRequest" or name=="AMAZON.HelpIntent":
            return speech("Diga o que deseja abrir, tocar, pesquisar ou sintonizar no YouTube, na Internet ou na TV.",False)
        if name=="StatusIntent":
            if now-self.last_seen>90:
                return speech("O Fire Stick não está conectado à Central.")
            return speech({"dispatched":"O último comando foi entregue ao aplicativo.",
                           "needs_permission":"O Fire Stick precisa de permissão para abrir aplicativos.",
                           "not_installed":"O aplicativo solicitado não está instalado ou não é compatível.",
                           "error":"O último comando não pôde ser encaminhado."}.get(self.last_status,"O Fire Stick está conectado."))
        target=route(ACTIONS.get(name),slots.get("query",{}).get("value",""))
        if target is None:
            return speech("Não entendi o destino. Informe YouTube, Internet ou TV.",False)
        if now-self.last_seen>90:
            return speech("Abra a Central da TV no Fire Stick e ligue a conexão primeiro.")
        self.pending={**target,"id":str(uuid.uuid4()),"expiresAt":now+45}
        self.last_status=""
        return speech("Comando enviado à Central da TV.")
