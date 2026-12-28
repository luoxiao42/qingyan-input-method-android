# SPDX-License-Identifier: LicenseRef-MITNC-1.0
"""Reproduce the optional offline v9 frequency overlay from LCCC-base train only.

Run from the project root with the compressed training file as the sole argument.
Normal APK builds use the reviewed TSV and need neither the corpus nor a network.
"""
from collections import Counter
import gzip
import hashlib
import json
import math
from pathlib import Path
import sys

import builtin
import lexicon
import pack

DATA = lexicon.ROOT / "data"
SOURCE = "2162e0ed923fba62329cabf7e1493fbe59248afc94a62508e4abdea61e624627"


def count(path, rows):
    digest = hashlib.sha256()
    with path.open('rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            digest.update(chunk)
    if digest.hexdigest() != SOURCE:
        raise ValueError("Expected the pinned LCCC-base training split")
    known = {w for w, *_ in rows}
    freq = Counter()
    with gzip.open(path, 'rt', encoding='utf-8') as f:
        for line in f:
            for utterance in json.loads(line):
                freq.update(w for w in utterance.split() if w in known)
    return freq


def calibrated(rows, freq):
    # Match the compact dictionary's reviewed conversational floors, including
    # missing words. Their text and readings already exist in data/chat.tsv.
    chat = pack.load(DATA / 'chat.tsv')
    floors = {(w,p):s for w,p,s,_ in builtin.words() if (w,p) in chat}
    total = sum(freq.values())
    if total != 129528623:
        raise ValueError('Unexpected v8 vocabulary or split')
    primary = {}
    for word, py, score, bias in rows:
        key = word, py
        floor = floors.pop(key, 1)
        first = primary.setdefault(word, py)
        n = freq.get(word, 0)
        delta = 0
        # Text frequencies do not identify alternate readings. Don't alter
        # inferred singles or penalize missing multi-character terms.
        single = len(word) == 1
        if score >= 42 and py == first and (n >= 250 or (single and score >= 67 and bias <= 0)):
            spoken = 124 - round(5.5 * math.log(total / max(n,250)))
            gap = spoken - score
            if single and abs(gap) >= 7:
                delta = max(-4, min(6, round(gap * .4)))
            elif n >= 1000:
                delta = max(0, min(5, round((gap - 6) * .4)))
        value = min(109, max(score + delta, floor))
        if value != score:
            yield word, py, value
    for (word, py), value in floors.items():
        yield word, py, value


def write(rows, freq):
    with (DATA / 'large-dialogue.tsv').open('w', encoding='utf-8') as out:
        print('# v9 calibrated QYD weights. Source readings retain their original licenses.', file=out)
        print('# LCCC-base train aggregate frequencies (MIT), see NOTICE.md and tools/dialogue.py.', file=out)
        for w,p,s in calibrated(rows, freq):
            print(w, p.replace("'", " "), s, sep='\t', file=out)


if __name__ == '__main__':
    import large
    path = lexicon.ROOT / 'build/daily/qingyan-large-v8.qyd'
    rows = list(large.records(large.checked(path, '472f3e4d70a7c38414251dc4b885611384c90d009aa159e744501ec436639332')))
    write(rows, count(Path(sys.argv[1]), rows))
