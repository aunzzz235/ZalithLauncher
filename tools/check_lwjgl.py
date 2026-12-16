#!/usr/bin/env python3
"""Check client constant-pool member signatures against the exact patched jars in an APK."""
import io
import struct
import sys
import shutil
from pathlib import Path
import zipfile

def parse(data, refs=None):
    # JVMS 4.4. Only class names/descriptors are used, no bytecode is executed.
    assert data.startswith(b'\xca\xfe\xba\xbe')
    offset = 8
    def take(fmt):
        nonlocal offset
        value = struct.unpack_from('>' + fmt, data, offset)
        offset += struct.calcsize('>' + fmt)
        return value
    def u2():
        return take('H')[0]
    cp = [None] * u2()
    i = 1
    while i < len(cp):
        tag = take('B')[0]
        if tag == 1:
            size = u2()
            cp[i] = data[offset:offset + size].decode('utf8', 'replace')
            offset += size
        elif tag in (7, 8, 16, 19, 20):
            cp[i] = u2()
        elif tag in (9, 10, 11, 12, 17, 18):
            cp[i] = (tag, u2(), u2())
        elif tag in (5, 6):
            offset += 8
            i += 1
        elif tag in (3, 4):
            offset += 4
        elif tag == 15:
            offset += 3
        else:
            raise ValueError(tag)
        i += 1
    if refs is not None:
        for item in cp:
            if isinstance(item, tuple) and item[0] in (9, 10, 11):
                owner = cp[cp[item[1]]]
                if owner.startswith('org/lwjgl/'):
                    _, name, descriptor = cp[item[2]]
                    refs.add((owner, cp[name], cp[descriptor]))
        return
    _, cls, base = take('HHH')
    parents = [cp[cp[base]]] if base else []
    parents.extend(cp[cp[u2()]] for _ in range(u2()))
    members = set()
    for _ in range(2):
        for _ in range(u2()):
            flags, name, desc, count = take('HHHH')
            if not flags & 2:
                members.add((cp[name], cp[desc]))
            for _ in range(count):
                _, size = take('HI')
                offset += size
    return cp[cp[cls]], (parents, members)

def check(apk, clients):
    classes = {}
    with zipfile.ZipFile(apk) as package:
        for name in package.namelist():
            if not (name.startswith('assets/app_runtime/lwjgl/3.4.1/') and name.endswith('.jar')):
                continue
            if name.endswith('lwjgl-lwjglx.jar'):
                continue
            with zipfile.ZipFile(io.BytesIO(package.read(name))) as jar:
                for path in jar.namelist():
                    if path.startswith('org/lwjgl/') and path.endswith('.class'):
                        key, decl = parse(jar.read(path))
                        classes[key] = decl

    # LWJGL's Platform enums inherit java.lang.Enum methods. Resolve the actual
    # JDK definitions for any referenced java.base ancestor.
    java_base = Path(shutil.which('javac')).resolve().parents[1] / 'jmods/java.base.jmod'
    with zipfile.ZipFile(java_base) as jmod:
        queue = [base for parents, _ in classes.values() for base in parents]
        while queue:
            base = queue.pop()
            path = f'classes/{base}.class'
            if base not in classes and path in jmod.NameToInfo:
                key, decl = parse(jmod.read(path))
                classes[key] = decl
                queue.extend(decl[0])

    def found(owner, name, desc):
        if owner not in classes:
            return False
        parents, members = classes[owner]
        return (name, desc) in members or (name != '<init>' and any(found(p, name, desc) for p in parents))

    failures = 0
    for client in clients:
        refs = set()
        with zipfile.ZipFile(client) as jar:
            for path in jar.namelist():
                if path.endswith('.class'):
                    data = jar.read(path)
                    if b'org/lwjgl/' in data:
                        parse(data, refs)
        assert refs and any('org/lwjgl/sdl/' in o for o, _, _ in refs)
        missing = sorted(ref for ref in refs if not found(*ref))
        print(f'{client}: {len(refs)} unique LWJGL references, {len(missing)} unresolved')
        for ref in missing:
            print('  ', *ref)
        failures += len(missing)
    return int(failures != 0)

if __name__ == '__main__':
    if len(sys.argv) < 3:
        sys.exit('Usage: check_lwjgl.py APK CLIENT_JAR [CLIENT_JAR ...]')
    sys.exit(check(sys.argv[1], sys.argv[2:]))
