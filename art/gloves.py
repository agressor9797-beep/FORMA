"""Rebuild FORMA field gloves from the repository root with numpy, scipy, Pillow and embreex."""
import numpy as np
from pathlib import Path
import struct
from scipy.interpolate import CubicSpline
from embreex.rtcore_scene import EmbreeScene
from embreex.mesh_construction import TriangleMesh

raw=Path('app/src/main/res/raw')
def unit(a):
    return a/np.maximum(np.linalg.norm(a,axis=-1,keepdims=True),1e-8)

# Atlas rectangles in source pixels. The seam runs on the inside of a panel.
tiles={'band':(8,8,900,216,6),'sleeve':(1356,1392,688,652,10),
       'heel':(647,289,152,145,6)}
def grid(pos,tile):
    rows,cols=pos.shape[:2]
    around=np.gradient(pos,axis=1)
    around[:,0]=around[:,-1]=pos[:,1]-pos[:,-2]
    along=np.gradient(pos,axis=0)
    normals=unit(np.cross(around,along))
    tangents=unit(along)
    x,y,w,h,mat=tiles[tile]
    uv=np.zeros_like(pos)
    uv[:,:,0]=np.linspace(x+6,x+w-6,rows)[:,None]/2048
    uv[:,:,1]=np.linspace(y+6,y+h-6,cols)/2048
    if tile=='band':
        uv[:,:,0]=np.linspace(x+6,x+w-6,cols)/2048
        uv[:,:,1]=np.linspace(y+6,y+h-6,rows)[:,None]/2048
    uv[:,:,2]=mat
    base=np.arange(rows*cols).reshape(rows,cols)[:-1,:-1].ravel()
    return np.concatenate([pos,normals,uv,tangents],axis=2).reshape(-1,12),(base[:,None]+[0,1,cols,1,cols+1,cols]).reshape(-1,3)
def loft(control,axis,tile,n=18,steps=3,power=.84,phase=0,fold=0):
    count=(len(control)-1)*steps+1
    strip=CubicSpline(np.arange(len(control)),control,bc_type='natural')(np.linspace(0,len(control)-1,count))
    line=strip[:,:3]
    normal=unit(np.gradient(line,axis=0))
    side=unit(np.cross(normal,axis))
    up=np.cross(side,normal)
    angle=np.linspace(0,2*np.pi,n+1)[None,:,None]+phase
    def shape(x):return np.sign(x)*abs(x)**power
    a,b=shape(np.cos(angle)),shape(np.sin(angle))
    t=np.linspace(0,1,count)[:,None,None]
    drift=1+fold*(.5*np.sin(7*angle+31*t)+.7*np.sin(54*t+2*angle+2*np.sin(3*angle)))
    pos=line[:,None,:]+drift*(a*up[:,None]*strip[:,None,3:4]+b*side[:,None]*strip[:,None,4:5])
    if tile=='band':
        # The fastening tab overlaps the elastic band on its wide faces.
        relief=np.clip(1.7*(abs(b)-.37),0,1)*np.sin(np.pi*t)**.65
        pos+=.106*relief*b*side[:,None]
    v,faces=grid(pos,tile)
    triangles.append(faces+sum(len(c) for c in chunks))
    chunks.append(v)


def wrist(start,end,ax):
    start,end=np.array(start),np.array(end)
    def section(t,r,d):return (*((1-t)*start+t*end),r,d)
    loft([section(t,r,d) for t,r,d in [(-.1,1.32,.72),(.18,1.56,1.12),(.39,1.49,1.085),
        (.59,1.42,1.1),(.89,1.294,.915),(1.05,1.06,.795),(1.16,.65,.49),(1.18,.01,.01)]],ax,'heel',24)
    loft([section(t,r,d) for t,r,d in [(.18,1.5,1.07),(.225,1.595,1.168),(.29,1.643,1.22),
        (.48,1.62,1.23),(.71,1.61,1.19),(.796,1.59,1.16),(.822,1.45,1.0)]],ax,'band',48,4,.86)
    for t in [.241,.798]:
        loft([section(t+i*.017,1.601+r,1.183+r) for i,r in [(-1,0),(0,.045),(1,0)]],ax,'heel',36,2,.86)
    global seam
    seam=(start,end,np.array(ax))

def sleeve(origin,M,scale,tail):
    start,end,ax=seam
    shoulder=np.array(tail)
    p0=origin+scale*M@(start*.215+end*.785)
    initial=unit(M@(end-start))
    lateral=unit(np.cross(initial,M@ax))
    delta=shoulder-p0
    p1=p0+initial*min(2.15*scale,np.linalg.norm(delta)*.535)
    p2=p0+.63*delta+initial*scale*.72
    u=np.linspace(0,1,73)[:,None]
    p=(1-u)**3*p0+3*u*(1-u)**2*p1+3*u**2*(1-u)*p2+u**3*shoulder
    direction=unit(np.gradient(p,axis=0))
    direction[0]=initial
    up=unit(np.cross(lateral,direction))
    side=np.cross(direction,up)
    a=np.linspace(0,2*np.pi,37)[None,:,None]
    t=u[:,:,None]
    # Bias-cut fabric gathers under the cuff. Vary both the spacing and depth
    # of each diagonal pleat and interrupt it at the inside of the elbow.
    folds=.024*np.sin(9*a+8*t)+.031*np.cos(5*a+11*t)
    for j,(at,d) in enumerate([(.157,.09),(.218,.125),(.293,.102),(.387,.133),(.486,.084),(.62,.096),(.781,.076)]):
        h=t-at-(.013+.005*j)*np.sin(a*2+j*3)-.015*np.cos(a*3+2*j)
        folds=folds+d*(.68+.32*np.cos(a+j))*(np.exp(-(h/.028)**2)-np.exp(-((h+.03)/.016)**2))
    wide=scale<.1
    flare=np.interp(u[:,0],[0,.045,.112,.156,.23,.4,.7,1],
        [.78,.958,1.09,1.32,1.58,1.82,2.34,2.61] if wide else [.856,.965,1.05,1.153,1.26,1.38,1.49,1.58])
    r=scale*flare[:,None,None]*(1+folds)
    pos=p[:,None]+r*(np.cos(a)*up[:,None]*1.57+np.sin(a)*side[:,None]*1.36)
    return grid(pos,'sleeve')


from rig import glove

def part(origin,scale,angle,mode,w=1.1,d=.72,tail=None):
    chunks.clear();triangles.clear()
    a=np.deg2rad(angle)
    c,s=np.cos(a),np.sin(a)
    M=np.array([[c,-s,0],[s,c,0],[0,0,1.]])
    if mode=='knife':
        M=M@np.diag([1,-1,-1])
    if mode=='support':
        M=np.array([[0.,-1,0],[0,0,1],[1,0,0]])
    if mode=='support':
        wrist((2.10,.13,-1.43),(3.04,.73,-2.82),(0,1,0))
    elif mode=='knife':
        wrist((2.56,-.49,-.36),(4.36,-1.29,.34),(0,1,0))
    else:
        wrist((2.33,-.57,.14),(3.97,-1.76,.81),(0,1,0))
    v,faces=glove(w,d,mode,seam,angle)
    if mode=='support':faces=faces[:,::-1]
    triangles.append(faces+sum(len(c) for c in chunks))
    chunks.append(v)
    v=np.concatenate(chunks)
    v[:,9:]=v[:,9:]@M.T
    v[:,:3]=origin+scale*(v[:,:3]@M.T)
    v[:,3:6]=v[:,3:6]@M.T
    cloth,faces=sleeve(origin,M,scale,tail)
    meshes.append((np.vstack([v,cloth]),np.vstack([np.concatenate(triangles),faces+len(v)])))

def export(name):
    with open(raw/('studio'+name+'.bin'),'rb') as f:
        solids=[]
        while h:=f.read(8):
            n,k=struct.unpack('<ii',h)
            vertices=np.frombuffer(f.read(n*20),'<i2').reshape(n,10)
            solids.append((vertices[:,:3]/16000,np.frombuffer(f.read(k*2),'<u2').reshape(-1,3)))
    # Sample contact falloff in three depth planes for the held weapon shader.
    from scipy.spatial import cKDTree
    from PIL import Image
    samples=[]
    for v,ix in meshes:
        faces=v[:,:3][ix]
        samples.append(v[:,:3])
    tree=cKDTree(np.concatenate(samples))
    y,x=np.mgrid[-.625:.625:160j,-1:1:256j]
    channels=[]
    for z in (-.088,0,.088):
        dist=tree.query(np.stack([x,y,np.full_like(x,z)],axis=2),distance_upper_bound=.28,eps=.035)[0]
        channels.append(np.exp(-dist/(.068 if name in ('22','de') or name.startswith('k') else .035)))
    Image.fromarray((np.stack(channels,-1)*255).astype('uint8')).save(
        raw.parent/'drawable-nodpi'/('contact'+name+'.png'))
    allparts=meshes+solids
    points=np.concatenate([v[:,:3] for v,i in allparts]).astype('f')
    faces=np.concatenate([i.astype('i')+int(base) for base,(_,i) in zip(np.cumsum([0]+[len(v) for v,_ in allparts]),allparts)])
    scene=EmbreeScene()
    model=TriangleMesh(scene,points,faces)
    with open(raw/('glove'+name+'.bin'),'wb') as f:
        for v,indices in meshes:
            normal=v[:,3:6].astype('f')
            origin=v[:,:3].astype('f')+.00025*normal
            light=np.zeros(len(v));weight=np.zeros(len(v))
            for i in range(72):
                z=1-(2*i+1)/72
                r=np.sqrt(1-z*z)
                d=np.array([r*np.cos(i*2.39996323),r*np.sin(i*2.39996323),z],'f')
                q=(normal*d).sum(axis=1).clip(0,1)
                hit=scene.run(origin,np.broadcast_to(d,origin.shape).copy(),output=1)['tfar']
                light+=q*np.minimum(1,hit/.14)**.72
                weight+=q
            ao=np.rint(light/np.maximum(1,weight)*255)
            # Reconstruct the tangent from an angle in the vertex shader.
            ref=np.zeros_like(normal)
            ref[:,2]=1
            ref[abs(normal[:,2])>.94]=(0,1,0)
            a=unit(np.cross(ref,normal))
            b=np.cross(normal,a)
            angle=np.arctan2(np.sum(b*v[:,9:],axis=1),np.sum(a*v[:,9:],axis=1))
            packed=np.rint((angle/(2*np.pi)+.5)*255)
            v=v[:,:9]
            v[:,:6]*=16000
            v[:,6:8]*=4096
            assert np.max(abs(v))<32767,(name,v.max(axis=0),v.min(axis=0))
            f.write(struct.pack('<ii',len(v),indices.size))
            f.write(np.column_stack([v.round().astype('<i2').view('u1'),ao,packed]).astype('u1').tobytes())
            f.write(indices.astype('<u2').tobytes())
    meshes.clear()

chunks=[];triangles=[];meshes=[]
for name,center,size,angle,rest in [
    ('',(.408,-.042,-.011),.056,13,(-.331,.108,-.024)),
    ('m4',(.412,-.056,0),.056,17,(-.277,.08,0)),
    ('awp',(.469,-.077,.002),.046,-9,(-.18,.009,-.005))]:
    part(center,size,angle,'right',1.08,.61,(1.715,-1.26,.68))
    part(rest,size,0,'support',.96,1.,tail=(-1.20,-1.29,1.03))
    export(name)
part((.533,-.168,0),.166,16,'right',1.12,.63,(1.57,-1.31,.71))
export('22')
part((.516,-.186,0),.159,12,'right',1.16,.76,(1.57,-1.31,.71))
export('de')
for i in range(5):
    curved=i in [2,3]
    part((.30,.149,0) if curved else (.467,0,0),.132 if curved else .139,-106 if curved else -90,
        'knife',[.84,.69,1.,1.,1.16][i],.52,(1.48,-1.53,.81))
    export('k'+str(i))
