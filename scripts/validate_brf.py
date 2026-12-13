#!/usr/bin/env python3
"""Valida que cada tag=valor de un perfil .brf exista en lookups.dat (BRouter falla con
"unknown lookup value" si no). Uso: validate_brf.py lookups.dat motonav.brf"""
import re, sys
lookups, brf = sys.argv[1], sys.argv[2]
ctx = {}  # context -> key -> set(values incl aliases)
cur = 'way'
for line in open(lookups, encoding='utf-8'):
    if line.startswith('---context:'):
        cur = line.split(':')[1].split()[0]; continue
    m = re.match(r'^([^;\s]+);\d+\s+(.*)$', line.rstrip())
    if m:
        ctx.setdefault(cur, {}).setdefault(m.group(1), set()).update(m.group(2).split())
BUILTIN = {'reversedirection'}
cur = None; bad = 0
for n, line in enumerate(open(brf, encoding='utf-8'), 1):
    if line.startswith('---context:'):
        cur = line.split(':')[1].split()[0]; continue
    code = line.split('#')[0]
    for key, vals in re.findall(r'(?<![\w:])([a-z_:]+)=([^\s()]*)', code):
        if cur not in ('way', 'node') or key.startswith('way:') or key in BUILTIN: continue
        known = ctx.get(cur, {})
        if key not in known:
            print(f'{n}: unknown key {key} ({cur})'); bad += 1; continue
        for v in filter(None, vals.split('|')):
            if v not in known[key]:
                print(f'{n}: unknown value {key}={v} ({cur})'); bad += 1
print('errores:', bad)
sys.exit(1 if bad else 0)
