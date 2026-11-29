import pathlib
import sys
import tempfile
import zipfile
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2] / "tools"))
from inspect_cocos import inspect
with tempfile.TemporaryDirectory() as directory:
    path = pathlib.Path(directory) / "fixture.apk"
    with zipfile.ZipFile(path, "w") as archive:
        archive.write(sys.argv[1], "lib/x86_64/libcocos2dcpp.so")
    libraries = inspect(path)["libraries"]
    assert len(libraries) == 1
    actual = libraries[0]["exports"]
    assert len(actual) == 7
    assert {key for key, value in actual.items() if value} == {
        "CCDirector.sharedDirector", "CCNode.create", "CCNode.addChild", "CCScene.create"}
