"""Repackage the official 0.1.6 binaries with current loader metadata only."""
from hashlib import sha256
from pathlib import Path
from sys import argv
from zipfile import ZipFile

old, out = map(Path, argv[1:])
out.mkdir(exist_ok=True)
for loader, digest, meta, root in [
    ('fabric','7b17a23e5836a1f7360c2d1071745b246a281def9cb6ae0b39ceff3ecf14ac75','fabric.mod.json','fabric/src/main/resources'),
    ('neoforge','5b5e78b74491bbfdf191665504ced43228c1ba02c70a4e3e07efa839c7efaebb','META-INF/neoforge.mods.toml','src/runtime/resources')
]:
    prefix = f'principia-weather-{loader}-1.21.1-'
    src, dst = old/(prefix+'0.1.6.jar'), out/(prefix+'0.1.7-dev.1.jar')
    assert sha256(src.read_bytes()).hexdigest() == digest
    descriptor = (Path(root)/meta).read_text().replace('${modVersion}', '0.1.7-dev.1').replace('${version}', '0.1.7-dev.1')
    assert '$' not in descriptor
    with ZipFile(src) as a, ZipFile(dst,'w') as b:
        for name in a.namelist():
            b.writestr(a.getinfo(name), descriptor.encode() if name == meta else a.read(name))
    with ZipFile(src) as a, ZipFile(dst) as b:
        assert a.namelist() == b.namelist()
        assert [n for n in a.namelist() if a.read(n) != b.read(n)] == [meta]
        print(loader, 'only changed', meta)
