"""Policy/route tests use an in-memory stand-in for DynamoDB, not deployed AWS."""
import sys
import os
import time
import uuid
import types
import unittest
import json
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "backend"))
class FakeTable:
    def __init__(self): self.item={}; self.updates=[]
    def get_item(self,**kw): return {"Item":self.item.copy()}
    def update_item(self,**kw):
        self.updates.append(kw)
        e=kw["UpdateExpression"];v=kw["ExpressionAttributeValues"]
        if e.startswith("ADD pairFailures"):self.item["pairFailures"]=self.item.get("pairFailures",0)+1
        elif "SET #owner" in e:self.item["owner"]=v[":user"];self.item.pop("pairFailures",None)
        elif "SET #pending" in e:self.item["pending"]=v[":cmd"];self.item.pop("lastStatus",None)
        elif "SET lastSeen" in e:self.item["lastSeen"]=v[":now"]
        elif "REMOVE #pending" in e and self.item.get("pending",{}).get("id")==v[":id"]:
            self.item.pop("pending",None);self.item["lastStatus"]=v.get(":status",v.get(":error"))
table=FakeTable()
boto=types.ModuleType("boto3");boto.resource=lambda _:types.SimpleNamespace(Table=lambda _:table)
exceptions=types.ModuleType("botocore.exceptions");exceptions.ClientError=type("ClientError",(Exception,),{})
with patch.dict(sys.modules,{"boto3":boto,"botocore.exceptions":exceptions}),patch.dict(os.environ,{"STATE_TABLE":"dummy"}):
    import handler

class RelayTests(unittest.TestCase):
    def setUp(self):
        table.item={};table.updates=[]
        self.env=patch.dict(os.environ,{"SKILL_ID":"test-skill","DEVICE_TOKEN_HASH":handler.digest("token"),"PAIR_CODE_HASH":handler.digest("12345678")})
        self.env.start()
    def tearDown(self):self.env.stop()
    def ask(self,intent,slot="query",value="",user="owner",skill="test-skill"):
        return handler.alexa({"context":{"System":{"application":{"applicationId":skill},"user":{"userId":user}}},
            "request":{"type":"IntentRequest","intent":{"name":intent,"slots":{slot:{"value":value}}}}},None)
    def device(self,path="/poll",method="GET",token="token",body=""):
        return handler.device({"headers":{"authorization":"Bearer "+token},"rawPath":path,"requestContext":{"http":{"method":method}},"body":body},None)
    def test_unauthorized(self):
        self.assertEqual(self.device(token="wrong")["statusCode"],401)
        self.ask("OpenIntent",value="YouTube",skill="wrong");self.assertEqual(table.updates,[])
        self.ask("OpenIntent",value="YouTube");self.assertEqual(table.updates,[])
    def test_pair_and_dispatch(self):
        self.ask("PairIntent","code","00000000");self.assertEqual(table.item["pairFailures"],1)
        self.ask("PairIntent","code","12345678");self.assertEqual(table.item["owner"],"owner")
        self.device();self.ask("PlayIntent",value="Zé Felipe no YouTube")
        pending=table.item["pending"];self.assertEqual(pending["query"],"Zé Felipe")
        self.ask("OpenIntent",value="Internet",user="other");self.assertEqual(table.item["pending"],pending)
        poll=json.loads(self.device()["body"]);self.assertTrue(poll["paired"]);self.assertEqual(poll["command"]["id"],pending["id"])
        self.assertEqual(self.device("/ack","POST",body=json.dumps({"id":pending["id"],"status":"dispatched"}))["statusCode"],200)
        self.assertNotIn("pending",table.item)
    def test_expired_and_offline(self):
        table.item={"owner":"owner","lastSeen":0}
        self.ask("OpenIntent",value="Internet");self.assertNotIn("pending",table.item)
        table.item["pending"]={"id":str(uuid.uuid4()),"expiresAt":int(time.time())-1,"app":"tv","query":"Globo","action":"open"}
        self.assertIsNone(json.loads(self.device()["body"])["command"]);self.assertNotIn("pending",table.item)
    def test_pair_lock(self):
        for _ in range(5):self.ask("PairIntent","code","00000000")
        self.ask("PairIntent","code","12345678");self.assertNotIn("owner",table.item)
    def test_bad_ack(self):
        self.assertEqual(self.device("/ack","POST",body="{}")["statusCode"],400)
        self.assertEqual(self.device("/ack","POST",body='{"id":"bad","status":"dispatched"}')["statusCode"],400)
if __name__=="__main__":unittest.main()
