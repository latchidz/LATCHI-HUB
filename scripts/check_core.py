#!/usr/bin/env python3
"""Compile and run deterministic Java checks, with explicit UTF-8 and no stale-class fallback.
No Android SDK, credentials, network, JNI or games are used. JDK 17 is required.
"""
from pathlib import Path
import os,shutil,subprocess,sys
ROOT=Path(__file__).resolve().parents[1]
def main():
    java_home=Path(os.environ['JAVA_HOME'])if os.environ.get('JAVA_HOME')else None
    javac=str(java_home/'bin/javac')if java_home else shutil.which('javac')
    java=str(java_home/'bin/java')if java_home else shutil.which('java')
    if not javac or not java:raise SystemExit('Set JAVA_HOME to JDK 17, or put javac/java on PATH.')
    output=ROOT/'.cache/core-checks';output.mkdir(parents=True,exist_ok=True)
    names=['PerformancePlan','DisplayGeometry','ThermalPolicy','HubUpdatePolicy','SettingsArchive']
    files=[ROOT/('app/src/main/java/com/winlator/latchi/'+n+'.java')for n in names]
    files+=[ROOT/'app/src/main/java/com/winlator/math/XForm.java',ROOT/'tests/CoreTests.java']
    env=os.environ.copy();env.setdefault('LC_ALL','C.UTF-8')
    subprocess.run([javac,'-encoding','UTF-8','-d',str(output)]+[str(f)for f in files],cwd=ROOT,env=env,check=True)
    subprocess.run([java,'-Xmx96m','-Dfile.encoding=UTF-8','-cp',str(output),'CoreTests'],cwd=ROOT,env=env,check=True)
if __name__=='__main__':main()
