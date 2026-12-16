"""Bake ambient occlusion and edge exposure into the 2.2 meshes. Requires numpy, embreex."""
from pathlib import Path
import struct
import sys
import numpy as np
from embreex.rtcore_scene import EmbreeScene
from embreex.mesh_construction import TriangleMesh

def load(path):
    blocks=[]
    with path.open('rb') as f:
        while header:=f.read(8):
            n,k=struct.unpack('<ii',header)
            verts=np.frombuffer(f.read(18*n),'<i2').reshape(n,9)
            faces=np.frombuffer(f.read(2*k),'<u2').reshape(-1,3)
            blocks.append((verts,faces))
    return blocks

def atlas(name,original):
    """Keep the central illustration on one island; use border art for accents."""
    verts=original.copy()
    x,y,z=verts[:,:3].T.astype('f')/16000
    u,v=verts[:,6:8].T.astype('f')/4096
    g=verts[:,8]
    if name=='studio.bin':
        # Leave space around the focal point on secondary islands.
        u[(g==1)&(x>.48)&(u<.52)]*=.63
        u[(g==1)&(x<0)]=.685+(x[(g==1)&(x<0)]+.49)*.84
    elif name=='studio22.bin':
        main=g==1
        u[main]=.5+.49*np.tanh((u[main]-.5)*1.83)
        v[main]=.04+.95*v[main]
        aux=g==2
        u[aux]=.025+.34*u[aux]
        v[aux]=.19+.72*v[aux]
    elif name=='studioawp.bin':
        u[g==1]=.055+.93*u[g==1]
        v[g==1]=.083+.89*v[g==1]
    elif name=='studiom4.bin':
        # Keep bands of unpainted enamel outside the primary graphic.
        aux=g==2
        u[aux]=.115+.86*u[aux]
        v[aux]=.04+.56*v[aux]
        low=(g==1)&(v>.97)
        u[low]=.7+.3*u[low]
        v[low]=.99-(v[low]-.97)*.65
    verts[:,6:8]=np.rint(np.stack([u,v],axis=1)*4096)
    return verts

def bake(path,out):
    blocks=load(path)
    vertices=np.concatenate([v for v,_ in blocks])
    offsets=np.cumsum([0]+[len(v) for v,_ in blocks])
    faces=np.concatenate([indices.astype('i')+int(base) for base,(_,indices) in zip(offsets,blocks)])
    points=vertices[:,:3].astype('f')/16000
    normals=vertices[:,3:6].astype('f')
    normals/=np.maximum(1,np.linalg.norm(normals,axis=1,keepdims=True))
    scene=EmbreeScene()
    model=TriangleMesh(scene,points,faces)
    # Cosine weighted visibility, plus grazing rays just below the tangent
    # plane. Convex edges have more open space on the latter hemisphere.
    origin=points+.00024*normals
    light=np.zeros(len(points))
    weight=np.zeros_like(light)
    edge=np.zeros_like(light)
    samples=np.zeros_like(light)
    for i in range(160):
        z=1-(2*i+1)/160
        r=np.sqrt(1-z*z)
        d=np.array([r*np.cos(i*2.39996323),r*np.sin(i*2.39996323),z],'f')
        cos=(normals*d).sum(axis=1)
        dirs=np.broadcast_to(d,points.shape).copy()
        hit=scene.run(origin,dirs,output=1)['tfar']
        visibility=np.minimum(1,hit/.075)**.55
        light+=visibility*cos.clip(0,1)
        weight+=cos.clip(0,1)
        grazing=(cos<-.10)&(cos>-.65)
        edge+=grazing*(hit>.004)
        samples+=grazing
    baked=np.stack([light/np.maximum(1,weight),edge/np.maximum(1,samples)],axis=1)
    print(path.name,len(vertices),np.percentile(baked,[5,50,95],axis=0))
    packed=(baked.clip(0,1)*255).round().astype('u1')
    with out.open('wb') as f:
        for start,(verts,indices) in zip(offsets,blocks):
            f.write(struct.pack('<ii',len(verts),indices.size))
            f.write(np.column_stack([atlas(path.name,verts).view('u1'),packed[start:start+len(verts)]]).tobytes())
            f.write(indices.tobytes())

if __name__=='__main__':
    for source in sorted(Path(sys.argv[1]).glob('studio*.bin')):
        bake(source,Path(sys.argv[2])/source.name)
