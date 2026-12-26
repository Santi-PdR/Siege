#!/usr/bin/env python3
"""Prepare catalog-sized legacy scenes in a processResources output directory.

Source artwork is only read by Gradle's copy task. Already prepared CI images
are left alone so gamma correction and the rooftop composition are not repeated.
"""
from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path
import sys
from PIL import Image

if len(sys.argv) != 2:
    raise SystemExit("usage: prepare-backgrounds-output.py <resources-output>")
output = Path(sys.argv[1]).resolve()
source = (Path(__file__).resolve().parent.parent / "src/main/resources").resolve()
if output == source or output.is_relative_to(source):
    raise SystemExit("Refusing to transform source resources; supply a copied output directory")
root = output / "assets/siege/textures/gui/backgrounds"
if root.resolve().is_relative_to(source):
    raise SystemExit("Refusing a background output that resolves into source resources")
spec = spec_from_file_location("siege_background_preparation", Path(__file__).with_name("prepare-backgrounds-hd.py"))
preparation = module_from_spec(spec)
spec.loader.exec_module(preparation)
preparation.ROOT = root
for name in ("night_operation", "urban_rendezvous", "rooftop_squad"):
    path = root / (name + ".png")
    if path.is_symlink() or not path.is_file() or not path.resolve().is_relative_to(root.resolve()):
        raise SystemExit(f"Missing or unsafe copied background: {path}")
    with Image.open(path) as image:
        dimensions = image.size
    if dimensions != preparation.TARGETS[name]:
        preparation.prepare(name, preparation.TARGETS[name])
