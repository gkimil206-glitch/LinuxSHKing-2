import io, sys, tarfile
out = sys.argv[1]
with tarfile.open(out, 'w') as t:
    link = tarfile.TarInfo('x')
    link.type = tarfile.SYMTYPE
    link.linkname = '/tmp/lsk_outside_target'
    t.addfile(link)
    data = b'bocor'
    f = tarfile.TarInfo('x/evil.txt')
    f.size = len(data)
    t.addfile(f, io.BytesIO(data))
