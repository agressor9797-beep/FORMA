"""From the repository root, run python3 art/pack_opening.py 0 /tmp/frames."""
from io import BytesIO
from pathlib import Path
from struct import pack
from sys import argv
from PIL import Image

variant=int(argv[1])
res=Path('app/src/main/res')
movie=('unseal','unseal22','unsealawp','unsealm4','unsealde','unsealk','unsealagents')[variant]
poster=('unseal_start','start22','startawp','startm4','startde','startk','startagents')[variant]
data=bytearray()
for n in range(40):
    frame=Image.open(Path(argv[2])/f'{n:02}.png')
    assert frame.size==(720,612)
    left,top,right,bottom=frame.getbbox()
    print(variant,n,left,top,right,bottom)
    buf=BytesIO()
    frame.save(buf,'WEBP',quality=91,method=5)
    blob=buf.getvalue()
    if not n:
        first=blob
    data.extend(pack('>I',len(blob)))
    data.extend(blob)
(res/'raw'/f'{movie}.bin').write_bytes(data)
(res/'drawable-nodpi'/f'{poster}.webp').write_bytes(first)
