# SPDX-License-Identifier: LicenseRef-MITNC-1.0
"""Offline generator for standalone keypad priors. No test/replay inputs."""
import argparse
import gzip
import hashlib
import json
import math
from collections import Counter, defaultdict
from pathlib import Path

import dialogue
import large
import lexicon
import pack

DATA = dialogue.DATA
V8 = '472f3e4d70a7c38414251dc4b885611384c90d009aa159e744501ec436639332'
V9 = '60edbb17835e530e86d267d290e790a5b6cd495054d51afe2e5deeabd84458b3'
V13 = '4f3011688321cf38307c30f53fffa668d9ee4132f42477c17f84be303e449056'
PUNCTUATION = '。，～…！!,.?？~、；：:—「」“”‘’'


def short_counts(text, pairs, brief, before_particle):
    # Count pairs even when the segmenter splits the two characters.
    # A pair in a short message is weaker evidence than a short reply.
    text = text.strip(PUNCTUATION)
    if not 2 <= len(text) <= 6:
        return
    for i in range(len(text)-1):
        pair = text[i:i+2]
        if pair in pairs:
            brief[pair] += 1
    if len(text) == 3 and text[-1] in '嘛吗呀啊哦哎哈喔哇吧啦了呢哟' and text[:2] in pairs:
        before_particle[text[:2]] += 1


def dialogue_counts(path, base, current, *, v14=False):
    # Count complete short replies even if the segmenter split their characters.
    digest = hashlib.sha256()
    with path.open('rb') as f:
        for block in iter(lambda: f.read(1 << 20), b''):
            digest.update(block)
    if digest.hexdigest() != dialogue.SOURCE:
        raise ValueError('Expected pinned LCCC-base training split')
    known = {w for w, *_ in base if len(w) == 2}
    pairs = {w for w, *_ in current if len(w) == 2}
    common = pairs if v14 else {w for w, _, score, _ in current if len(w) == 2 and score >= 45}
    counts, opening, replies = Counter(), Counter(), Counter()
    brief, before_particle, edges = Counter(), Counter(), Counter()
    with gzip.open(path, 'rt', encoding='utf-8') as f:
        for index, line in enumerate(f):
            # Reserve entire conversations for development and internal checks.
            if v14 and index % 31 in (7, 13, 17):
                continue
            for message in json.loads(line):
                counts.update(word for word in message.split() if word in known)
                first = message.partition(' ')[0]
                if first in common:
                    opening[first] += 1
                text = message.replace(' ', '')
                short_counts(text, pairs, brief, before_particle)
                if v14:
                    reply = text.strip(PUNCTUATION)
                    if reply in pairs:
                        replies[reply] += 1
                    elif len(reply) > 2:
                        for edge in (reply[:2], reply[-2:]):
                            if edge in pairs:
                                edges[edge] += 1
                elif len(message) <= 22:
                    reply = text.strip('。，～…！!,.?？~')
                    if reply in common:
                        replies[reply] += 1
    stats = counts, opening, replies, brief, before_particle
    return (*stats, edges) if v14 else stats


def boundaries():
    # Both spelling and text must match the edge of a longer daily phrase.
    support = Counter()
    for name in ('daily', 'life', 'scenes', 'newwords'):
        for word, py in pack.load(DATA / ('large-' + name + '.tsv')):
            if len(word) < 3:
                continue
            syllables = py.split("'")
            for start in (0, len(word) - 2):
                support[word[start:start+2], "'".join(syllables[start:start+2])] += 1
    return support


def calibrated_lift(signal, base):
    # Discount the written-frequency advantage only with conversational
    # support. A stray observation cannot lift a rare reading by 10 points.
    if signal <= 0:
        return 0
    correction = .75 * (55 - base)
    if correction > 0:
        correction *= min(1, signal / 6)
    return max(0, min(31, round(signal + correction)))


def priors(rows, counts, opening, replies, brief=None, before_particle=None):
    support = boundaries()
    main = {}
    for word, py, score, bias in rows:
        if len(word) != 2:
            continue
        primary = main.setdefault(word, py)
        if score + bias < 40:
            continue
        # A first token is more useful than a mention, and a standalone
        # reply more useful still. Do not infer a rare pronunciation from text.
        evidence = 0
        if brief is None:
            # Reproduce the v10 pack without changing its checksum.
            if primary == py:
                evidence = (counts.get(word, 0) / 300 + opening.get(word, 0) / 30
                            + replies.get(word, 0) / 3)
            value = min(31, round(5 * math.log1p(evidence) + 4 * math.log1p(support[word, py])))
        else:
            if primary == py:
                evidence = (counts.get(word, 0) / 150 + before_particle.get(word, 0) / 8
                            + brief.get(word, 0) / 160 + opening.get(word, 0) / 30
                            + replies.get(word, 0) / 3)
            signal = 1.5 * (5 * math.log1p(evidence) + 4 * math.log1p(support[word, py]))
            value = calibrated_lift(signal, score + bias)
        if value:
            yield word, py, value


def write(rows, counts, opening, replies, brief=None, before_particle=None):
    name = 'large-keypad.tsv' if brief is None else 'large-keypad-v11.tsv'
    with (DATA / name).open('w', encoding='utf-8') as out:
        print('# QYD1 standalone keypad lifts. Same text and reading licenses as v9.', file=out)
        print('# LCCC-base train counts and daily phrase boundaries. See NOTICE.md and tools/shortwords.py.', file=out)
        for word, py, score in priors(rows, counts, opening, replies, brief, before_particle):
            print(word, py.replace("'", " "), score, sep='\t', file=out)


def competitive_lifts(rows, stats, *, alternatives=False):
    """Allocate display points among exact, standalone two-character readings."""
    buckets = defaultdict(list)
    primary, weight = {}, {}
    for word, py, base, bias in rows:
        key = word, py
        primary.setdefault(word, py)
        weight[key] = base + bias
        buckets[py.replace("'", "").translate(lexicon.KEYPAD)].append(key)

    def evidence(key):
        word, py = key
        # Text counts cannot tell us when a secondary pronunciation was intended.
        if py != primary[word] or weight[key] < 40:
            return 0
        tokens, first, replies, brief, particle, edge = (table.get(word, 0) for table in stats)
        return tokens/60 + first/100 + replies + brief/300 + particle/4 + edge/200

    result = {}
    for group in buckets.values():
        # Match the stable digit index order and Decoder::suggest's scan budget.
        if not 2 <= len(group) <= 80:
            continue
        anchor = max(group, key=weight.get)
        if len(anchor[0]) != 2:
            continue
        pairs = [key for key in group if len(key[0]) == 2]
        if len(pairs) < 2:
            continue
        support = {key: evidence(key) for key in pairs}
        scores = {key: 6*math.log1p(support[key]) + .06*weight[key] for key in pairs}
        pairs.sort(key=scores.get, reverse=True)
        winner = pairs[0]
        lead = scores[winner] - scores[pairs[1]]
        peak = weight[anchor]
        gap = peak - weight[winner]
        # A statistical tie stays open to the reranker. Five bits must cover
        # the entire deficit plus a real lead, otherwise leave the group alone.
        if support[winner] < 3 or lead < .25 or gap > 27:
            continue
        budget = max(30, gap + 4)
        margin = min(4 + min(8, round(lead/2)), budget - gap)
        ceiling = weight[winner] + budget - margin
        runner = peak
        # Reserve room for at most two well-supported alternatives. Without
        # this step a split path can push both out of the visible top three.
        for offset, key in enumerate(pairs[1:3]):
            if support[key] < 3:
                continue
            target = min(round(55 + 5.5*math.log1p(support[key])), ceiling - offset)
            lift = min(29, target - weight[key])
            if lift > 0:
                result[key] = lift
                runner = max(runner, weight[key] + lift)
        result[winner] = runner + margin - weight[winner]
    if alternatives:
        for group in buckets.values():
            if not 3 <= len(group) <= 80 or len(max(group, key=weight.get)[0]) != 2:
                continue
            # Keep the exact v14 winner, including stable ties. Lower-ranked
            # readings can borrow unused headroom but cannot tie the winner.
            def points(key):
                return weight[key] + result.get(key, 0)
            order = sorted(group, key=points, reverse=True)
            ceiling = points(order[0]) - 1
            runners = []
            for key in order[1:]:
                if len(key[0]) != 2:
                    continue
                signal = evidence(key)
                if signal >= 1:
                    runners.append((key, signal))
            runners.sort(key=lambda item: item[1], reverse=True)
            for offset, (key, signal) in enumerate(runners[:4]):
                target = min(ceiling - offset, round(58 + 7 * math.log1p(signal)))
                lift = min(29, target - weight[key])
                if lift > result.get(key, 0):
                    result[key] = lift
    return result


def write_competition(rows, stats, version):
    lifts = competitive_lifts(rows, stats, alternatives=version == 15)
    with (DATA / f'large-keypad-v{version}.tsv').open('w', encoding='utf-8') as out:
        print('# QYD1 standalone keypad pairs from v13. See NOTICE.md for attribution.', file=out)
        print(f'# LCCC-base train aggregates. Generated with tools/shortwords.py --v{version}.', file=out)
        for word, py, *_ in rows:
            if (word, py) in lifts:
                print(word, py.replace("'", " "), lifts[word, py], sep='\t', file=out)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('training', type=Path)
    versions = parser.add_mutually_exclusive_group()
    for version in (14, 15):
        versions.add_argument(f'--v{version}', dest='version', action='store_const', const=version,
                              help=f'Generate only the v{version} collision table')
    args = parser.parse_args()
    folder = DATA.parent / 'build' / 'daily'
    if args.version:
        current = list(large.records(large.checked(folder / 'qingyan-large-v13.qyd', V13)))
        write_competition(current, dialogue_counts(args.training, current, current, v14=True), args.version)
    else:
        base = large.records(large.checked(folder / 'qingyan-large-v8.qyd', V8))
        current = list(large.records(large.checked(folder / 'qingyan-large-v9.qyd', V9)))
        stats = dialogue_counts(args.training, base, current)
        write(current, *stats[:3])
        write(current, *stats)
