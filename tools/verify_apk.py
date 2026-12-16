#!/usr/bin/env python3
"""Verify a signed ZzZ ARM64 APK, including the in-app JVM's jars and shared objects."""
from hashlib import sha256
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
import os
import struct
import subprocess
import sys
import tarfile

def check(ok, message):
    if not ok:
        raise ValueError(message)

def check_elf(data, name):
    check(data[:6] == b'\x7fELF\x02\x01' and struct.unpack_from('<H', data, 18)[0] == 183,
          f'{name} is not a little-endian AArch64 ELF64')
    offset = struct.unpack_from('<Q', data, 32)[0]
    stride, count = struct.unpack_from('<HH', data, 54)
    for row in range(count):
        start = offset + stride * row
        if struct.unpack_from('<I', data, start)[0] == 1:
            if struct.unpack_from('<Q', data, start + 48)[0] < 16384:
                return False
    return True

def main(apk):
    sdk = os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT']
    tools = Path(sdk) / 'build-tools/34.0.0'
    subprocess.run([tools/'apksigner', 'verify', '--verbose', apk], check=True)
    badging = subprocess.check_output([tools/'aapt', 'dump', 'badging', apk], text=True).splitlines()
    check(badging[0].startswith("package: name='com.zzz.launcher' "), 'applicationId')
    check("application-label:'ZzZ Launcher'" in badging, 'application label')
    check("native-code: 'arm64-v8a'" in badging, 'ABI')
    layout = subprocess.check_output([tools/'aapt', 'dump', 'xmltree', apk, 'res/layout/activity_launcher.xml'])
    check(b'fork_notice' in layout or b'Unofficial Modified Version' in subprocess.check_output(
        [tools/'aapt', 'dump', '--values', 'resources', apk]), 'unofficial fork label')
    print(badging[0])
    with ZipFile(apk) as archive:
        check(archive.testzip() is None, 'corrupt APK')
        names = set(archive.namelist())
        check('assets/LICENSE-GPL-3.0.txt' in names and 'assets/NOTICE-ZzZ.txt' in names, 'notices')
        check(archive.read('assets/LICENSE-GPL-3.0.txt') == Path('LICENSE').read_bytes(), 'GPL text')
        check(sha256(archive.read('assets/default.json')).hexdigest() ==
              '813552f2e7ae13725f47ac1ec1b65ae369d8dc2939fb2757a89f0c4ddd9d707d', 'ZL1 default controls')
        check(not any('x86' in n or 'armeabi' in n or 'bin-arm.tar' in n for n in names), 'mixed ABIs')
        for lib in ('SDL2', 'SDL3', 'pojavexec', 'exithook', 'mobileglues', 'SimpleFPEWrapper',
                    'spirv-cross-c-shared', 'driver_helper', 'openal', 'jsound', 'bytehook'):
            check(f'lib/arm64-v8a/lib{lib}.so' in names, lib)
        for symbol in (b'Java_org_lwjgl_vulkan_VK_getVulkanDriverHandle',
                       b'Java_org_lwjgl_glfw_CallbackBridge_nativeNotifyLauncher',
                       b'Java_com_movtery_zalithlauncher_game_sdl_SdlBridge_isSdlRenderActive',
                       b'Java_net_kdt_pojavlaunch_utils_JREUtils_prepareVulkan'):
            check(symbol in archive.read('lib/arm64-v8a/libpojavexec.so'), symbol)
        check(b'SDL_CreateWindowWithProperties' in archive.read('lib/arm64-v8a/libexithook.so'), 'SDL hook')
        runtime = 'assets/app_runtime/'
        index = runtime + 'sha256.txt'
        files = {n for n in names if n.startswith(runtime) and not n.endswith('/') and n != index}
        digests = {runtime + path: digest for digest, path in
                   (s.split('  ', 1) for s in archive.read(index).decode().splitlines())}
        check(files == digests.keys(), 'incomplete runtime manifest')
        for path, digest in digests.items():
            check(sha256(archive.read(path)).hexdigest() == digest, path)
        for version in ('5.17.0', '5.19.1'):
            check(runtime + f'jna/{version}/libjnidispatch.so' in names, version)
        for version in ('3.3.3', '3.4.1'):
            root = runtime + 'lwjgl/' + version + '/'
            for part in ('lwjgl.jar', 'lwjgl-vulkan.jar', 'lwjgl-vma.jar', 'lwjgl-spvc.jar',
                         'lwjgl-shaderc.jar', 'natives/arm64-v8a/liblwjgl.so',
                         'natives/arm64-v8a/libfreetype.so', 'natives/arm64-v8a/libshaderc.so'):
                check(root + part in names, root + part)
            with ZipFile(BytesIO(archive.read(root + f'lwjgl-{version}-merged-modules.jar'))) as jar:
                check('org/lwjgl/glfw/GLFW.class' in jar.namelist(), 'GLFW')
                if version == '3.4.1':
                    check(b'nativeNotifyLauncher' in jar.read('org/lwjgl/sdl/SDLInit.class'), 'SDL JNI')
                    check(b'nativeSetGrabbing' in jar.read('org/lwjgl/sdl/SDLMouse.class'), 'SDL mouse')
        print(f'PASS {len(files)} runtime components verified with SHA-256')
        for version in (8, 17, 21, 25):
            for part in ('bin-arm64.tar.xz', 'universal.tar.xz', 'version'):
                check(f'assets/components/jre-{version}/{part}' in names, (version, part))
        with tarfile.open(fileobj=BytesIO(archive.read('assets/components/jre-25/bin-arm64.tar.xz')), mode='r:xz') as tar:
            release = tar.extractfile('./release').read()
            check(b'JAVA_VERSION="25.' in release and b'OS_ARCH="aarch64"' in release, 'Java 25')
            check_elf(tar.extractfile('./lib/server/libjvm.so').read(), 'Java 25')
        shared = sorted(n for n in names if n.endswith('.so'))
        old_pages = [n for n in shared if not check_elf(archive.read(n), n)]
        print(f'PASS original controls, Java 25, SDL, Vulkan and {len(shared)} AArch64 ELF libraries')
        if old_pages:
            print(f'NOTE {len(old_pages)} shared objects have PT_LOAD alignment below 16 KiB')
    print('APK SHA-256', sha256(Path(apk).read_bytes()).hexdigest())

if __name__ == '__main__':
    main(sys.argv[1])
