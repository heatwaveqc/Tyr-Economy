"""Validate local pinned sprite sources and generate the atlas mapping, never export provider pixels.
Usage: python compose.py /path/to/mods [--check]
"""
import argparse, hashlib, io, json, re, zipfile
from pathlib import Path
from PIL import Image

HERE=Path(__file__).resolve().parent
RES=HERE.parent.parent/"src/main/resources"
MANIFEST=HERE/"sprite-sources.json"
ATLAS=RES/"assets/minecraft/atlases/blocks.json"
ASSETS=RES/"assets/tyr_progression"
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("mods",type=Path);p.add_argument("--check",action="store_true")
    args=p.parse_args()
    m=json.loads(MANIFEST.read_text())
    catalog=json.loads((RES/"tyr_progression/curious_scroll_catalogue.json").read_text())
    approved={e["slot"] for e in catalog["entries"]}
    assert set(m["sources"]).isdisjoint(m["reuse"])
    assert set(m["sources"])|set(m["reuse"])==approved
    assert set(m["reuse"].values())<=set(m["sources"])
    atlas=[]
    for slot,s in m["sources"].items():
        with zipfile.ZipFile(args.mods/s["jar"]) as z: raw=z.read(s["path"])
        assert hashlib.sha256(raw).hexdigest()==s["sha256"], slot
        with Image.open(io.BytesIO(raw)) as i:
            i.verify()
            assert 0<i.width<=256 and 0<i.height<=256
        match=re.fullmatch(r"assets/([^/]+)/textures/(.+)\.png",s["path"])
        assert match,slot
        atlas.append({"type":"tyr_progression:curious_scroll_ink",
            "resource":match[1]+":"+match[2],"sprite":"tyr_progression:item/curious_scroll/"+slot,
            "grey_background":s["background_rgb"] is not None})
    desired={"sources":atlas}
    if args.check: assert json.loads(ATLAS.read_text())==desired
    else: ATLAS.write_text(json.dumps(desired,indent=2)+"\n",encoding="utf-8")
    for slot in approved:
        model=json.loads((ASSETS/"models/item"/("curious_scroll_"+slot+".json")).read_text())
        assert model=={"parent":"tyr_progression:item/curious_scroll_base","textures":{
            "layer1":"tyr_progression:item/curious_scroll/"+m["reuse"].get(slot,slot)}},slot
    texture=ASSETS/"textures/item/curious_scroll"
    assert {p.name for p in texture.glob("*.png")}=={"parchment.png"}
    with Image.open(texture/"parchment.png") as i: assert i.size==(32,32)
    print(f"PASS: {len(approved)} variants, {len(atlas)} native resource references, no bundled provider PNGs")
if __name__=="__main__":main()
