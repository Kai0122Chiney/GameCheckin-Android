from pathlib import Path
import os, shutil, subprocess, sys
root = Path(__file__).resolve().parents[1]
if not shutil.which("javac") or not shutil.which("java"):
    raise SystemExit("Add a JDK 17 bin directory to PATH.")
env = {k:v for k,v in os.environ.items() if not k.upper().startswith("CHECKIN_")}
for suite in ("test_game_flow", "test_page_evidence", "test_reminder_time"):
    subprocess.run([sys.executable, "-X", "utf8", root/"tests"/(suite+".py")],
                   cwd=root, env=env, check=True)
