#!/usr/bin/env python3
"""Overlay QA classes only on a fresh, disposable Forge profile. Never edits the input world or build output."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
parser = argparse.ArgumentParser()
parser.add_argument("fixture", type=Path, help="Closed NPC-QA test world, flat, seed 771941, survival enabled")
parser.add_argument("new_profile", type=Path, help="Unused directory for this one test")
parser.add_argument("--baseline", type=Path, help="Unmodified .77 JAR for metrics only")
parser.add_argument("--metrics-only", action="store_true", help="Use the same single timing probe as the baseline")
args = parser.parse_args()
world = args.fixture.resolve(strict=True)
profile = args.new_profile.resolve()
jar = args.baseline or next((ROOT / "build/libs").glob("shootermode-*.jar"))
if not (world / "level.dat").is_file() or profile == world or world in profile.parents:
    raise SystemExit("A separate fixture and new output directory are required")
if profile.exists() or not profile.name.startswith("qa") or not profile.name.isalnum():
    raise SystemExit("Use a fresh profile named qaNAME")
if any(p.is_symlink() for p in world.rglob("*")):
    raise SystemExit("Do not use linked worlds")
sha = hashlib.sha256(jar.read_bytes()).hexdigest()
if args.baseline and sha != "a04ee7c0a09cb0baa1c51b0821ce3f615df145677d557e7005f2db9e41a31fcc":
    raise SystemExit("Expected the pinned .77 baseline")
cp = (ROOT / "build/cache/compile.cp").read_text().strip() + os.pathsep + str(jar.resolve())
javac = Path(os.environ["JAVA_HOME"]) / "bin/javac"
sources = [HERE / "NpcMetrics.java"] if args.baseline or args.metrics_only else sorted(HERE.glob("*.java"))
with tempfile.TemporaryDirectory(prefix="npc-qa-") as tmp:
    subprocess.run([javac, "-encoding", "UTF-8", "-proc:none", "--release", "17", "-cp", cp, "-d", tmp, *sources], check=True)
    profile.mkdir(parents=True)
    shutil.copytree(world, profile / "saves/NPC-QA", ignore=shutil.ignore_patterns("session.lock"))
    (profile / "mods").mkdir()
    test = profile / "mods/shootermode.jar"
    shutil.copyfile(jar, test)
    with zipfile.ZipFile(test, "a") as out:
        for cls in sorted(Path(tmp).rglob("*.class")):
            key = cls.relative_to(tmp).as_posix()
            if key in out.namelist():
                raise SystemExit("QA class collision: " + key)
            out.write(cls, key)
    (profile / ".npc-qa").write_text("NPC-QA 771941\n")
    print("Fixture", world.name, "->", profile, "input SHA-256", sha)
