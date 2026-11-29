import pathlib
import sys
import tempfile
import struct
import unittest
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[2]/"tools"))
from legacy_frame_probe import prepare,CALL

class ProbeTests(unittest.TestCase):
    def fixture(self, path, valid=True):
        root=path/"apk"; libs=path/"sdk"
        renderer=root/"smali/org/cocos2dx/lib/Cocos2dxRenderer.smali"
        renderer.parent.mkdir(parents=True)
        renderer.write_text(".class public Lorg/cocos2dx/lib/Cocos2dxRenderer;\n.super Ljava/lang/Object;\n.method public onDrawFrame(Ljavax/microedition/khronos/opengles/GL10;)V\n    .locals 0\n"+
            ("    invoke-static {}, Lorg/cocos2dx/lib/Cocos2dxRenderer;->nativeRender()V\n" if valid else "")+
            "    return-void\n.end method\n")
        engine=root/"lib/x86/libcocos2dcpp.so"
        engine.parent.mkdir(parents=True);engine.touch()
        so=libs/"x86/libmucho_cocos.so";so.parent.mkdir(parents=True)
        header=bytearray(20);header[:4]=b"\x7fELF";header[4]=1;header[5]=1
        struct.pack_into("<H",header,18,3);so.write_bytes(header)
        return root,libs,renderer
    def test_valid(self):
        with tempfile.TemporaryDirectory() as d:
            root,libs,renderer=self.fixture(pathlib.Path(d))
            self.assertEqual(prepare(root,libs),["x86"])
            self.assertIn("nativeRender()V\n"+CALL,renderer.read_text())
            self.assertTrue((root/"smali/space/muchogdps/bootstrap/FrameProbe.smali").exists())
            self.assertTrue((root/"lib/x86/libmucho_cocos.so").exists())
            with self.assertRaises(ValueError):prepare(root,libs)
    def test_refuse(self):
        with tempfile.TemporaryDirectory() as d:
            root,libs,renderer=self.fixture(pathlib.Path(d),False)
            before=renderer.read_text()
            with self.assertRaises(ValueError):prepare(root,libs)
            self.assertEqual(before,renderer.read_text())
            self.assertFalse((root/"lib/x86/libmucho_cocos.so").exists())
if __name__=="__main__":unittest.main()
