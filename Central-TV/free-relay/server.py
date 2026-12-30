"""WSGI app; Gunicorn must run exactly one worker for this in-memory relay."""
import json
import os
import sys
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parent.parent / "backend"))
from relay import Relay
from security import verify_alexa

def application_factory(relay, verify=verify_alexa):
    def application(environ, start_response):
        def respond(status, data):
            body=json.dumps(data,ensure_ascii=False,separators=(",",":")).encode("utf-8")
            start_response(status,[("Content-Type","application/json; charset=utf-8"),
                                   ("Content-Length",str(len(body))),("Cache-Control","no-store")])
            return [body]
        method,path = environ.get("REQUEST_METHOD"),environ.get("PATH_INFO")
        if method=="GET" and path=="/":
            return respond("200 OK",{"service":"Central da TV"})
        if path not in ("/alexa","/poll","/ack"):
            return respond("404 Not Found",{"error":"not found"})
        if path!="/alexa" and not relay.authorized(environ.get("HTTP_AUTHORIZATION","")):
            return respond("401 Unauthorized",{"error":"unauthorized"})
        if method=="GET" and path=="/poll":
            return respond("200 OK",relay.poll())
        if method!="POST" or path=="/poll":
            return respond("405 Method Not Allowed",{"error":"method not allowed"})
        try:
            length=int(environ.get("CONTENT_LENGTH") or 0)
            if not 1<=length<=(65536 if path=="/alexa" else 1024):
                raise ValueError("invalid body length")
            raw=environ["wsgi.input"].read(length)
            if len(raw)!=length:
                raise ValueError("incomplete body")
            if path=="/alexa":
                # Reject invalid signatures before passing any envelope to relay.
                verify({"SignatureCertChainUrl":environ.get("HTTP_SIGNATURECERTCHAINURL"),
                        "Signature-256":environ.get("HTTP_SIGNATURE_256")},raw)
            data=json.loads(raw)
            if not isinstance(data,dict):
                raise ValueError("invalid JSON object")
            result=relay.alexa(data) if path=="/alexa" else relay.ack(data)
            return respond("200 OK",result)
        except Exception:
            # No raw request, voice query, token or certificate URL in logs.
            return respond("400 Bad Request",{"error":"invalid request"})
    return application

def create_app():
    relay=Relay(os.environ["SKILL_ID"],os.environ["DEVICE_TOKEN_HASH"],os.environ.get("PAIR_CODE_HASH",""),
                os.environ.get("ALEXA_OWNER_HASH",""),
                on_pair=lambda owner:print("Vinculação concluída; configure ALEXA_OWNER_HASH="+owner,flush=True))
    return application_factory(relay)
