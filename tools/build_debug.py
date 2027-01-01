"""Build a local Windows debug APK with official Android/JDK tools and a pinned offline OCR AAR.
Android Studio/Gradle project files are also supplied. No network access at build time.
"""
from pathlib import Path
import json,os,subprocess,zipfile,xml.etree.ElementTree as ET,shutil,re
root=Path(__file__).resolve().parents[1]
if os.name!='nt':raise SystemExit("For Linux and macOS use Gradle.")
sdk=Path(os.environ["ANDROID_HOME"])
jdk=Path(os.environ["JAVA_HOME"])/"bin"
android=sdk/"platforms/android-36/android.jar"
bt=sdk/"build-tools/36.0.0"
if not all(x.is_file() for x in (jdk/'javac.exe',android,bt/'aapt2.exe')):
    raise SystemExit("Expected JDK 17 and Android SDK 36 with Build Tools 36.0.0")
config=(root/'app/build.gradle').read_text(encoding='utf-8')
version_code=int(re.search(r'versionCode\s+(\d+)',config).group(1))
version_name=re.search(r"versionName\s+['\"]([^'\"]+)['\"]",config).group(1)
build=root/'build/preview'
build.mkdir(parents=True,exist_ok=True)
# Never reuse stale classes/resources from a previous build.
for name in ('res','classes','generated','dex'):
    target=build/name
    if target.resolve().parent!=build.resolve():raise RuntimeError('Invalid build output path')
    if target.exists():shutil.rmtree(target)
def run(args):
    value=subprocess.run([str(a) for a in args],cwd=build,capture_output=True,creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
    if value.returncode:raise RuntimeError(value.stdout.decode('utf-8',errors='replace')+value.stderr.decode('utf-8',errors='replace'))
    return value
print('Compiling Android resources...',flush=True)
res=build/'resources.zip'
# aapt2 on Windows cannot reliably open Unicode argv paths. Keep resource
# input/output names ASCII and relative to a wide-character process cwd.
shutil.copytree(root/'app/src/main/res',build/'res',dirs_exist_ok=True)
shutil.copyfile(android,build/'android.jar')
run([bt/'aapt2.exe','compile','--dir','res','-o','resources.zip'])
ET.register_namespace('android','http://schemas.android.com/apk/res/android')
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml')
manifest.getroot().set('package','com.local.gamecheckin')
manifest.getroot().set('{http://schemas.android.com/apk/res/android}versionCode',str(version_code))
manifest.getroot().set('{http://schemas.android.com/apk/res/android}versionName',version_name)
manifest.getroot().find('application').set('{http://schemas.android.com/apk/res/android}debuggable','true')
manifest.write(build/'AndroidManifest.xml',encoding='utf-8',xml_declaration=True)
unsigned=build/'unsigned.apk'
generated=build/'generated'
generated.mkdir(exist_ok=True)
run([bt/'aapt2.exe','link','-o','unsigned.apk','-I','android.jar','--manifest','AndroidManifest.xml','--java','generated','--min-sdk-version','30','--target-sdk-version','36','resources.zip'])
print('Compiling Java...',flush=True)
import hashlib
ocr=root/'third_party/ocr/tesseract4android-4.9.0.aar'
if hashlib.sha256(ocr.read_bytes()).hexdigest()!='bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a':raise RuntimeError('OCR dependency checksum mismatch')
if hashlib.sha256((root/'app/src/main/assets/ocr/chi_sim.traineddata').read_bytes()).hexdigest()!='a5fcb6f0db1e1d6d8522f39db4e848f05984669172e584e8d76b6b3141e1f730':raise RuntimeError('OCR model checksum mismatch')
with zipfile.ZipFile(ocr) as archive:(build/'ocr.jar').write_bytes(archive.read('classes.jar'))
scene=root/'third_party/scene-ocr/onnxruntime-android-1.25.1.aar'
for name,wanted in json.loads((root/'third_party/scene-ocr/dependencies.json').read_text(encoding='utf-8'))['sha256'].items():
    if hashlib.sha256((root/name).read_bytes()).hexdigest()!=wanted:raise RuntimeError('Scene OCR checksum mismatch: '+name)
with zipfile.ZipFile(scene) as archive:(build/'scene-ocr.jar').write_bytes(archive.read('classes.jar'))
classes=build/'classes'
classes.mkdir(exist_ok=True)
sources=list((root/'app/src/main/java').rglob('*.java'))+list(generated.rglob('*.java'))
run([jdk/'javac.exe','-encoding','UTF-8','-source','17','-target','17','-classpath',str(android)+';'+str(build/'ocr.jar')+';'+str(build/'scene-ocr.jar'),'-d',classes,*sources])
classes_jar=build/'classes.jar'
run([jdk/'jar.exe','cf',classes_jar,'-C',classes,'.'])
print('Building Android bytecode...',flush=True)
dex=build/'dex';dex.mkdir(exist_ok=True)
run([jdk/'java.exe','-Xmx768m','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--lib',android,'--min-api','30','--output',dex,classes_jar,build/'ocr.jar',build/'scene-ocr.jar'])
with zipfile.ZipFile(unsigned,'a') as z:
    for dependency in (ocr,scene):
        with zipfile.ZipFile(dependency) as archive:
            for name in archive.namelist():
                if name.startswith('jni/') and name.endswith('.so'):z.writestr('lib/'+name[4:],archive.read(name),compress_type=zipfile.ZIP_DEFLATED)
    for f in dex.glob('*.dex'):z.write(f,f.name)
    import io
    diagnostic_source=io.BytesIO()
    with zipfile.ZipFile(diagnostic_source,'w',zipfile.ZIP_DEFLATED) as sourcezip:
        for sourcefile in (root/'app/src/main').rglob('*'):
            if sourcefile.is_file() and sourcefile.suffix in ('.java','.xml'):
                sourcezip.write(sourcefile,sourcefile.relative_to(root).as_posix())
    z.writestr('assets/diagnostics-source.zip',diagnostic_source.getvalue())
    for f in (root/'app/src/main/assets').rglob('*'):
        if f.is_file():z.write(f,'assets/'+f.relative_to(root/'app/src/main/assets').as_posix())
aligned=build/'aligned.apk'
run([bt/'zipalign.exe','-f','4','unsigned.apk','aligned.apk'])
signing=root/'.signing';signing.mkdir(exist_ok=True)
key=signing/'debug.keystore'
if not key.exists():run([jdk/'keytool.exe','-genkeypair','-keystore',key,'-storepass','android','-keypass','android','-alias','preview','-keyalg','RSA','-keysize','2048','-validity','3650','-dname','CN=Local Android Debug'])
apk=build/'game-checkin-debug.apk'
run([jdk/'java.exe','-jar',bt/'lib/apksigner.jar','sign','--ks',key,'--ks-key-alias','preview','--ks-pass','pass:android','--key-pass','pass:android','--out',apk,aligned])
run([jdk/'java.exe','-jar',bt/'lib/apksigner.jar','verify','--verbose',apk])
print('APK ready:',apk,flush=True)
