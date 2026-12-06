"""Independent source, packaged registration and catalogue identity checks."""
from collections import Counter
import json
import re
import tomllib

TOKEN = re.compile(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', re.S)
MIXIN = re.compile(r'@\s*(?:org\.spongepowered\.asm\.mixin\.)?Mixin\b')
ROOT_MIXIN = "io.github.heatwaveqc.tmm.economy.mixin."
SCROLL_PREFIX = "assets/tyr_progression/models/item/curious_scroll_"
LOCALE_PREFIX = "item.tyr_progression.curious_scroll_"
MESSAGE_KEYS = {"message.tyr_progression.curious_scroll." + status for status in (
    "granted", "ineligible", "at_cap", "unavailable", "failed", "rollback_failed")}
CATALOG = "tyr_progression/curious_scroll_catalogue.json"
SHOP = "tyr_progression/curious_scroll_shop_tab.json"
LOCALE = "assets/tyr_curios/lang/en_us.json"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def unique(values, what):
    counts = Counter(values)
    duplicates = sorted(key for key, n in counts.items() if n != 1)
    require(not duplicates, f"Duplicate {what}: {duplicates[:8]}")
    return set(counts)


def reconcile(expected, actual, what):
    missing, extra = sorted(expected - actual), sorted(actual - expected)
    require(not missing and not extra, f"{what}: missing={missing[:8]} unexpected={extra[:8]}")


def unique_json(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON key: " + key)
        result[key] = value
    return result


def json_value(raw):
    return json.loads(raw, object_pairs_hook=unique_json)


def authored_json(root, archive, name):
    raw = (root / "src/main/resources" / name).read_bytes()
    require(archive.read(name) == raw, "Packaged resource differs from authored source: " + name)
    return json_value(raw)


def verify_mixins(root, archive, metadata, retired):
    java = root / "src/main/java"
    res = root / "src/main/resources"
    source = set()
    for path in java.rglob("*.java"):
        masked = TOKEN.sub(lambda m: " " * len(m[0]), path.read_text(encoding="utf-8"))
        markers = list(MIXIN.finditer(masked))
        if not markers:
            continue
        name = ".".join(path.relative_to(java).with_suffix("").parts)
        require(len(markers) == 1, "Ambiguous source mixin: " + name)
        package, simple = name.rsplit(".", 1)
        require(re.search(r'\bpackage\s+' + re.escape(package) + r'\s*;', masked)
                and re.search(r'\bclass\s+' + re.escape(simple) + r'\b', masked),
                "Source class/package mismatch: " + name)
        source.add(name)
    require(source, "Empty source mixin inventory")
    original_meta = tomllib.loads((res / "META-INF/neoforge.mods.toml").read_text(encoding="utf-8"))
    config_names = unique([row["config"] for row in metadata["mixins"]], "packaged config")
    authored_names = unique([row["config"] for row in original_meta["mixins"]], "authored config")
    reconcile(authored_names, config_names, "Loader metadata mixin configurations")
    reconcile({path.relative_to(res).as_posix() for path in res.rglob("*.mixins.json")}, config_names,
              "Source config registrations")
    archive_names = unique(archive.namelist(), "archive entry")
    reconcile(config_names, {n for n in archive_names if n.endswith(".mixins.json")}, "Packaged config registrations")
    registered = set()
    for filename in sorted(config_names):
        cfg = authored_json(root, archive, filename)
        require(cfg.get("required") is True and cfg["injectors"]["defaultRequire"] == 1,
                "Non-strict config: " + filename)
        members = []
        for side in ("mixins", "client", "server"):
            names = cfg.get(side, [])
            require(isinstance(names, list) and all(isinstance(name, str) and re.fullmatch(r"[\w$]+", name) for name in names),
                    "Unsupported member syntax: " + filename + ":" + side)
            members.extend(cfg["package"] + "." + name for name in names)
        require(members, "Empty config: " + filename)
        identities = unique(members, filename + " mixin")
        require(not registered & identities, "Duplicate cross-config mixin: " + filename)
        registered.update(identities)
        plugin = cfg["plugin"]
        plugin_path = java / (plugin.replace(".", "/") + ".java")
        require(plugin_path.is_file() and plugin.replace(".", "/") + ".class" in archive_names,
                "Missing config plugin: " + plugin)
        code = TOKEN.sub(lambda m: " " * len(m[0]), plugin_path.read_text(encoding="utf-8"))
        require(re.search(r'\bgetMixins\s*\(\s*\)\s*\{\s*return\s+null\s*;\s*\}', code),
                "Unsupported dynamic registration: " + plugin)
    # The retired Progression donor sources intentionally remain compiled but
    # unregistered. Utilities transfers remain registered yet gated off; JUnit
    # checks both exact approved sets and the main config's gate disposition.
    retired_names = {ROOT_MIXIN + name for name in retired}
    require(not registered & retired_names, "Retired Progression hook registered")
    reconcile(source, registered | retired_names, "Source/registration mixin identities")
    for name in source:
        require(name.replace(".", "/") + ".class" in archive_names, "Missing compiled mixin: " + name)
    print("PASS source and packaged mixin identities", len(registered), "retired", len(retired_names))


def verify_scrolls(root, archive):
    names = unique(archive.namelist(), "archive entry")
    entries = authored_json(root, archive, CATALOG)["entries"]
    require(entries and all(isinstance(e["slot"], str) and re.fullmatch(r"[a-z0-9_]+", e["slot"]) for e in entries),
            "Empty or invalid authored scroll slots")
    slots = unique([e["slot"] for e in entries], "scroll slot")
    require("base" not in slots, "Scroll slot collides with base model")
    prices = {e["slot"]: e["price"] for e in entries}
    models = {SCROLL_PREFIX + slot + ".json" for slot in slots} | {SCROLL_PREFIX + "base.json"}
    reconcile(models, {n for n in names if n.startswith(SCROLL_PREFIX) and n.endswith(".json")}, "Scroll models")
    for name in models:
        authored_json(root, archive, name)
    locale = authored_json(root, archive, LOCALE)
    reconcile({LOCALE_PREFIX + slot for slot in slots} | MESSAGE_KEYS, locale.keys(), "Scroll translations")
    require(all(isinstance(v, str) and v.strip() for v in locale.values()), "Empty scroll translation")
    shop = authored_json(root, archive, SHOP)
    offers = shop["entries"]
    ids = unique([row["item"]["item"] for row in offers], "scroll shop offer")
    reconcile({"tyr_progression:curious_scroll_" + slot for slot in slots}, ids, "Scroll shop offers")
    unique([row["uuid"] for row in offers], "scroll shop UUID")
    for row in offers:
        slot = row["item"]["item"].removeprefix("tyr_progression:curious_scroll_")
        require(row["uuid"] == "tmm-curious-scrolls-" + slot and row["type"] == "BUY"
                and row["currency"] == "coins" and row["price"] == prices[slot] and row["item"]["count"] == 1
                and "commands" not in row and "playerLimit" not in row, "Scroll offer policy mismatch: " + slot)
    print("PASS authored scroll, model, translation and shop identities", len(slots))
