"""Apply only the Forge installer's published client processors, offline."""
from pathlib import Path
import os,json,subprocess,zipfile,shutil,sys
from fetch import home,lib,artifact,digest,linux
game=json.loads((home/"game.json").read_text())
forge=json.loads((home/"version.json").read_text())
installer=json.loads((home/"profile.json").read_text())
java=Path(os.environ.get("JAVA_HOME",home/"jdk"))/"bin/java"
if not java.exists():java=Path(shutil.which('java'))
def resolve(x):
    if x.startswith("[") and x.endswith("]"):return str(artifact(x[1:-1]))
    if x.startswith("'"):return x.strip("'")
    return x
data={"{"+k+"}":resolve(v["client"]) for k,v in installer["data"].items()}
data.update({"{BINPATCH}":str(home/"client.lzma"),"{MINECRAFT_JAR}":str(home/"client.jar"),"{SIDE}":"client"})
def libpaths(info):
    return [lib/l["downloads"]["artifact"]["path"] for l in info["libraries"] if linux(l)]
def extra():
    return [artifact(l['name']) for l in installer["libraries"] if '1.20.1-47.4.28' in l["name"] and ('fmlloader' not in l["name"] and 'fmlearly' not in l["name"])]
def prepare():
    if digest(Path(data["{PATCHED}"]))!=data["{PATCHED_SHA}"] or not Path(data["{MC_SRG}"]).exists():
        for idx,processor in enumerate(installer["processors"]):
            if "client" not in processor.get("sides",["client"]):continue
            print("Forge",idx,processor["jar"],flush=True)
            if "DOWNLOAD_MOJMAPS" in processor["args"]:
                p=Path(data["{MOJMAPS}"])
                p.parent.mkdir(parents=True,exist_ok=True)
                shutil.copyfile(home/"client.txt",p)
                continue
            tool=artifact(processor["jar"])
            cp=os.pathsep.join(map(str,[tool,*map(artifact,processor["classpath"])]))
            with zipfile.ZipFile(tool) as z:
                manifest=z.read("META-INF/MANIFEST.MF").decode().replace("\r\n ","")
                main=next(x[12:].strip() for x in manifest.splitlines() if x.startswith("Main-Class: "))
            args=[resolve(data.get(a,a)) for a in processor["args"]]
            for a in args:
                if str(a).startswith(str(home)):Path(a).parent.mkdir(parents=True,exist_ok=True)
            log=home/("proc"+str(idx)+".log")
            with log.open("w") as out:
                result=subprocess.run([java,"-Xmx2800m","-XX:ActiveProcessorCount=5","-cp",cp,main,*args],stdout=out,stderr=subprocess.STDOUT)
            if result.returncode:
                print(log.read_text(errors="replace")[-1700:])
                raise SystemExit("Forge processor failed: "+str(idx))
    for k in ("MC_SLIM","MC_EXTRA","PATCHED"):
        target=Path(data["{"+k+"}"])
        if digest(target)!=data["{"+k+"_SHA}"]:raise SystemExit("Unexpected "+k+" hash "+str(digest(target)))
    paths=[Path(data['{PATCHED}']),Path(data['{MC_SRG}']),*extra(),*libpaths(forge),*libpaths(game)]
    for path in paths:
        if not path.is_file():raise SystemExit("Missing "+str(path))
    (home/"compile.cp").write_text(os.pathsep.join(map(str,paths)))
    print("Verified Forge",data["{PATCHED_SHA}"],len(paths),"classpath entries")
if __name__=="__main__":prepare()
