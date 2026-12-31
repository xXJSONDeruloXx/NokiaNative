"""Extract a pair of ARM userlands on Linux. No root or firmware execution."""
import argparse
import hashlib
from pathlib import Path
import runpy
import subprocess
import tempfile
import zipfile

MAEMO = '5c4140e5d45de86011a27a258d916280ab32d98277a986f68140a8f3b8802664'
HARMATTAN = '9614f29594f77f50dbd34d0f921c69a4e3511fc1373dfb7467d1b0e073ea3d51'
REV = '65c2b3dd46f0fa2d29d48d60f1001724f61dc037'
BASE = """lib/ld-linux.so.3 lib/libc.so.6 lib/libm.so.6 lib/libcrypt.so.1 lib/libdl.so.2
lib/libpthread.so.0 lib/libgcc_s.so.1 lib/librt.so.1 lib/libresolv.so.2 lib/libutil.so.1
bin/busybox usr/bin/dpkg-query usr/bin/dpkg usr/bin/perl etc/issue etc/debian_version
var/lib/dpkg/status var/lib/dpkg/available""".split()


def collect(n900, n9):
    for which, root, perl in [('N900', n900, '5.8'), ('N9', n9, '5.10')]:
        root = root.resolve()
        names = BASE + ['usr/lib/libperl.so.' + perl]
        if which == 'N900':
            names.append('usr/bin/osso_calculator_engine')
        for name in names:
            source = (root / name).resolve(strict=True)
            if not source.is_relative_to(root):
                raise ValueError(name)
            yield which + '/' + name, source.read_bytes()


def package(a, b, output, index):
    entries = list(collect(a, b))
    sums = ''.join(hashlib.sha256(data).hexdigest() + ' ' + name + '\n' for name, data in entries)
    if index:
        index.write_bytes(sums.encode())
    elif sums != Path(__file__).with_name('checksums').read_text():
        raise ValueError('The extracted files differ from the supported revisions.')
    with zipfile.ZipFile(output, 'w', compression=zipfile.ZIP_DEFLATED) as z:
        for name, data in entries:
            z.writestr(name, data)
    print(output, len(entries), 'components')


def prepare(opts, work):
    for image, expected in [(opts.maemo, MAEMO), (opts.harmattan, HARMATTAN)]:
        with image.open('rb') as f:
            if hashlib.file_digest(f, 'sha256').hexdigest() != expected:
                raise ValueError('Unsupported firmware ' + str(image))
    upstream = work / 'tools'
    subprocess.run(['git', 'clone', '--quiet', 'https://github.com/YZune/harmattan-qemu', upstream], check=True)
    subprocess.run(['git', '-C', upstream, 'checkout', '-q', REV], check=True)
    api = runpy.run_path(str(upstream / 'scripts/prepare-guest.py'))
    packed, stream, disk = (work / s for s in ['payload', 'stream', 'retail.ext4'])
    api['extract_slice'](opts.harmattan, packed, api['MEDIA']['firmware']['rootfs_payload'])
    api['decompress_rootfs'](packed, stream, disk, 'liblzo2.so.2')
    (work / 'n9').mkdir()
    with (work / 'extract.log').open('wb') as log:
        subprocess.run(['debugfs', '-R', 'rdump / n9', disk], cwd=work, stderr=log, check=True)
        subprocess.run(['ubireader_extract_files', '-s', '1746901', '-o', work / 'n900', opts.maemo],
                       stdout=log, stderr=log, check=True)
    package(work / 'n900/0/rootfs', work / 'n9', opts.output, None)


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('maemo', type=Path)
    p.add_argument('harmattan', type=Path)
    p.add_argument('--output', type=Path, default=Path('NokiaNative.zip'))
    args = p.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        prepare(args, Path(tmp))
