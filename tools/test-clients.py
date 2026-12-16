#!/usr/bin/env python3
"""Verify official metadata and compare LWJGL signatures. Never execute client code."""
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import urllib.request
from check_lwjgl import check

def download(url, expected_hash, host, limit):
    if not url.startswith('https://' + host + '/v1/'):
        raise ValueError('Expected a Mojang URL')
    with urllib.request.urlopen(url, timeout=90) as response:
        data = response.read(limit + 1)
    if len(data) > limit or hashlib.sha1(data).hexdigest() != expected_hash:
        raise ValueError('Size or SHA-1 mismatch for ' + url)
    return data

def main(apk):
    with tempfile.TemporaryDirectory() as tmp:
        paths = []
        for version in ('26.3', '26.4'):
            fixture = Path(__file__).with_name('fixtures') / (version + '.json')
            local = json.loads(fixture.read_bytes())
            meta = json.loads(download(local['metadata_url'], local['metadata_sha1'],
                                       'piston-meta.mojang.com', 5_000_000))
            client = meta['downloads']['client']
            deps = [lib['name'] for lib in meta['libraries']
                    if lib['name'].startswith(('org.lwjgl:', 'net.java.dev.jna:'))
                    and ':natives-' not in lib['name']]
            jvm = [x for x in meta['arguments']['jvm'] if isinstance(x, str)]
            if (client != local['client'] or meta['id'] != version or
                    meta['javaVersion']['majorVersion'] != local['java'] or
                    deps != local['libraries'] or jvm != local['jvm']):
                raise ValueError('Fixture does not match Mojang metadata for ' + version)
            path = Path(tmp) / (version + '.jar')
            data = download(client['url'], client['sha1'], 'piston-data.mojang.com', client['size'])
            if len(data) != client['size']:
                raise ValueError('Client size mismatch for ' + version)
            path.write_bytes(data)
            print('PASS', version, 'metadata and client SHA-1', client['sha1'], flush=True)
            paths.append(path)
        return check(apk, paths)

if __name__ == '__main__':
    if len(sys.argv) != 2:
        sys.exit('Usage: test-clients.py APK')
    sys.exit(main(sys.argv[1]))
