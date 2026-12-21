#!/usr/bin/env python3
"""Deterministic Linux build for Shooter Mode, Minecraft 1.20.1 / Forge 47.4.28.
Build inputs are Java source, project resources and a verified compile classpath.
No previous Shooter Mode jar is used. No third-party classes are copied.
"""
import argparse, hashlib, io, os, re, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent
RES = ROOT / "src/main/resources"
SRC = ROOT / "src/main/java"
VERSION = re.search(r'(?m)^version="([^"]+)"', (RES / "META-INF/mods.toml").read_text("utf8"))[1]
NAME = "shootermode-" + VERSION + ".jar"
SBW = "superbwarfare-1.20.1-0.8.8-final-6a6b54795.jar"
SBW_SHA = "dd5d66221097de2da5be685f3b6200b5203cc2845fbde26cb815fc0fe4a13a81"
def checked(ok, reason):
    if not ok:
        raise SystemExit(reason)
def sha(blob):
    return hashlib.sha256(blob).hexdigest()
def inputs(cache, offline):
    cache.mkdir(parents=True, exist_ok=True)
    sys.path.insert(0, str(ROOT / "tools"))
    previous = Path.cwd()
    try:
        os.chdir(cache)
        import fetch
        if not offline:
            fetch.prepare()
            fetch.fetch("https://cdn.modrinth.com/data/Cd3DYqzn/versions/DdiwkiSV/"+SBW, cache/SBW, SBW_SHA, "sha256")
        import process
        process.prepare()
        checked(sha((cache/SBW).read_bytes()) == SBW_SHA, "Unexpected SBW compile dependency")
        return (cache/"compile.cp").read_text().strip()+os.pathsep+str(cache/SBW)
    finally:
        os.chdir(previous)
def build(args):
    java_home=os.environ.get("JAVA_HOME")
    javac=str(Path(java_home) / "bin/javac") if java_home else shutil.which("javac")
    checked(javac, "Install a JDK 17 and set JAVA_HOME.")
    result=subprocess.run([javac,"-version"],capture_output=True,text=True,check=True)
    checked("javac 17." in (result.stdout+result.stderr), "JDK 17 is required.")
    cp=inputs(Path(args.cache).resolve(), args.offline)
    sources=sorted(p.relative_to(ROOT).as_posix() for p in SRC.rglob("*.java"))
    checked(len(sources)>180,"Incomplete Shooter Mode sources")
    with tempfile.TemporaryDirectory(prefix="shootermode-build-") as tmp:
        classes=Path(tmp)/"classes"
        subprocess.run([javac,"-encoding","UTF-8","-proc:none","--release","17","-g:source,lines","-cp",cp,"-d",str(classes),*sources],cwd=ROOT,check=True)
        entries={}
        for root in (classes, RES):
            for p in sorted(root.rglob("*")):
                if not p.is_file(): continue
                key=p.relative_to(root).as_posix()
                checked(not p.is_symlink() and key not in entries and not key.endswith(".jar"), key)
                if root==classes:
                    checked(key.startswith("dev/shootermode/") and key.endswith(".class"), "Unexpected compiled file "+key)
                else:
                    checked(key.startswith(("assets/shootermode/","data/shootermode/","META-INF/")) or key in
                        ("pack.mcmeta","shootermode.lean.mixins.json"), "Unexpected runtime resource "+key)
                entries[key]=p.read_bytes()
    mf="META-INF/MANIFEST.MF"
    entries[mf]=("\r\n".join(["Manifest-Version: 1.0","Specification-Title: shootermode",
        "Implementation-Title: Shooter Mode Survival Alpha","Implementation-Version: "+VERSION,
        "MixinConfigs: shootermode.lean.mixins.json","",""])).encode("ascii")
    dirs=set()
    for name in entries:
        parts=name.split("/")
        for i in range(1,len(parts)):dirs.add("/".join(parts[:i])+"/")
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,"w",compression=zipfile.ZIP_STORED) as jar:
        for name in [mf]+sorted((set(entries)|dirs)-{mf}):
            info=zipfile.ZipInfo(name,(2026,12,21,0,0,0))
            info.create_system=3
            info.external_attr=(0o40755<<16)|0x10 if name.endswith("/") else (0o100644<<16)
            jar.writestr(info,entries.get(name,b""))
    blob=buf.getvalue()
    with zipfile.ZipFile(io.BytesIO(blob)) as jar:
        checked(jar.testzip() is None and all(jar.read(n)==b for n,b in entries.items()),"Archive verification failed.")
    digest=sha(blob)
    checked(not args.expect or args.expect==digest,"Hash mismatch. Obtained "+digest)
    out=ROOT/"build/libs"
    out.mkdir(parents=True,exist_ok=True)
    (out/NAME).write_bytes(blob)
    (out/(NAME+".sha256")).write_text(digest+"  "+NAME+"\n",encoding="ascii")
    print(len(sources),"sources,",sum(n.endswith(".class") for n in entries),"classes,",len(blob),"bytes")
    print(digest,NAME)
if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--cache",default=str(ROOT/"build/cache"))
    parser.add_argument("--offline",action="store_true",help="Use an already prepared dependency cache")
    parser.add_argument("--expect",help="Verify SHA-256 of the generated release")
    build(parser.parse_args())
