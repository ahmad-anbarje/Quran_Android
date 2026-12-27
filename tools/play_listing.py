# Keeps the Google Play store listing in metadata/android/<language>/, in fastlane's layout:
# title.txt (≤ 30), short_description.txt (≤ 80), full_description.txt (≤ 4000), video.txt (a YouTube link).
# Usage: python tools/play_listing.py pull   (Play → files)
#        python tools/play_listing.py push   (files → Play: only the languages that differ, checked first)
import argparse, os
from play_api import PACKAGE, ROOT, publisher

DIR = os.path.join(ROOT, 'metadata', 'android')
FIELDS = {'title': ('title.txt', 30), 'shortDescription': ('short_description.txt', 80),
          'fullDescription': ('full_description.txt', 4000), 'video': ('video.txt', 200)}

ask = argparse.ArgumentParser()
ask.add_argument('direction', choices=['pull', 'push'])
args = ask.parse_args()

edits = publisher().edits()
edit = edits.insert(packageName=PACKAGE, body={}).execute()['id']
try:
    on_play = {item['language']: item for item in
               edits.listings().list(packageName=PACKAGE, editId=edit).execute().get('listings', [])}

    if args.direction == 'pull':
        for lang, item in sorted(on_play.items()):
            os.makedirs(os.path.join(DIR, lang), exist_ok=True)
            for field, (name, _) in FIELDS.items():
                with open(os.path.join(DIR, lang, name), 'w', encoding='utf-8', newline='\n') as out:
                    out.write(item.get(field, '').strip() + '\n')
        print(f'{len(on_play)} languages written to metadata/android: {", ".join(sorted(on_play))}')
    else:
        changed = []
        for lang in sorted(os.listdir(DIR)):
            local = {field: open(os.path.join(DIR, lang, name), encoding='utf-8').read().strip()
                     for field, (name, _) in FIELDS.items()}
            for field, (name, limit) in FIELDS.items():
                if len(local[field]) > limit:
                    raise SystemExit(f'{lang}/{name} is {len(local[field])} characters, over Play\'s {limit}')
            if any(local[f] != on_play.get(lang, {}).get(f, '').strip() for f in FIELDS):
                edits.listings().update(packageName=PACKAGE, editId=edit, language=lang,
                                        body={'language': lang, **local}).execute(num_retries=4)
                changed.append(lang)
        if changed:
            edits.commit(packageName=PACKAGE, editId=edit).execute()
            edit = None
        print('updated on Play: ' + (', '.join(changed) if changed else 'nothing, the files match Play'))
finally:
    if edit:
        edits.delete(packageName=PACKAGE, editId=edit).execute()
