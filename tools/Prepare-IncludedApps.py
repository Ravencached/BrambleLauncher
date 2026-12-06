"""Fetch pinned APKs and corresponding sources; never downloads from the Android app."""
import argparse, hashlib, json, pathlib, shutil, urllib.request

root=pathlib.Path(__file__).resolve().parent.parent
parser=argparse.ArgumentParser()
parser.add_argument('--sources',action='store_true')
args=parser.parse_args()
items=json.loads((root/'third_party/apps.json').read_text(encoding='utf-8'))
cache=root/'.tools/testing/downloads'; cache.mkdir(parents=True,exist_ok=True)
def obtain(url,destination,expected):
    if not destination.exists() or hashlib.file_digest(destination.open('rb'),'sha256').hexdigest()!=expected:
        temporary=destination.with_suffix(destination.suffix+'.part')
        with urllib.request.urlopen(url,timeout=90) as response,temporary.open('wb') as output:
            shutil.copyfileobj(response,output)
        if hashlib.file_digest(temporary.open('rb'),'sha256').hexdigest()!=expected:
            temporary.unlink(); raise RuntimeError('Integrity check failed: '+destination.name)
        temporary.replace(destination)
    return destination
for app in items:
    apk=obtain(app['url'],cache/app['apk'],app['sha256'])
    target=root/'app/src/main/assets'/app['asset'];target.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(apk,target)
    if args.sources:
        source=root/'third_party/sources'/app['sourceArchive'];source.parent.mkdir(parents=True,exist_ok=True)
        obtain(app['sourceUrl'],source,app['sourceSha256'])
    print('Verified:',app['label'],app['version'])
(root/'app/src/main/assets/included-apps/catalog.json').write_text(json.dumps(items,indent=2),encoding='utf-8')
