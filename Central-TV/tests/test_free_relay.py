import base64
import io
import json
import sys
import tempfile
import unittest
from datetime import datetime, timezone, timedelta
from pathlib import Path
from unittest.mock import patch

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"free-relay"))
sys.path.insert(0,str(ROOT/"backend"))
from relay import Relay, digest
from server import application_factory
from security import certificate_path, validate_chain, verify_alexa
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa, padding
from cryptography.x509.oid import NameOID

SKILL="amzn1.ask.skill.aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
TOKEN="a"*32
PIN="12345678"
class FreeRelayTest(unittest.TestCase):
    def setUp(self):
        self.now=1800000000
        self.seq=0
        self.r=Relay(SKILL,digest(TOKEN),digest(PIN),clock=lambda:self.now)
    def event(self,name,value="",user="user1"):
        self.seq+=1
        return {"context":{"System":{"application":{"applicationId":SKILL},"user":{"userId":user}}},
                "request":{"type":"IntentRequest","requestId":str(self.seq),"timestamp":datetime.fromtimestamp(self.now,timezone.utc).isoformat(),
                           "intent":{"name":name,"slots":{"query":{"value":value},"code":{"value":value}}}}}
    def say(self,*a):return self.r.alexa(self.event(*a))["response"]["outputSpeech"]["text"]
    def test_pair_and_route(self):
        self.assertIn("vinculada",self.say("PairIntent",PIN))
        self.r.poll()
        self.assertIn("enviado",self.say("PlayIntent","Zé Felipe no YouTube"))
        c=self.r.poll()["command"]
        self.assertEqual((c["app"],c["action"],c["query"]),("youtube","play","Zé Felipe"))
        self.assertIn("Vincule",self.say("OpenIntent","Internet","user2"))
        self.r.ack({"id":c["id"],"status":"dispatched"})
        self.assertIsNone(self.r.poll()["command"])
        self.assertIn("entregue",self.say("StatusIntent"))
        self.say("OpenIntent","Multicanais na Internet")
        self.assertEqual(self.r.poll()["command"]["app"],"internet")
        self.say("TuneIntent","Globo na TV")
        self.assertEqual(self.r.poll()["command"]["app"],"tv")
        self.now+=46
        self.assertIsNone(self.r.poll()["command"])
    def test_lock_replay_and_owner_restart(self):
        e=self.event("PairIntent",PIN)
        self.r.alexa(e)
        with self.assertRaises(ValueError):self.r.alexa(e)
        stable=Relay(SKILL,digest(TOKEN),"",self.r.owner_hash,clock=lambda:self.now)
        self.assertIn("já está",stable.alexa(self.event("PairIntent","99999999"))["response"]["outputSpeech"]["text"])
        self.assertIn("indisponível",self.say("PairIntent",PIN,"user2"))
        e=self.event("OpenIntent","Internet")
        self.now+=151
        with self.assertRaises(ValueError):self.r.alexa(e)
    def test_pair_attempt_limit(self):
        for _ in range(5):self.say("PairIntent","00000000")
        self.assertIn("indisponível",self.say("PairIntent",PIN))
    def test_http_auth_and_signature_fail_closed(self):
        def bad_verify(headers,raw):raise ValueError("bad signature")
        app=application_factory(self.r,bad_verify)
        def call(method,path,body=None,auth=""):
            raw=json.dumps(body).encode() if body else b""
            status=[]
            out=app({"REQUEST_METHOD":method,"PATH_INFO":path,"CONTENT_LENGTH":str(len(raw)),
                 "wsgi.input":io.BytesIO(raw),"HTTP_AUTHORIZATION":auth},lambda s,h:status.append(s))
            return status[0],json.loads(b"".join(out))
        self.assertEqual(call("GET","/poll")[0],"401 Unauthorized")
        self.assertEqual(call("GET","/poll",auth="Bearer "+TOKEN)[1]["paired"],False)
        e=self.event("PairIntent",PIN)
        self.assertEqual(call("POST","/alexa",e)[0],"400 Bad Request")
        self.assertFalse(self.r.owner_hash)
        self.assertEqual(call("POST","/ack",{"id":"bad","status":"error"},"Bearer "+TOKEN)[0],"400 Bad Request")

class CertificateTest(unittest.TestCase):
    def test_paths(self):
        self.assertEqual(certificate_path("https://s3.amazonaws.com/echo.api/echo-api-cert.pem"),"/echo.api/echo-api-cert.pem")
        for url in ["https://s3.amazonaws.com.evil.test/echo.api/a.pem","https://s3.amazonaws.com/echo.api/../other/a.pem","https://s3.amazonaws.com/echo.api/%2e%2e/a.pem","https://s3.amazonaws.com/echo.api/a.pem?x=1","http://s3.amazonaws.com/echo.api/a.pem"]:
            with self.assertRaises(ValueError):certificate_path(url)
    def test_real_crypto_with_test_ca(self):
        now=datetime.now(timezone.utc)
        root_key=rsa.generate_private_key(public_exponent=65537,key_size=2048)
        name=x509.Name([x509.NameAttribute(NameOID.COMMON_NAME,"Test root")])
        def builder(subject,issuer,key):
            return (x509.CertificateBuilder().subject_name(subject).issuer_name(issuer).public_key(key.public_key())
                    .serial_number(x509.random_serial_number()).not_valid_before(now-timedelta(days=1)).not_valid_after(now+timedelta(days=1)))
        root=builder(name,name,root_key).add_extension(x509.BasicConstraints(ca=True,path_length=1),True).sign(root_key,hashes.SHA256())
        leaf_key=rsa.generate_private_key(public_exponent=65537,key_size=2048)
        def sign_leaf(san):
            return (builder(x509.Name([x509.NameAttribute(NameOID.COMMON_NAME,san)]),name,leaf_key)
                    .add_extension(x509.BasicConstraints(ca=False,path_length=None),True)
                    .add_extension(x509.SubjectAlternativeName([x509.DNSName(san)]),False).sign(root_key,hashes.SHA256()))
        leaf=sign_leaf("echo-api.amazon.com")
        pem=lambda cert:cert.public_bytes(serialization.Encoding.PEM)
        with tempfile.TemporaryDirectory() as tmp:
            trust=Path(tmp)/"root.pem";trust.write_bytes(pem(root))
            validated=validate_chain(pem(leaf)+pem(root),str(trust))
            self.assertEqual(validated.serial_number,leaf.serial_number)
            with self.assertRaises(ValueError):validate_chain(pem(leaf)+pem(root))
            with self.assertRaises(ValueError):validate_chain(pem(sign_leaf("other.example"))+pem(root),str(trust))
            raw=b'{"test":true}'
            sig=base64.b64encode(leaf_key.sign(raw,padding.PKCS1v15(),hashes.SHA256())).decode()
            headers={"Signature-256":sig,"SignatureCertChainUrl":"https://s3.amazonaws.com/echo.api/a.pem"}
            with patch("security.cached_certificate",return_value=validated):
                verify_alexa(headers,raw)
                with self.assertRaises(Exception):verify_alexa(headers,b'{"test":false}')
                with self.assertRaises(ValueError):verify_alexa({"SignatureCertChainUrl":headers["SignatureCertChainUrl"]},raw)
