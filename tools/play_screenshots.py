# Puts the phone screenshots in store/screenshots/<language>/ on Google Play, in the order of their names.
# Usage: python tools/play_screenshots.py show   (what Play holds, a line a language)
#        python tools/play_screenshots.py push   (only the languages whose pictures differ)
import argparse, glob, hashlib, mimetypes, os
from play_api import PACKAGE, ROOT, publisher

DIR = os.path.join(ROOT, 'store', 'screenshots')
FOLDERS = {'ar': 'ar', 'en-US': 'en', 'bn-BD': 'bn', 'de-DE': 'de', 'es-ES': 'es', 'fa': 'fa', 'fr-FR': 'fr', 'hi-IN': 'hi',
           'id': 'id', 'ms': 'ms', 'ru-RU': 'ru', 'tr-TR': 'tr', 'ur': 'ur', 'zh-CN': 'zh'}

ask = argparse.ArgumentParser()
ask.add_argument('direction', choices=['show', 'push'])
args = ask.parse_args()

edits = publisher().edits()
edit = edits.insert(packageName=PACKAGE, body={}).execute()['id']


def held(lang, kind='phoneScreenshots'):
    return [one['sha256'] for one in edits.images().list(packageName=PACKAGE, editId=edit, language=lang, imageType=kind).execute().get('images', [])]


try:
    if args.direction == 'show':
        print('default:', edits.details().get(packageName=PACKAGE, editId=edit).execute()['defaultLanguage'])
        for item in edits.listings().list(packageName=PACKAGE, editId=edit).execute()['listings']:
            print(item['language'], {kind: len(held(item['language'], kind)) for kind in ('phoneScreenshots', 'sevenInchScreenshots', 'tenInchScreenshots', 'featureGraphic')})
    else:
        changed = []
        for lang, folder in FOLDERS.items():
            files = sorted(glob.glob(os.path.join(DIR, folder, '*.*g')))
            if not 2 <= len(files) <= 8:
                raise SystemExit(f'{folder}: Play takes 2 to 8 pictures, not {len(files)}')
            if held(lang) == [hashlib.sha256(open(file, 'rb').read()).hexdigest() for file in files]:
                continue
            edits.images().deleteall(packageName=PACKAGE, editId=edit, language=lang, imageType='phoneScreenshots').execute()
            for file in files:
                edits.images().upload(packageName=PACKAGE, editId=edit, language=lang, imageType='phoneScreenshots',
                                      media_body=file, media_mime_type=mimetypes.guess_type(file)[0]).execute(num_retries=4)
            changed.append(lang)
        if changed:
            edits.commit(packageName=PACKAGE, editId=edit).execute()
            edit = None
        print('updated on Play: ' + (', '.join(changed) if changed else 'nothing, the pictures match Play'))
finally:
    if edit:
        edits.delete(packageName=PACKAGE, editId=edit).execute()
