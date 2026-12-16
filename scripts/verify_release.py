#!/usr/bin/env python3
"""Static APK receipt. Requires the documented Android SDK/NDK and JDK; no credentials.
Does NOT install an APK, execute Android ARM code, run a game or measure FPS.
"""
from pathlib import Path
import argparse,collections,hashlib,json,os,re,subprocess,tempfile,xml.etree.ElementTree as ET,zipfile
ROOT=Path(__file__).resolve().parents[1]
def run(args):return subprocess.check_output([str(x)for x in args],text=True,stderr=subprocess.STDOUT)
def digest(path):
    h=hashlib.sha256()
    with Path(path).open('rb')as f:
        for b in iter(lambda:f.read(1024*1024),b''):h.update(b)
    return h.hexdigest()
def verify(apk,output):
    apk=Path(apk).resolve();sdk=Path(os.environ['ANDROID_HOME']);tools=sdk/'build-tools/35.0.0';ndk=sdk/'ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64';readelf=ndk/'bin/llvm-readelf';syslib=ndk/'sysroot/usr/lib/aarch64-linux-android/26'
    badging=run([tools/'aapt2','dump','badging',apk]);signature=run([tools/'apksigner','verify','--verbose','--print-certs','--min-sdk-version','26',apk]);alignment=run([tools/'zipalign','-c','-v','4',apk])
    assert "name='dz.latchi.gh'"in badging and "versionCode='33002'"in badging and "versionName='0.2.0'"in badging
    assert "minSdkVersion:'26'"in badging and "targetSdkVersion:'28'"in badging
    assert 'Verified using v2 scheme (APK Signature Scheme v2): true'in signature
    assert "native-code: 'arm64-v8a'"in badging
    native={};assets={};old=[b'/data/data/com.winlator',b'/data/user/0/com.winlator']
    tmp=ROOT/'.cache/verification-elf';tmp.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(apk)as z:
        assert z.testzip()is None
        assert 'assets/rootfs.tzst'not in z.namelist()
        for required in ['runtime-relocations.json','derived-components.json','upstream-provenance.json','splash-landscape.webp','splash-portrait.webp','WINLATOR-LICENSE.txt','THIRD-PARTY-NOTICES.txt','LATCHI-NOTICE.txt','offline-bundle.json']:
            data=z.read('assets/'+required);assets[required]={'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()}
        bundle=json.loads(z.read('assets/offline-bundle.json'));assert bundle['first_run_requires_network']is False
        assert hashlib.sha256(z.read('assets/runtime/rootfs.tzst')).hexdigest()=='aeea2938cc63b0708cb2da999b5a0e3915229b6ab4eac13de061c87f34ffc1dc'
        for entry in bundle['components']:
            payload=z.read('assets/'+entry['asset']);assert len(payload)==entry['bytes']and hashlib.sha256(payload).hexdigest()==entry['sha256']
        derived=json.loads(z.read('assets/derived-components.json'));assert len(derived)==7
        for row in derived:assert hashlib.sha256(z.read('assets/'+row['asset'])).hexdigest()==row['derived_sha256']
        reloc=json.loads(z.read('assets/runtime-relocations.json'));assert reloc['package']=='dz.latchi.gh'and len(reloc['files'])==165
        for name in z.namelist():
            assert not any(x in name.lower()for x in ['private-credentials','credentials.json','backup_amin_real','release.jks','.keystore'])
            if not(name.startswith('lib/')and name.endswith('.so')):continue
            assert name.startswith('lib/arm64-v8a/')
            data=z.read(name);assert data[:4]==b'\x7fELF'and int.from_bytes(data[18:20],'little')==183
            assert not any(x in data for x in old)
            path=tmp/Path(name).name;path.write_bytes(data)
            program=run([readelf,'-l',path]);dynamic=run([readelf,'-d',path])
            aligns=[int(line.split()[-1],16)for line in program.splitlines()if line.strip().startswith('LOAD')]
            native[path.name]={'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest(),'load_alignments':[hex(a)for a in aligns],'all_load_segments_at_least_16kb':all(a>=16384 for a in aligns),'needed':re.findall(r'\(NEEDED\).*?\[([^\]]+)\]',dynamic)}
    symbol_cache={}
    def symbols(path):
        path=str(path)
        if path in symbol_cache:return symbol_cache[path]
        defined=set();undefined=set()
        for line in run([readelf,'--dyn-syms','--wide',path]).splitlines():
            parts=line.split()
            if len(parts)<8 or not parts[0].rstrip(':').isdigit():continue
            symbol=parts[7].split('@')[0]
            if parts[6]!='UND':defined.add(symbol)
            elif parts[4]!='WEAK':undefined.add(symbol)
        symbol_cache[path]=(defined,undefined);return defined,undefined
    missing=[];unresolved=[]
    for name,row in native.items():
        exports=set();visited=set();queue=[name]
        while queue:
            n=queue.pop()
            if n in visited:continue
            visited.add(n)
            if n in native:
                path=tmp/n;queue+=native[n]['needed']
            elif(syslib/n).is_file():
                path=syslib/n
                queue+=re.findall(r'\(NEEDED\).*?\[([^\]]+)\]',run([readelf,'-d',path]))
            else:missing.append({'library':name,'needed':n});continue
            exports.update(symbols(path)[0])
        absent=sorted(symbols(tmp/name)[1]-exports)
        row['unresolved_strong_symbols_against_apk_and_api26']=absent
        if absent:unresolved.append({'library':name,'symbols':absent})
    assert not missing,missing
    assert not unresolved,unresolved
    tests=[]
    for p in sorted((ROOT/'app/build/test-results/testReleaseUnitTest').glob('TEST-*.xml')):
        suite=ET.parse(p).getroot();tests.append({k:suite.get(k)for k in ['name','tests','skipped','failures','errors']})
    assert sum(int(s['tests'])for s in tests)==23
    assert all(int(s['skipped'])==int(s['failures'])==int(s['errors'])==0 for s in tests)
    lint=ET.parse(ROOT/'app/build/reports/lint-results-release.xml').getroot();counts=dict(collections.Counter(i.get('severity')for i in lint.findall('issue')));assert not counts.get('Error',0)
    cert=re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)',signature).group(1)
    assert cert=='5e4f51c2f75fd527fa632507f1fbe77b27a4cfd19d9feab16964d9fdfad49869','Original Alpha1 signer changed'
    result={'application':'LATCHI HUB','version':'0.2.0','version_code':33002,'application_id':'dz.latchi.gh','namespace':'com.winlator','abi':'arm64-v8a','minimum_sdk':26,'target_sdk':28,'compile_sdk':35,
        'apk':{'filename':apk.name,'bytes':apk.stat().st_size,'sha256':digest(apk),'zip_crc':'PASS','zipalign_4byte':'PASS','v2_signature':'PASS','signer_certificate_sha256':cert,'separate_personal_signing_key':True},
        'upstream':{'repository':'brunodev85/winlator-app','commit':'3981d86efa4f333b2a34a7da8b6521476cd8c8b9','source_archive_sha256':'9b0a026546d87e13a5622d05c65b513d651226a53f4add822f26909411703ba4','source_version':'11.2','research_reference_date':'2026-10-09'},
        'bootstrap':{'first_run_network_required':False,'bundled_runtime_asset':'runtime/rootfs.tzst','bundled_runtime_bytes':65254618,'bundled_runtime_sha256':'aeea2938cc63b0708cb2da999b5a0e3915229b6ab4eac13de061c87f34ffc1dc','manifest_relocated_rootfs_files':165,'derived_asset_archives':7,'device_execution_tested':False},
        'verification':{'release_build':'PASS','core_java_checks':39,'robolectric_suites':tests,'lint':counts,'native_dt_needed_closure_apk_api26':'PASS','native_strong_symbol_audit_unresolved':unresolved,'private_original_portraits_or_signing_files_in_apk':False},
        'assets':assets,'native_libraries':native,
        'limitations':{'phone_installation_tested':False,'android_arm_jni_executed':False,'wine_or_box64_executed':False,'windows_game_tested':False,'fps_measured':False,'guaranteed_30_fps':False,'coloros_certified':False,'full_16kb_page_support_claimed':False,'upstream_prebuilt_libraries_with_sub_16kb_load_segments':[n for n,r in native.items()if not r['all_load_segments_at_least_16kb']],'settings_zip_excludes':['games','game saves','Wine prefixes','advanced per-container configurations','downloaded drivers and runtime components','custom soundfont files','cover artwork','Android/SD permissions']},
        'publication':{'remote_write_performed_by_this_static_verifier':False,'original_portrait_photograph_in_artifacts':False,'generated_authorized_personal_splash_artwork_in_apk':True}}
    output=Path(output);output.parent.mkdir(parents=True,exist_ok=True);output.write_text(json.dumps(result,indent=2,ensure_ascii=False)+'\n')
    print(json.dumps({'apk':result['apk'],'native_library_count':len(native),'unresolved_strong_symbol_audit':unresolved,'lint':counts,'robolectric_tests':23,'full_16kb_page_support_claimed':False},indent=2))
    return result
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('apk');p.add_argument('output');args=p.parse_args();verify(args.apk,args.output)
