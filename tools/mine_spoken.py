# SPDX-License-Identifier: LicenseRef-MITNC-1.0
"""Recompute aggregate evidence for spoken words. Never changes a dictionary."""
import argparse
import csv
import gzip
import hashlib
import json
import math
import os
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile

import large

TOOLS = Path(__file__).resolve().parent
TRAIN = {
    'lccc': '2162e0ed923fba62329cabf7e1493fbe59248afc94a62508e4abdea61e624627',
    'cross': 'b81f6a0845011bb4593d21dd58e2d76af4dd5d52e300ecc68cb8dee17ccc3cf8',
    'kd': 'd05845f1f5597d5300f0941d17ca16866d1dabbc9efa9999a242a2cbc3885c5e',
}
V11 = '2531c918ec062fe1418f6d6d141c3fa7fcd6d44fe25071ad81060924f633b31e'


def training(name, path):
    with path.open('rb') as stream:
        if hashlib.file_digest(stream, 'sha256').hexdigest() != TRAIN[name]:
            raise ValueError(f'Unexpected training input for {name}')
        stream.seek(0)
        if name == 'lccc':
            with gzip.open(stream, 'rt', encoding='utf8') as lines:
                for line in lines:
                    yield json.loads(line)
            return
        members = (['train.json'] if name == 'cross' else
                   [f'KdConv-master/data/{topic}/train.json' for topic in ('film','music','travel')])
        with zipfile.ZipFile(stream) as archive:
            for member in members:
                obj = json.loads(archive.read(member))
                for dialog in (obj.values() if isinstance(obj,dict) else obj):
                    key = 'content' if name == 'cross' else 'message'
                    yield [m[key] for m in dialog['messages']]


def count(args, work):
    work.mkdir()
    for name in TRAIN:
        with (work/(name+'.turns')).open('w',encoding='utf8') as out:
            for turns in training(name, getattr(args,name)):
                out.write('\t'.join(re.sub(r'[\r\t\n]', ' ', t) for t in turns)+'\n')
    exe = work.parent/'counter'
    subprocess.run([os.getenv('CXX','c++'),'-std=c++17','-O3','-pthread',
                    TOOLS/'spoken_counts.cpp','-o',exe],check=True)
    subprocess.run([exe],cwd=work.parent,check=True)


def evidence(row):
    """First pass only. A = cohesion, S = complete reply, E = clause ending."""
    word = row['word']
    band = min(len(word),4)-2
    n, df, alone, edge, bos, eos = (int(row[k]) for k in
                                     ('total','df','standalone','edge','bos','eos'))
    left, right, pmi = (float(row[k]) for k in ('leftH','rightH','pmi'))
    if n >= 3*df or int(row['super']) > .60*n or int(row['cross']) > .35*n or int(row['kd']) > .18*n:
        return ''
    a = (df >= (300,210,150)[band] and min(left,right) >= (2.6,2.15,1.85)[band]
         and pmi >= (6.5,6,5.1)[band] and alone >= (6,8,10)[band] and alone/n >= .008)
    s = (df >= (180,100,60)[band] and alone >= (28,30,34)[band]
         and (alone/n >= .06 or (alone >= 90 and alone/n >= .035)))
    e = (word[-1] in '呀啦嘛吗呢吧啊哦哈呗哇咯哟嘞完好了没下住死起着到'
         and df >= (420,310,230)[band] and edge/n >= .61 and left >= 2.2
         and eos/n >= .53 and bos/n >= .065 and alone >= (8,12,16)[band] and alone/n >= .012)
    if min(left,right) < (.18 if s or e else 1.5):
        return ''
    return ('A' if a else '') + ('S' if s else '') + ('E' if e else '')


def candidates(stats, base, output):
    # No raw turns or individual dialogue IDs leave the temporary directory.
    seen = {w for w,*_ in large.records(large.checked(base,V11))}
    with stats.open(encoding='utf8') as src, output.open('x',encoding='utf8',newline='') as dst:
        rows = csv.DictReader(src, delimiter='\t')
        out = csv.writer(dst,delimiter='\t',lineterminator='\n')
        out.writerow(rows.fieldnames+['track','log_v1'])
        for row in rows:
            word = row['word']
            if word in seen:
                continue
            track = evidence(row)
            if track:
                score = 124-round(5.5*math.log(212623434/int(row['df'])))
                out.writerow([*row.values(),track,score])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in TRAIN:
        parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--v11',type=Path,default=TOOLS.parent/'build/daily/qingyan-large-v11.qyd')
    parser.add_argument('output',type=Path,help='New local review file, outside the repository')
    args = parser.parse_args()
    if args.output.resolve().is_relative_to(TOOLS.parent) or args.output.exists():
        parser.error('Choose a new path outside the repository for the unreviewed results.')
    os.umask(0o077)
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)/'work'
        count(args,work)
        candidates(work/'stats.tsv',args.v11,args.output)


if __name__ == '__main__':
    main()
