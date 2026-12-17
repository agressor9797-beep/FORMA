"""Render transparent catalog previews from the same GLSL and meshes as Android.
Requires moderngl, Pillow and numpy. Run from repository root with an output folder.
"""
import sys
import struct
from pathlib import Path
import moderngl as gl
import numpy as np
from PIL import Image

root=Path('app/src/main/res')
dest=Path(sys.argv[1])
dest.mkdir(exist_ok=True,parents=True)
ctx=gl.create_standalone_context(backend='egl')
def source(stage):
    code=(root/'raw'/f'studio_{stage}.glsl').read_text()
    if '--masks' in sys.argv and stage=='frag':
        code=code.replace("vec4(lit,1.)","vec4(damage,lit.gb,1.)")
    return '#version 120\n'+code.replace('precision mediump float;','').replace('mediump ','')
p=ctx.program(vertex_shader=source('vert'),fragment_shader=source('frag'))
def put(path,unit):
    img=Image.open(root/'drawable-nodpi'/f'{path}.jpg').convert('RGB')
    t=ctx.texture(img.size,3,img.tobytes())
    t.repeat_x=t.repeat_y=False
    t.build_mipmaps()
    t.use(unit)
    return t

def materials(b,i):
    if b==4:
        t=3 if i in (14,16,17,18) else 2
        return (int(i not in (0,2,4,6,7,10,12)),t,t),(.91 if i in (2,6,8,12,14,17,18,19) else .31 if i<8 else .62)
    if b==0:
        return (int(i not in [0,3,5,8]),int(i not in [0,2,4,8,11,15]),3 if i in [18,23,24,25] else 2),(.95 if i in [3,7,11,13,23,24,25] else .24 if i<10 else .62)
    if b==3:
        t=3 if i>=23 else 2
        return (int(i not in [0,3,5,7,9,13,15]),t,t),(.9 if i in [0,4,8,10,14,23,24] else .24 if i<10 else .62)
    t=3 if i==14 or (b==1 and i==13) else 2
    return (int(i not in [0,2,4,7,9]),t,t),(.9 if i in [0,3,6,14] else .24 if i<6 else .62)

def geometry(name):
    with open(root/'raw'/f'studio{name}.bin','rb') as f:
        while h:=f.read(8):
            nv,ni=struct.unpack('<ii',h)
            data=bytearray(f.read(nv*20))
            indices=f.read(ni*2)
            assert max(np.frombuffer(indices,dtype='<u2'))<nv
            yield ctx.vertex_array(p,[(ctx.buffer(data),'3i2 3i2 3i2 2f1','position','normal','surface','baked')],ctx.buffer(indices),index_element_size=2)

def pose(yaw,pitch):
    a,t=np.radians([yaw,pitch])
    c,s=np.cos(a),np.sin(a)
    M=np.array([[1,0,0,0],[0,np.cos(t),-np.sin(t),0],[0,np.sin(t),np.cos(t),0],[0,0,0,1]])@np.array([[c,0,s,0],[0,1,0,0],[-s,0,c,0],[0,0,0,1]])
    p['rotation'].write(M.T.astype('f4').tobytes())

mask=put('scuffs',1)
p['wearMap']=1
p['paint']=0
ctx.enable(gl.DEPTH_TEST)
def render(b,subset=None,yaw=5,pitch=-9,wear=0.,scale=2):
    mesh,paint,skin,count=[('','p','ak',26),('22','gpaint','gskin',15),('awp','apaint','askin',15),('m4','mpaint','mskin',25),('de','dpaint','dskin',20)][b]
    parts=list(geometry(mesh))
    w,h=[(1800,630),(1440,980),(1800,640),(1560,580),(1440,980)][b]
    fb=ctx.simple_framebuffer((w*scale,h*scale),components=4)
    fb.use()
    pose(yaw,pitch)
    p['wear']=wear
    p['framing']=(1.,w/h,0.,0.)
    for i in subset if subset!=None else range(count):
        tex=put(paint+str(i),0)
        p['material'],p['polish']=materials(b,i)
        p["eclipse"]=-1
        fb.clear()
        for vao in parts:vao.render()
        im=Image.frombytes('RGBA',fb.size,fb.read(components=4)).transpose(Image.Transpose.FLIP_TOP_BOTTOM)
        im=im.resize((w,h),Image.Resampling.LANCZOS)
        assert im.getbbox(),(b,i)
        if '--masks' in sys.argv:
            im.getchannel('R').save(dest/f'patina{b}.webp',quality=96,method=5)
        else:
            im.save(dest/f'{skin}{i}.webp',quality=96,method=5)
        tex.release()
    for part in parts:part.release()
    fb.release()
if __name__=='__main__' and '--knives' not in sys.argv:
    sample=[[1,21,25],[2,11,14],[0,11,14],[0,18,23],[2,18,19]]
    for b in ([4] if '--de' in sys.argv else range(5)):
        render(b,[0] if '--masks' in sys.argv else sample[b] if '--sample' in sys.argv else None,scale=1 if '--sample' in sys.argv else 2)

def knives():
    p['wear']=0.
    p['eclipse']=-1
    w=1480
    for kind in range(5):
        h=[510,484,784,784,484][kind]
        parts=list(geometry('k'+str(kind)))
        fb=ctx.simple_framebuffer((w*2,h*2),components=4)
        fb.use()
        pose(5,-9)
        p['framing']=(1.,w/h,0.,0.)
        for i in ([kind] if '--masks' in sys.argv else range(kind,15,5)):
            tex=put('kpaint'+str(i),0)
            p['material']=(1,3 if i>=12 else 2,2)
            p['polish']=.98 if i>=10 else .79 if i>=6 else .49
            p['film']=.82 if i>=10 else .36 if i>=6 else .08
            fb.clear()
            for vao in parts:vao.render()
            im=Image.frombytes('RGBA',fb.size,fb.read(components=4)).transpose(Image.Transpose.FLIP_TOP_BOTTOM)
            im=im.resize((w,h),Image.Resampling.LANCZOS)
            print(i,im.getbbox())
            if '--masks' in sys.argv:im.getchannel('R').save(dest/f'patinak{kind}.webp',quality=95)
            else:im.save(dest/f'kskin{i}.webp',quality=95)
            tex.release()
        for part in parts:part.release()
        fb.release()

if __name__=='__main__' and '--knives' in sys.argv: knives()
