"""
Writes app/src/main/assets/heads/apart.ttf and apart.txt: the printed surah titles with a space after the word سورة,
for the page's head, where they are small. Each letter keeps its own shape; the name only moves away from the word.

Run again whenever fonts-qcf4/qh.ttf changes (pip install fonttools):

    python tools/heads_apart.py
"""
import os

from fontTools import subset
from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

MAIN = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main')
SOURCE = os.path.join(MAIN, 'fonts-qcf4', 'qh.ttf')
OUT = os.path.join(MAIN, 'assets', 'heads')
CODES = range(0xF100, 0xF100 + 114)
# Between the word's last mark and the name's first, in font units
GAP = 330
# How many pieces the word is drawn in, the same in every title
WORD_PIECES = 14


def box(piece):
    points = [p for _, args in piece for p in args if p]
    xs, ys = zip(*points)
    return min(xs), min(ys), max(xs), max(ys)


def pieces(glyphs, name):
    """The title's closed shapes, each once: a title may be stored drawn over itself."""
    pen = DecomposingRecordingPen(glyphs)
    glyphs[name].draw(pen)
    found, piece = {}, []
    for op, args in pen.value:
        piece.append((op, args))
        if op == 'closePath':
            found.setdefault(box(piece), piece)
            piece = []
    return found


def spaced(found, advance):
    """The title with its name [GAP] clear of the word, and its new width."""
    stem = max((b for b in found if b[2] > advance * 0.9), key=lambda b: b[2] - b[0])
    word = [b for b in found if (b[0] + b[2]) / 2 > stem[0]]
    assert len(word) == WORD_PIECES, len(word)
    name = [b for b in found if b not in word]
    # The word moves right, so the title still starts at its left edge
    shift = max(b[2] for b in name) + GAP - min(b[0] for b in word)
    pen = TTGlyphPen(None)
    for b, piece in found.items():
        by = shift if b in word else 0
        for op, args in piece:
            getattr(pen, op)(*[p and (p[0] + by, p[1]) for p in args])
    return pen.glyph(), advance + shift


def main():
    font = TTFont(SOURCE)
    cmap, glyphs = font.getBestCmap(), font.getGlyphSet()
    made = {cmap[c]: spaced(pieces(glyphs, cmap[c]), font['hmtx'][cmap[c]][0]) for c in CODES}
    for name, (glyph, advance) in made.items():
        font['glyf'][name] = glyph
        glyph.recalcBounds(font['glyf'])
        font['hmtx'][name] = (advance, glyph.xMin)

    options = subset.Options(hinting=False, notdef_outline=True)
    cut = subset.Subsetter(options)
    cut.populate(unicodes=CODES)
    cut.subset(font)
    os.makedirs(OUT, exist_ok=True)
    font.save(os.path.join(OUT, 'apart.ttf'))

    # The app's own table: units per em, then each title's code, glyph and width
    cmap = font.getBestCmap()
    rows = [str(font['head'].unitsPerEm)] + [f'{c} {font.getGlyphID(cmap[c])} {font["hmtx"][cmap[c]][0]}' for c in CODES]
    with open(os.path.join(OUT, 'apart.txt'), 'w', encoding='ascii', newline='\n') as f:
        f.write('\n'.join(rows) + '\n')


if __name__ == '__main__':
    main()
