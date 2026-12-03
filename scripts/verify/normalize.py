#!/usr/bin/env python3
"""Normalize a smoke.py output file for diffing.

Volatile values (ids, tokens, timestamps, shuffle order) are replaced with
stable placeholders; shuffled arrays (quiz questions/options) are sorted by
stable keys so only *behavior* differences survive the diff.
Usage: normalize.py <IN_JSONL> <OUT_JSONL>
"""
import json
import re
import sys

ISO_TS = re.compile(r'^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?(Z|[+-]\d{2}:\d{2})$')
VOLATILE_KEYS = {
    'id', 'cardId', 'deckId', 'selectedCardId', 'correctCardId', 'creatorId',
    'userId', 'accessToken', 'refreshToken', 'createdAt', 'nextReviewDate',
    'serverTime', 'answeredAt', 'totalElements', 'totalPages',
    'numberOfElements', 'pageable', 'first', 'last', 'empty', 'size', 'number',
}


def walk(v, key=None):
    if isinstance(v, dict):
        return {k: walk(val, k) for k, val in v.items()}
    if isinstance(v, list):
        items = [walk(x, key) for x in v]
        # sort lists of dicts by their serialized form (order is unstable:
        # quiz generation shuffles, JPQL 'in' results unordered)
        items.sort(key=lambda x: json.dumps(x, sort_keys=True))
        return items
    if isinstance(v, str) and ISO_TS.match(v):
        return '<TS>'
    if key in VOLATILE_KEYS and (isinstance(v, int) or isinstance(v, str)):
        return f'<{key.upper()}>'
    return v


with open(sys.argv[1]) as f:
    lines = [json.loads(l) for l in f if l.strip()]
with open(sys.argv[2], 'w') as f:
    for s in lines:
        body = s['body']
        try:
            body_norm = json.dumps(walk(json.loads(body)), sort_keys=True)
        except Exception:
            body_norm = body  # non-JSON (204 empty etc.) kept as-is
        f.write(json.dumps({'step': s['step'], 'status': s['status'],
                            'body': body_norm}, sort_keys=True) + '\n')
print(f'normalized {len(lines)} steps', file=sys.stderr)
