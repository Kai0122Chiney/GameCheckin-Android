from pathlib import Path
import subprocess,os,shutil
p=Path(__file__).resolve().parents[1];w=p;base=w/'build/page-evidence-tests';base.mkdir(exist_ok=True)
jdk=Path(shutil.which('javac')).parent;cp=Path(os.environ.get('CHECKIN_PAGE_CP',str(w/'build/android-flow-tests/classes')))
# Reuse only framework/data stand-ins from test_game_flow, whose production
# sources must be compiled first. This suite exercises shipped state policies.
subprocess.run([str(jdk/'javac'),'-encoding','UTF-8','-cp',str(cp),'-d',str(base),str(p/'tests/PageEvidenceTests.java')],check=True)
subprocess.run([str(jdk/'java'),'-Dfile.encoding=UTF-8','-cp',str(base)+os.pathsep+str(cp),'com.local.gamecheckin.PageEvidenceTests'],check=True)
