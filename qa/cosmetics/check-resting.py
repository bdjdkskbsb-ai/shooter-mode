"""Pin approved closed-eye art and UVs, retaining the original body geometry."""
from hashlib import sha256
import json
from pathlib import Path
from struct import unpack

root = Path("src/main/resources/assets/shootermode")
original = json.loads((root / "models/recovery_body.json").read_bytes())["elements"]
# Original PNG and model fingerprints from shooter-mode-approved-skin-art.zip.
approved = {'surveyor': ('a',
              '939406c3f95c575ece43f31d58e7fcf5ffa021952c27df4ea5f8603ec07339d7',
              '43188c625473eb7a73b1b402eb60014dd1f64dc11efc75693232a2da91713251'),
 'trail_courier': ('b',
                   '5c9369c22379645f101c52fef7e5671e65b546dd3c6f994a976a7c43a598ba87',
                   '190c94bfab024a0eb1a7e84c70b90a5fd0105efe4687b865b0cb7454df6b7dcd'),
 'workshop_traveler': ('c',
                       'c39953b5f79ae795ec0a7dda6f8fa9cad89a6399820fb93ace5cd2fa0c596128',
                       '5a29d28a893697390400508f15fc6bb759168a0f9c42f171dd81b617de11118e')}


def geometry(element):
    return {key: element.get(key) for key in ("from", "to", "rotation")}


for preset, (letter, png_hash, model_hash) in approved.items():
    name = "recovery_body_" + preset
    png = (root / f"textures/block/{name}.png").read_bytes()
    assert sha256(png).hexdigest() == png_hash
    assert unpack(">II", png[16:24]) == (256, 256)
    raw = (root / f"models/{name}.json").read_bytes()
    texture = "shootermode:block/" + name
    source = f"recoveryqa:block/body_art_{letter}"
    assert sha256(raw.replace(texture.encode(), source.encode())).hexdigest() == model_hash
    model = json.loads(raw)
    assert model["textures"] == {"art": texture, "particle": texture}
    assert len(model["elements"]) == len(original) == 18
    for old, new in zip(original, model["elements"]):
        assert geometry(old) == geometry(new)
        assert len(new["faces"]) == 6
        for face in new["faces"].values():
            assert face["texture"] == "#art"
            assert len(face["uv"]) == 4 and all(0 <= x <= 16 for x in face["uv"])
    print(preset, "approved PNG, model, 18 elements and 108 UV faces OK")
