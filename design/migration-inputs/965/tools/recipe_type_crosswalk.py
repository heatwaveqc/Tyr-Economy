#!/usr/bin/env python3
"""Offline triage, not proof that individual recipe mappings succeed."""
import argparse
from collections import Counter
import json
from pathlib import Path
import sqlite3

STATUSES = {'native', 'adapter', 'review', 'complex', 'noncraft'}


def load_rules(path):
    rules = {}
    for line in Path(path).read_text(encoding='utf-8').splitlines():
        line = line.strip()
        if not line or line.startswith('#'):
            continue
        status, basis, types = line.split('|')
        if status not in STATUSES or not basis.strip() or not types.strip():
            raise ValueError(f'invalid rule: {line}')
        for kind in types.split():
            if ':' not in kind or kind in rules:
                raise ValueError(f'invalid or duplicate recipe type: {kind}')
            rules[kind] = (status, basis)
    return rules


def crosswalk(path, rules):
    with sqlite3.connect(Path(path).resolve().as_uri() + '?mode=ro', uri=True) as db:
        db.execute('PRAGMA query_only=ON')
        registered = {r[0] for r in db.execute("SELECT DISTINCT registry_id FROM entries WHERE registry='recipe_type' AND evidence='runtime'")}
        static = {r[0] for r in db.execute("SELECT DISTINCT registry_id FROM entries WHERE registry='recipe' AND evidence='static'")}
        counts, matched, observed, components = Counter(), Counter(), Counter(), Counter()
        for rid, kind, output_status, component_type in db.execute('''
            SELECT registry_id, COALESCE(json_extract(payload_json,'$.type.value'),'<unknown>'),
                   json_extract(payload_json,'$.output.status'),
                   json_type(payload_json,'$.output.value.components')
            FROM entries WHERE registry='recipe' AND evidence='runtime'
        '''):
            counts[kind] += 1
            matched[kind] += rid in static
            observed[kind] += output_status == 'observed'
            components[kind] += component_type not in (None, 'null')
    rows = []
    for kind in sorted(registered | counts.keys()):
        status, basis = rules.get(kind, ('unclassified', 'New or unreviewed type'))
        if not counts[kind]:
            status, basis = 'empty', 'No effective recipe rows in this snapshot; may be special serializer'
        rows.append(dict(type=kind, registered=kind in registered, status=status, basis=basis,
                         runtime_rows=counts[kind], matching_static_id_rows=matched[kind],
                         observed_default_output=observed[kind], component_output_rows=components[kind]))
    types, recipes = Counter(), Counter()
    for row in rows:
        types[row['status']] += 1
        recipes[row['status']] += row['runtime_rows']
    return dict(registered_types=len(registered), observed_types=len(counts), runtime_rows=sum(counts.values()),
                summary={k: dict(types=types[k], recipes=recipes[k]) for k in sorted(types)},
                unused_rules=sorted(rules.keys() - counts.keys()),
                observed_unregistered=sorted(counts.keys() - registered),
                rows=rows)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('registry', type=Path)
    p.add_argument('--rules', type=Path, default=Path(__file__).with_name('recipe_type_families.txt'))
    p.add_argument('--strict', action='store_true', help='Fail if a populated type is unclassified, a rule is unused, or an observed type is unregistered')
    a = p.parse_args()
    result = crosswalk(a.registry, load_rules(a.rules))
    print(json.dumps(result, indent=2))
    if a.strict and (result['summary'].get('unclassified') or result['unused_rules'] or result['observed_unregistered']):
        raise SystemExit(1)

if __name__ == '__main__':
    main()
