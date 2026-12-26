#!/usr/bin/env python3
"""
Memeriksa semua library native arm64 di jniLibs.
Setiap library yang dibutuhkan (DT_NEEDED) harus ada di folder yang sama,
atau ada di daftar library sistem Android. Kalau tidak, build gagal dengan pesan jelas.
"""
import os, struct, sys

SYSTEM_LIBS = {'libc.so', 'libm.so', 'libdl.so', 'liblog.so', 'libandroid.so',
               'libstdc++.so', 'libc++_shared.so', 'libz.so', 'libOpenSLES.so',
               'ld-android.so', 'libnativehelper.so', 'libjnigraphics.so'}

def needed(path):
    d = open(path, 'rb').read()
    if d[:4] != b'\x7fELF' or d[4] != 2:
        raise ValueError(f'{path} bukan ELF 64-bit')
    if struct.unpack_from('<H', d, 18)[0] != 0xB7:
        raise ValueError(f'{path} bukan arm64 (aarch64)')
    shoff = struct.unpack_from('<Q', d, 0x28)[0]
    shentsize, shnum = struct.unpack_from('<HH', d, 0x3A)
    secs = [struct.unpack_from('<IIQQQQIIQQ', d, shoff + i * shentsize) for i in range(shnum)]
    libs = []
    for s in secs:
        if s[1] != 6:  # SHT_DYNAMIC
            continue
        strtab = secs[s[6]]
        for j in range(0, s[5], 16):
            tag, val = struct.unpack_from('<qQ', d, s[4] + j)
            if tag == 0:
                break
            if tag == 1:  # DT_NEEDED
                start = strtab[4] + val
                libs.append(d[start:d.index(b'\0', start)].decode())
    return libs

def main(folder):
    if not os.path.isdir(folder):
        print(f'ERROR: folder {folder} tidak ada'); return 1
    libs = sorted(f for f in os.listdir(folder) if f.endswith('.so') or '.so.' in f)
    if not libs:
        print('Tidak ada library di', folder); return 0
    present = set(os.listdir(folder))
    missing = []
    for name in libs:
        for dep in needed(os.path.join(folder, name)):
            if dep in SYSTEM_LIBS:
                continue
            if not dep.endswith('.so'):
                # Gradle hanya memaketkan berkas .so; nama seperti libx.so.2 tidak ikut APK
                missing.append((name, dep + ' (nama harus berakhiran .so, lihat scripts/patch_soname.py)'))
                continue
            if dep in present:
                continue
            missing.append((name, dep))
    for name in libs:
        print('OK   ' if not any(m[0] == name for m in missing) else 'GAGAL', name)
    if missing:
        print()
        for name, dep in missing:
            print(f'ERROR: {name} butuh {dep}, tapi {dep} tidak ada di {folder}')
        print('Tambahkan library tersebut (arm64) ke folder itu, atau build akan gagal saat dijalankan.')
        return 1
    print('Semua dependensi native lengkap.')
    return 0

if __name__ == '__main__':
    folder = sys.argv[1] if len(sys.argv) > 1 else 'app/src/main/jniLibs/arm64-v8a'
    sys.exit(main(folder))
