"""Check the actual SRG entry points used by the production mixin. No game simulation."""
import json, os, pathlib, subprocess, sys, zipfile

cache = pathlib.Path(sys.argv[1] if len(sys.argv)>1 else "build/cache")
jar, = pathlib.Path("build/libs").glob("shootermode-*.jar")
with zipfile.ZipFile(jar) as archive:
    cfg=json.loads(archive.read("shootermode.lean.mixins.json"))
    assert cfg["mixins"].count("FieldHandSelection")==1
    mixin=archive.read(cfg["package"].replace(".", "/")+"/FieldHandSelection.class")
    assert b"dev/shootermode/survival/device/LogicalHand$View" in mixin
    assert b"net/minecraft/world/entity/player/Inventory" in mixin
cp=(cache/"compile.cp").read_text().strip()
out=subprocess.check_output([os.environ["JAVA_HOME"]+"/bin/javap","-s","-classpath",cp,
    "net.minecraft.world.entity.player.Inventory"],text=True).splitlines()
for name,params in (("m_36056_", ""),("m_182403_", "Z")):
    desc="("+params+")Lnet/minecraft/world/item/ItemStack;"
    assert (name+desc).encode() in mixin
    assert any(" "+name+"(" in row and out[i+1].strip()=="descriptor: "+desc for i,row in enumerate(out))
    print("Confirmed production hook",name,desc)
