"""Separate Alexa and device Lambda entry points. No public Alexa envelope endpoint."""
import boto3
import hashlib
import hmac
import json
import os
import time
import uuid
from botocore.exceptions import ClientError
from core import route

table = boto3.resource("dynamodb").Table(os.environ["STATE_TABLE"])
KEY = {"pk": "central"}
ACTIONS = {"OpenIntent": "open", "PlayIntent": "play", "SearchIntent": "search", "TuneIntent": "tune"}
MAX_PAIR_FAILURES = 5

def state():
    return table.get_item(Key=KEY, ConsistentRead=True).get("Item", {})

def conditional(error):
    return error.response["Error"]["Code"] == "ConditionalCheckFailedException"

def digest(value):
    return hashlib.sha256(value.encode("utf-8")).hexdigest()

def speech(text, end=True):
    return {"version": "1.0", "response": {
        "outputSpeech": {"type": "PlainText", "text": text},
        "shouldEndSession": end,
        **({"reprompt": {"outputSpeech": {"type":"PlainText","text":"Diga abra, toque, pesquise ou sintonize, e o destino."}}} if not end else {})
    }}

def alexa(event, _context):
    system = event.get("context", {}).get("System", {})
    session = event.get("session", {})
    request = event.get("request", {})
    app_id = system.get("application", {}).get("applicationId") or session.get("application", {}).get("applicationId")
    user = system.get("user", {}).get("userId") or session.get("user", {}).get("userId")
    if app_id != os.environ["SKILL_ID"] or not isinstance(user, str) or not user:
        return speech("Solicitação não autorizada.")
    if request.get("type") == "SessionEndedRequest":
        return {"version":"1.0","response":{}}
    current = state()
    name = request.get("intent", {}).get("name", "")
    if name in ("AMAZON.CancelIntent", "AMAZON.StopIntent"):
        return speech("Até mais.")
    slots = request.get("intent", {}).get("slots", {})
    if name == "PairIntent":
        if current.get("owner") == user:
            return speech("A Central da TV já está vinculada.")
        if current.get("owner") or int(current.get("pairFailures", 0)) >= MAX_PAIR_FAILURES:
            return speech("Vinculação indisponível. Revise a configuração da central.")
        pin = str(slots.get("code", {}).get("value", "")).replace(" ", "")
        if len(pin) != 8 or not pin.isascii() or not pin.isdigit() or not hmac.compare_digest(digest(pin), os.environ["PAIR_CODE_HASH"]):
            try:
                table.update_item(Key=KEY, UpdateExpression="ADD pairFailures :one",
                                  ConditionExpression="attribute_not_exists(#owner) AND (attribute_not_exists(pairFailures) OR pairFailures < :max)",
                                  ExpressionAttributeNames={"#owner":"owner"}, ExpressionAttributeValues={":one":1,":max":MAX_PAIR_FAILURES})
            except ClientError as e:
                if not conditional(e): raise
            return speech("Código incorreto.")
        try:
            table.update_item(Key=KEY, UpdateExpression="SET #owner = :user REMOVE pairFailures",
                              ConditionExpression="attribute_not_exists(#owner) AND (attribute_not_exists(pairFailures) OR pairFailures < :max)",
                              ExpressionAttributeNames={"#owner":"owner"}, ExpressionAttributeValues={":user":user,":max":MAX_PAIR_FAILURES})
        except ClientError as e:
            if not conditional(e): raise
            return speech("Não foi possível vincular a central.")
        return speech("Central da TV vinculada. Agora você pode enviar comandos.")
    if current.get("owner") != user:
        return speech("Vincule a Central da TV com o código de configuração.")
    if request.get("type") == "LaunchRequest" or name == "AMAZON.HelpIntent":
        return speech("Diga o que deseja abrir, tocar, pesquisar ou sintonizar no YouTube, na Internet ou na TV.", False)
    if name == "StatusIntent":
        seen = int(current.get("lastSeen", 0))
        if time.time() - seen > 90:
            return speech("O Fire Stick não está conectado à Central.")
        status = current.get("lastStatus", "")
        return speech({"dispatched":"O último comando foi entregue ao aplicativo.",
                       "needs_permission":"O Fire Stick precisa de permissão para abrir aplicativos.",
                       "not_installed":"O aplicativo solicitado não está instalado ou não é compatível.",
                       "error":"O último comando não pôde ser encaminhado."}.get(status,"O Fire Stick está conectado."))
    action = ACTIONS.get(name)
    if not action:
        return speech("Não entendi. Diga o destino: YouTube, Internet ou TV.", False)
    target = route(action, slots.get("query", {}).get("value", ""))
    if target is None:
        return speech("Não entendi o destino. Informe YouTube, Internet ou TV.", False)
    now = int(time.time())
    if now - int(current.get("lastSeen", 0)) > 90:
        return speech("Abra a Central da TV no Fire Stick e ligue a conexão primeiro.")
    command = {**target, "id": str(uuid.uuid4()), "expiresAt": now + 45}
    # Only the paired Alexa identity can enqueue. Latest command supersedes a pending one.
    table.update_item(Key=KEY, UpdateExpression="SET #pending = :cmd REMOVE lastStatus",
                      ConditionExpression="#owner = :user", ExpressionAttributeNames={"#owner":"owner","#pending":"pending"},
                      ExpressionAttributeValues={":cmd":command, ":user":user})
    return speech("Comando enviado à Central da TV.")

def response(code, payload):
    return {"statusCode":code,"headers":{"content-type":"application/json","cache-control":"no-store"},"body":json.dumps(payload, ensure_ascii=False)}

def device(event, _context):
    headers = {str(k).lower(): str(v) for k,v in (event.get("headers") or {}).items()}
    auth = headers.get("authorization", "")
    if not auth.startswith("Bearer ") or len(auth) > 150 or not hmac.compare_digest(digest(auth[7:]), os.environ["DEVICE_TOKEN_HASH"]):
        return response(401,{"error":"unauthorized"})
    method = event.get("requestContext", {}).get("http", {}).get("method")
    path = event.get("rawPath")
    now = int(time.time())
    if method == "GET" and path == "/poll":
        current = state()
        # Heartbeat write at most once per 30 seconds; no audio or raw utterance is retained.
        if now - int(current.get("lastSeen", 0)) >= 30:
            try:
                table.update_item(Key=KEY, UpdateExpression="SET lastSeen = :now",
                                  ConditionExpression="attribute_not_exists(lastSeen) OR lastSeen < :old",
                                  ExpressionAttributeValues={":now":now,":old":now-29})
            except ClientError as e:
                if not conditional(e): raise
        pending = current.get("pending")
        cmd = None
        if pending and int(pending.get("expiresAt", 0)) <= now:
            try:
                table.update_item(Key=KEY, UpdateExpression="SET lastStatus = :error REMOVE #pending",
                                  ConditionExpression="#pending.#id = :id",
                                  ExpressionAttributeNames={"#pending":"pending","#id":"id"},
                                  ExpressionAttributeValues={":error":"error",":id":pending["id"]})
            except ClientError as e:
                if not conditional(e): raise
        elif current.get("owner") and pending:
            cmd = {k:pending[k] for k in ("app","action","query","id")}
            cmd["expiresAt"] = int(pending["expiresAt"])
        return response(200, {"paired":bool(current.get("owner")), "command":cmd})
    if method == "POST" and path == "/ack":
        try:
            raw = event.get("body") or ""
            if event.get("isBase64Encoded") or len(raw) > 1024:
                return response(400, {"error":"bad payload"})
            data = json.loads(raw)
            if not isinstance(data, dict) or str(uuid.UUID(data["id"])) != data["id"] or data["status"] not in ("dispatched","needs_permission","not_installed","error"):
                return response(400, {"error":"bad payload"})
        except (ValueError, TypeError, KeyError, AttributeError):
            return response(400,{"error":"bad payload"})
        try:
            table.update_item(Key=KEY, UpdateExpression="SET lastStatus = :status, lastAck = :now REMOVE #pending",
                              ConditionExpression="#pending.#id = :id", ExpressionAttributeNames={"#pending":"pending","#id":"id"}, ExpressionAttributeValues={":status":data["status"],":now":now,":id":data["id"]})
        except ClientError as e:
            if not conditional(e): raise
        return response(200, {"ok":True})
    return response(404, {"error":"not found"})
