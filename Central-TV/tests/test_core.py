import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "backend"))
from core import route
import unittest

class Routing(unittest.TestCase):
    def check(self, action, phrase, app, query):
        self.assertEqual(route(action, phrase), {"app":app,"action":action,"query":query})
    def test_youtube(self):
        self.check("play","Zé Felipe no YouTube","youtube","Zé Felipe")
        self.check("search","louvores no smart tube","youtube","louvores")
        self.check("open","o YouTube","youtube","")
        self.check("play","YouTube música do rádio","youtube","música do rádio")
    def test_internet(self):
        self.check("open","o multinacionais no navegador Internet","internet","Multicanais")
        self.check("open","Multinacionais","internet","Multicanais")
        self.check("search","notícias na internet","internet","notícias")
        self.check("open","o navegador","internet","")
    def test_tv(self):
        self.check("open","a globo na TV","tv","globo")
        self.check("open","a Globo","tv","Globo")
        self.check("tune","canal Record HD no SeeYou","tv","Record HD")
        self.check("search","programação na televisão","tv","programação")
    def test_rejections(self):
        for action, phrase in [("open","o rádio"),("play","Rádio FM"),("open","Netflix"),("open","adb shell ls"),("play","YouTube"),("delete","o YouTube"),("open","a"*241),("open","YouTube\nanything")]:
            self.assertIsNone(route(action,phrase))
if __name__ == "__main__":
    unittest.main()
