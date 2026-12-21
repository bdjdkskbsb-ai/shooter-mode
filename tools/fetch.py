"""Prepare the official client compile classpath in a local, ignored directory.
Every dependency is checked against Mojang's or Forge's pinned manifest.
"""
from pathlib import Path
import hashlib,os,subprocess,concurrent.futures,json,zipfile,sys,shutil
VERSION="1.20.1-47.4.28"
INSTALLER_SHA256="d615397a6b2f1e99d4b454e2db2b4ca2e94be91d5e0243c8c7e023d965db39e7"
GAME_SHA1="7d22ec1fc932b4fcd0606ad7d076e47c31bb98c9"
home=Path.cwd()
lib=home/"libraries"
def digest(path,algo="sha1"):
    return hashlib.new(algo,path.read_bytes()).hexdigest() if path.is_file() else None
def fetch(url,path,key,algo="sha1"):
    if not key: raise ValueError("Missing checksum for "+str(path))
    if digest(path,algo)==key:return path
    path.parent.mkdir(parents=True,exist_ok=True)
    urls=[url]
    if path.is_relative_to(lib):
        suffix=path.relative_to(lib).as_posix()
        urls.extend(base+suffix for base in ["https://repo.maven.apache.org/maven2/","https://maven.minecraftforge.net/","https://libraries.minecraft.net/"])
    elif 'piston-data.mojang.com' in url:
        urls.extend([url.replace("piston-data","launcher"),url+"?full=1",url+"?download=1"])
    for addr in dict.fromkeys(urls):
        if not addr or not addr.startswith('https://'):continue
        tmp=path.with_suffix(path.suffix+'.part')
        result=subprocess.run(["curl","-fLs","--retry","1","--max-time","150",addr,"-o",str(tmp)])
        if not result.returncode and digest(tmp,algo)==key:
            tmp.replace(path)
            return path
    raise RuntimeError(f"Could not verify {path.name} from {url}")
def parallel(jobs):
    errors=[]
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
        tasks=[pool.submit(fetch,*j) for j in jobs]
        for task in concurrent.futures.as_completed(tasks):
            if task.exception():
                print(task.exception(),flush=True)
                errors.append(str(task.exception()))
    print("Verified",len(jobs)-len(errors),"/",len(jobs),flush=True)
    if errors:raise RuntimeError("Some inputs could not be verified.")
def linux(item):
    if 'rules' not in item:return True
    allow=False
    for rule in item['rules']:
        if rule.get('os',{}).get('name','linux')=='linux':
            allow=rule.get('action')=='allow'
    return allow
def artifact(name):
    parts,_,ext=name.partition('@')
    group,mod,version,*classifier=parts.split(':')
    return lib/group.replace('.','/')/mod/version/('-'.join([mod,version,*classifier])+'.'+(ext or 'jar'))
def prepare():
    path=fetch("https://maven.minecraftforge.net/net/minecraftforge/forge/"+VERSION+"/forge-"+VERSION+"-installer.jar",home/"installer.jar",INSTALLER_SHA256,"sha256")
    game=json.loads(fetch("https://piston-meta.mojang.com/v1/packages/"+GAME_SHA1+"/1.20.1.json",home/"game.json",GAME_SHA1).read_text())
    jobs={}
    with zipfile.ZipFile(path) as archive:
        for src,dest in [('install_profile.json','profile.json'),('version.json','version.json'),('data/client.lzma','client.lzma')]:
            (home/dest).write_bytes(archive.read(src))
        for n in archive.namelist():
            if n.startswith("maven/") and n.endswith(".jar"):
                p=lib/n[6:]
                p.parent.mkdir(parents=True,exist_ok=True)
                p.write_bytes(archive.read(n))
        for data in [json.loads(archive.read('install_profile.json')),json.loads(archive.read('version.json')),game]:
            for item in data['libraries']:
                if not linux(item):continue
                d=item['downloads']['artifact']
                p=lib/d['path']
                if not d['url'] and not p.is_file():raise ValueError(item['name'])
                jobs[p]=(d['url'],p,d['sha1'])
    for key,filename in [('client','client.jar'),('client_mappings','client.txt')]:
        d=game['downloads'][key]
        jobs[key]=(d['url'],home/filename,d['sha1'])
    idx=game['assetIndex']
    jobs['index']=(idx['url'],home/('assets/indexes/'+idx['id']+'.json'),idx['sha1'])
    parallel(list(jobs.values()))
if __name__=="__main__":prepare()
