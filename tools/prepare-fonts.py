"""Rebuild the bundled OFL font subsets with fonttools.

Usage: python tools/prepare-fonts.py <downloaded-source-font-directory>
The directory must contain Inter-{Regular,Semibold}.ttf,
NotoSansSC-{Regular,Semibold}.ttf and their *-OFL.txt licenses.
"""
from pathlib import Path
import sys
from fontTools.ttLib import TTFont
from fontTools import subset

project = Path(__file__).resolve().parents[1]
source = Path(sys.argv[1])
dest = project / 'assets' / 'fonts'
dest.mkdir(parents=True, exist_ok=True)
latin = set(range(0x20, 0x250)) | set(range(0x2000, 0x2070)) | {0x20ac, 0x2212, 0xFF0B}
chinese = set(latin)
for lead in range(0xA1, 0xF8):
    for trail in range(0xA1, 0xFF):
        try:
            chinese.add(ord(bytes([lead, trail]).decode('gb2312')))
        except (UnicodeDecodeError, TypeError):
            pass
for java in (project / 'src').rglob('*.java'):
    chinese.update(map(ord, java.read_text(encoding='utf-8')))
for original, renamed, codepoints in [('Inter', 'FilmFrameLatin', latin), ('NotoSansSC', 'FilmFrameSC', chinese)]:
    for weight in ['Regular', 'Semibold']:
        font = TTFont(source / f'{original}-{weight}.ttf')
        options = subset.Options()
        options.name_IDs = ['*']
        options.name_legacy = True
        options.name_languages = ['*']
        subsetter = subset.Subsetter(options=options)
        subsetter.populate(unicodes=codepoints)
        subsetter.subset(font)
        family = 'FilmFrame UI Latin' if original == 'Inter' else 'FilmFrame UI SC'
        names = {1: family, 2: weight, 3: f'{renamed}-{weight}-1.5', 4: f'{family} {weight}', 6: f'{renamed}-{weight}', 16: family, 17: weight}
        for record in list(font['name'].names):
            if record.nameID in names:
                font['name'].setName(names[record.nameID], record.nameID, record.platformID, record.platEncID, record.langID)
        target = dest / f'{renamed}-{weight}.ttf'
        font.save(target)
        print(target.name, target.stat().st_size)
    (dest / f'{original}-OFL.txt').write_bytes((source / f'{original}-OFL.txt').read_bytes())
