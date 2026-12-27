# Draws the app's Play link as a QR code for the share sheet, from STORE_URL in ui/Links.kt.
# Usage: python tools/make_qr.py   (needs opencv-python)
import os, re
import cv2

MAIN = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main')
links = open(os.path.join(MAIN, 'java', 'com', 'readqurantoday', 'quran', 'ui', 'Links.kt'), encoding='utf-8').read()
url = re.search(r'STORE_URL = "([^"]+)"', links)[1]

params = cv2.QRCodeEncoder_Params()
params.correction_level = cv2.QRCodeEncoder_CORRECT_LEVEL_M
grid = cv2.QRCodeEncoder_create(params).encode(url)

# The encoder's own margin varies, so it is cut away and the standard four modules put round it
dark = grid < 128
rows, cols = dark.any(1).nonzero()[0], dark.any(0).nonzero()[0]
dark = dark[rows[0]:rows[-1] + 1, cols[0]:cols[-1] + 1]
size, margin = dark.shape[0], 4

path = []
for y, row in enumerate(dark):
    x = 0
    while x < size:
        run = 0
        while x + run < size and row[x + run]:
            run += 1
        if run:
            path.append(f'M{x + margin},{y + margin}h{run}v1h-{run}z')
        x += run or 1
full = size + 2 * margin
xml = f'''<?xml version="1.0" encoding="utf-8"?>
<!-- The app's Play link, drawn by tools/make_qr.py. Dark on white in every look, or cameras miss it -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="200dp"
    android:height="200dp"
    android:viewportWidth="{full}"
    android:viewportHeight="{full}">
    <path android:fillColor="#FFFFFFFF" android:pathData="M0,0h{full}v{full}h-{full}z" />
    <path android:fillColor="#FF000000" android:pathData="{''.join(path)}" />
</vector>
'''
open(os.path.join(MAIN, 'res', 'drawable', 'qr_store.xml'), 'w', encoding='utf-8', newline='\n').write(xml)
print(url, f'{size}x{size}')
