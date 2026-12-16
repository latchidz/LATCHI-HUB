#!/usr/bin/env python3
"""Deterministically export this personal Android source tree, never caches or credentials."""
from pathlib import Path
import hashlib,json,stat,sys,zipfile
ROOT=Path(__file__).resolve().parents[1]
TOP={'LICENSE','README.md','THIRD_PARTY_NOTICES.md','MODIFICATIONS.json','build.gradle','settings.gradle','gradle.properties','gradlew','gradlew.bat','logo.png','.gitignore'}
TREES=('app/src/','gradle/wrapper/','scripts/','tests/','docs/')
FILES={'app/build.gradle','app/proguard-rules.pro','app/.gitignore'}
FORBIDDEN={'.git','.cache','.gradle','build','.cxx','__pycache__','private-credentials','node_modules'}
def candidates():
    result=[]
    for path in ROOT.rglob('*'):
        rel=path.relative_to(ROOT);name=rel.as_posix()
        if any(part in FORBIDDEN for part in rel.parts):continue
        if path.is_symlink():raise RuntimeError('Do not export source symlinks: '+name)
        if not path.is_file():continue
        if not(name in TOP or name in FILES or name.startswith(TREES)):continue
        if path.suffix.lower() in {'.jks','.keystore','.apk','.log','.pyc'} or path.name in {'local.properties','credentials.json'}:
            raise RuntimeError('Disallowed source-export entry: '+name)
        result.append((name,path))
    return sorted(result)
def export(destination):
    entries=candidates();manifest=[];destination=Path(destination);destination.parent.mkdir(parents=True,exist_ok=True)
    def info(name,mode=0o644):
        i=zipfile.ZipInfo('LATCHI-GAMEHUB/'+name,(1980,1,1,0,0,0));i.create_system=3;i.external_attr=(stat.S_IFREG|mode)<<16;i.compress_type=zipfile.ZIP_DEFLATED;return i
    with zipfile.ZipFile(destination,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=9)as out:
        for name,path in entries:
            data=path.read_bytes();manifest.append(hashlib.sha256(data).hexdigest()+'  '+name)
            out.writestr(info(name,0o755 if name=='gradlew' or name.startswith('scripts/')and path.suffix=='.py'else 0o644),data)
        out.writestr(info('SOURCE-FILES-SHA256SUMS.txt'),'\n'.join(manifest)+'\n')
    with zipfile.ZipFile(destination)as check:
        if check.testzip() is not None:raise RuntimeError('Source ZIP CRC failure')
    receipt={'filename':destination.name,'bytes':destination.stat().st_size,'sha256':hashlib.sha256(destination.read_bytes()).hexdigest(),'source_files':len(entries),'original_runtime_assets_included':False,'private_signing_material_included':False,'original_portrait_photographs_included':False}
    print(json.dumps(receipt,indent=2));return receipt
if __name__=='__main__':
    if len(sys.argv)!=2:raise SystemExit('Usage: python scripts/export_source.py output.zip')
    export(sys.argv[1])
