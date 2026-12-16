#!/usr/bin/env python3
"""Fetch pinned upstream assets and relocate ONLY equal-length Android data paths.
No performance/DRM/licensing checks are bypassed. Original runtime ZIP is hash checked.
Requires: Python 3.10+, zstandard. No account credentials.
"""
from pathlib import Path
import hashlib, io, json, shutil, tarfile, urllib.request, zipfile
import zstandard

ROOT=Path(__file__).resolve().parents[1]
COMMIT='3981d86efa4f333b2a34a7da8b6521476cd8c8b9'
SOURCE_SHA256='9b0a026546d87e13a5622d05c65b513d651226a53f4add822f26909411703ba4'
OLD=b'com.winlator'; NEW=b'dz.latchi.gh'
assert len(OLD)==len(NEW)
PATTERNS=[(b'/data/data/'+OLD,b'/data/data/'+NEW),(b'/data/user/0/'+OLD,b'/data/user/0/'+NEW)]
CACHE=ROOT/'.cache';CACHE.mkdir(exist_ok=True)

def relocated(b):
    for a,z in PATTERNS:b=b.replace(a,z)
    return b

def prepare(archive_path=None):
    archive=Path(archive_path) if archive_path else CACHE/'upstream-source.zip'
    if not archive.exists():
        print('Downloading pinned upstream source/assets (154.7 MB)...',flush=True)
        urllib.request.urlretrieve('https://codeload.github.com/brunodev85/winlator-app/zip/'+COMMIT,archive)
    digest=hashlib.sha256(archive.read_bytes()).hexdigest()
    if digest!=SOURCE_SHA256:raise RuntimeError('Upstream source archive hash mismatch')
    original=CACHE/'original-assets';original.mkdir(exist_ok=True)
    with zipfile.ZipFile(archive) as z:
        for m in z.infolist():
            marker='/app/src/main/assets/'
            if m.is_dir() or marker not in m.filename:continue
            rel=m.filename.split(marker,1)[1]
            if '..' in Path(rel).parts:raise RuntimeError('Unsafe archive path')
            path=original/rel;path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(z.read(m))
    target=CACHE/'assets';target.mkdir(exist_ok=True)
    records=[];root_manifest=[]
    for path in sorted(original.rglob('*')):
        if not path.is_file():continue
        rel=path.relative_to(original)
        if path.name=='rootfs.tzst':
            bundle=target/'runtime/rootfs.tzst';bundle.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(path,bundle)
            with path.open('rb') as source,zstandard.ZstdDecompressor().stream_reader(source) as decoded,tarfile.open(fileobj=decoded,mode='r|') as archive:
                for item in archive:
                    if item.isfile():
                        data=archive.extractfile(item).read();new=relocated(data)
                        if data!=new:root_manifest.append({'path':item.name.removeprefix('./'),'bytes':len(data),'before':hashlib.sha256(data).hexdigest(),'after':hashlib.sha256(new).hexdigest()})
                    elif item.issym() and relocated(item.linkname.encode())!=item.linkname.encode():
                        root_manifest.append({'path':item.name.removeprefix('./'),'link_before':item.linkname,'link_after':relocated(item.linkname.encode()).decode()})
            continue
        dest=target/rel;dest.parent.mkdir(parents=True,exist_ok=True)
        changes=[]
        if path.suffix=='.tzst':
            # Repack only a tar containing an Android path relocation. Unchanged archives remain byte-identical.
            raw=zstandard.ZstdDecompressor().decompress(path.read_bytes(),max_output_size=1024*1024*1024)
            out=io.BytesIO()
            with tarfile.open(fileobj=io.BytesIO(raw),mode='r:') as src,tarfile.open(fileobj=out,mode='w',format=tarfile.PAX_FORMAT) as dst:
                for item in src:
                    if item.isfile():
                        data=src.extractfile(item).read();new=relocated(data)
                        if new!=data:changes.append({'path':item.name,'before':hashlib.sha256(data).hexdigest(),'after':hashlib.sha256(new).hexdigest(),'bytes':len(data)})
                        dst.addfile(item,io.BytesIO(new))
                    else:
                        if item.issym():
                            link=relocated(item.linkname.encode()).decode()
                            if link!=item.linkname:changes.append({'path':item.name,'link_before':item.linkname,'link_after':link});item.linkname=link
                        dst.addfile(item)
            if changes:dest.write_bytes(zstandard.ZstdCompressor(level=10).compress(out.getvalue()))
            else:shutil.copy2(path,dest)
        elif rel.as_posix()=='wine_startmenu.json':
            def clean(nodes):
                result=[]
                for n in nodes:
                    if 'steam' in n.get('name','').lower():continue
                    if 'children' in n:n['children']=clean(n['children'])
                    result.append(n)
                return result
            dest.write_text(json.dumps(clean(json.loads(path.read_text())),indent=2))
        else:shutil.copy2(path,dest)
        if changes:records.append({'asset':str(rel),'changes':changes,'source_sha256':hashlib.sha256(path.read_bytes()).hexdigest(),'derived_sha256':hashlib.sha256(dest.read_bytes()).hexdigest()})
    assets=ROOT/'app/src/main/assets';assets.mkdir(exist_ok=True)
    (assets/'runtime-relocations.json').write_text(json.dumps({'package':'dz.latchi.gh','source_commit':COMMIT,'files':root_manifest},indent=2))
    (assets/'derived-components.json').write_text(json.dumps(records,indent=2))
    (assets/'offline-bundle.json').write_text(json.dumps({'rootfs_asset':'runtime/rootfs.tzst','rootfs_sha256':'aeea2938cc63b0708cb2da999b5a0e3915229b6ab4eac13de061c87f34ffc1dc','first_run_requires_network':False,'components':[{'asset':str(p.relative_to(target)),'bytes':p.stat().st_size,'sha256':hashlib.sha256(p.read_bytes()).hexdigest()}for p in sorted(target.rglob('*.tzst'))]},indent=2))
    print('Prepared assets. Relocated archives:',len(records),'runtime files:',len(root_manifest),flush=True)
    return records,root_manifest
if __name__=='__main__':
    import sys
    prepare(sys.argv[1] if len(sys.argv)>1 else None)
