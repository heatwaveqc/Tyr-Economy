#!/usr/bin/env python3
"""Read-only census of the Oracle Index SQLite registry export.
Observed recipe type and matching static ID are evidence, not proof of valuation.
No static recipe is executed or converted automatically.
"""
import argparse
from collections import Counter, defaultdict
import json
import sqlite3
from pathlib import Path

def report(path, inventory=False):
    with sqlite3.connect(Path(path).resolve().as_uri() + "?mode=ro", uri=True) as db:
        db.execute("PRAGMA query_only=ON")
        # Two linear scans avoid an expensive unindexed join on large exports.
        static_ids = {row[0] for row in db.execute(
            "SELECT registry_id FROM entries WHERE registry='recipe' AND evidence='static'")}
        counts, matches, namespaces = Counter(), Counter(), defaultdict(set)
        for recipe_id, namespace, kind in db.execute("""
            SELECT registry_id, namespace, COALESCE(json_extract(payload_json,'$.type.value'),'<unknown>')
            FROM entries WHERE registry='recipe' AND evidence='runtime'
        """):
            counts[kind] += 1
            matches[kind] += recipe_id in static_ids
            namespaces[kind].add(namespace or "<unknown>")
        if inventory:
            registered = {row[0] for row in db.execute(
                "SELECT DISTINCT registry_id FROM entries WHERE registry='recipe_type' AND evidence='runtime'")}
            return {
                "registered_type_count": len(registered),
                "observed_type_count": len(counts),
                "registered_without_runtime_rows": sorted(registered - counts.keys()),
                "observed_without_registration": sorted(counts.keys() - registered),
                "types": [{"type": kind, "registered": kind in registered,
                           "runtime_rows": counts[kind], "matching_static_id_rows": matches[kind],
                           "recipe_id_namespaces": sorted(namespaces[kind])}
                          for kind in sorted(registered | counts.keys())],
                "separate_namespaced_registries": [
                    {"registry": registry, "runtime_rows": count}
                    for registry, count in db.execute("""
                        SELECT registry, COUNT(*) FROM entries
                        WHERE evidence='runtime' AND instr(registry, ':') > 0
                        GROUP BY registry ORDER BY registry
                    """)],
            }
        return [{"type": kind, "runtime_rows": counts[kind], "matching_static_id_rows": matches[kind]}
                for kind in sorted(counts)]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("registry", type=Path)
    parser.add_argument("--inventory", action="store_true", help="include zero-row types and separate registry counts")
    args = parser.parse_args()
    print(json.dumps(report(args.registry, inventory=args.inventory), indent=2))

if __name__ == "__main__":
    main()
