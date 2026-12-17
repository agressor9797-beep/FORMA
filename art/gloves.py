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
tiles={'palm':(0,0,1024,1024,5),'finger':(0,1024,1024,384,5),
       'thumb':(0,1408,1024,640,5),'band':(1024,1024,1024,256,6),
       'pad':(1024,1280,512,768,7),'patch':(1536,1280,512,768,8),
       'sleeve':(1024,0,1024,1024,10),'leather':(80,60,205,256,6)}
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
    v,faces=grid(pos,tile)
    triangles.append(faces+sum(len(c) for c in chunks))
    chunks.append(v)

def finger(x,y,rz,i,reach=1):
    # Stagger the proximal joints and gradually curl each fingertip inwards.
    s=[1,1.108,1.065,.992][i]
    def q(u,z,r,dy=0):
        return (x+u,y+dy,z,r*s,r*.91*s)
    bend=[.07,.26,.17,.12][i]
    loft([q(1.3,-rz-.38,.28,-.05),q(.5,-rz-.47,.53),q(-.15,-rz-.39,.52),
          q(-.48,-rz*.73,.467),q(-.52,-rz*.03,.47),q(-.48,rz*.5,.436,.016),
          q(-.36,rz*.86,.462,.035),q(-.08,rz+.323,.45,.041),q(.19,rz+.41,.415,.018),
          q(.51,rz+.441,.435,.008),q(.93*reach,rz+.454,.412,.149*bend),
          q(1.36*reach,rz+.407,.42,.413*bend),q(1.68*reach,rz+.352,.391,.72*bend),
          q(1.88*reach,rz+.255,.312,.96*bend),q(2.02*reach,rz+.17,.061,bend)],
          (0,1,0),'finger',18,3,.84,0,.026)
    loft([q(-.54,rz+.34,.04),q(-.38,rz+.5,.24),q(-.12,rz+.60,.213),q(.061,rz+.62,.018)],
          (0,1,0),'pad',12,3,.7)

def wrist(start,end,ax):
    start,end=np.array(start),np.array(end)
    def section(t,r,d):return (*((1-t)*start+t*end),r,d)
    loft([section(t,r,d) for t,r,d in [(-.1,1.32,.72),(.18,1.56,1.12),(.39,1.49,1.085),
        (.59,1.42,1.1),(.89,1.51,1.07),(1.05,1.41,.99),(1.16,.65,.49),(1.18,.01,.01)]],ax,'leather',24)
    loft([section(t,r,d) for t,r,d in [(.22,1.5,1.07),(.255,1.625,1.184),(.32,1.66,1.22),
        (.48,1.62,1.23),(.69,1.61,1.19),(.76,1.59,1.16),(.795,1.45,1.0)]],ax,'band',32,3,.79)
    for t in [.30,.745]:
        loft([section(t+i*.017,1.644+r,1.186+r) for i,r in [(-1,0),(0,.045),(1,0)]],ax,'leather',28,2,.8)
    global seam
    seam=(start,end,np.array(ax))

def sleeve(origin,M,scale,tail):
    start,end,ax=seam
    shoulder=np.array(tail)
    p0=origin+scale*M@(start*.28+end*.72)
    initial=unit(M@(end-start))
    lateral=unit(np.cross(initial,M@ax))
    delta=shoulder-p0
    p1=p0+initial*min(1.97*scale,np.linalg.norm(delta)*.47)
    p2=p0+.63*delta+initial*scale*.72
    u=np.linspace(0,1,63)[:,None]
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
    for j,(at,d) in enumerate([(.143,.075),(.211,.13),(.295,.145),(.392,.106),(.475,.135),(.6,.089),(.784,.07)]):
        h=t-at-(.021+.006*j)*np.sin(a*2+j*3)-.015*np.cos(a*3+2*j)
        folds=folds+d*(.68+.32*np.cos(a+j))*(np.exp(-(h/.028)**2)-np.exp(-((h+.03)/.016)**2))
    wide=scale<.1
    flare=np.interp(u[:,0],[0,.045,.112,.156,.23,.4,.7,1],
        [.91,1.04,1.065,1.33,1.54,1.94,2.52,2.88] if wide else [.9,1.07,1.12,1.29,1.33,1.41,1.49,1.58])
    r=scale*flare[:,None,None]*(1+folds)
    pos=p[:,None]+r*(np.cos(a)*up[:,None]*1.57+np.sin(a)*side[:,None]*1.36)
    return grid(pos,'sleeve')

def grasp(width,depth,knife=False):
    # The palm is asymmetric, fuller under the index finger and tapering
    # from the padded metacarpals into the radial side of the wrist.
    loft([(-width-.35,-.11,-depth-.33,.74,.144),(-width,-.02,-depth-.421,1.72,.41),
          (-width+.52,.07,-depth-.548,1.9,.56),(.15,.16,-depth-.63,1.94,.665),
          (width-.28,.24,-depth-.602,1.93,.683),(width+.41,.18,-depth-.09,1.82,.964),
          (width+.87,-.105,-.18,1.66,1.193),(width+1.26,-.38,0,1.536,1.098),
          (width+1.62,-.65,.085,1.24,.933),(width+1.91,-.9,.06,.5,.5)],
          (0,1,0),'palm',32,4,.78,0,.022)
    for i in range(4):
        y=[1.49,.47,-.50,-1.36][i] if knife else [1.71,.644,-.295,-1.145][i]
        x=-width+[.04,.057,.058,.164][i]
        if i==0 and not knife:
            loft([(width,1.48,-depth-.48,.55,.49),(-.58,2.59,-depth-.6,.46,.43),
                  (-1.6,3.31,-depth-.45,.425,.42),(-2.39,3.79,-depth-.39,.39,.38),
                  (-3.19,4.27,-depth-.29,.341,.33),(-3.43,4.37,-depth-.25,.048,.045)],(0,1,0),'finger')
        else:finger(x,y,depth,i,[1,1.145,1.009,.832][i])
    # Thumb pad continues into the heel. The fingertip settles slightly
    # towards the weapon, keeping the outer contour free of straight runs.
    if not knife:
        # Rounded thenar pad in continuous contact with the grip.
        loft([(.66,-1.49,depth-.12,.13,.06),(.96,-.95,depth+.07,.72,.44),
              (1.33,-.408,depth+.264,1.05,.573),(1.61,.043,depth+.337,1.11,.591),
              (1.881,.38,depth+.286,.957,.47),(2.01,.71,depth+.26,.25,.16)],
              (0,1,0),'leather',22,4)
        h=.67
        loft([(width+1.75,-.53,.06,.63,.61),(width+1.14,-.27,.418,1.21,.86),
              (width+.686,.28,depth+.31,1.147,.71),(width+.34,1.038,depth+.547,.901,.653),
              (width-.065,1.461+h*.57,depth+.651,.754,.549),(.54,1.735+h,depth+.753,.614,.54),
              (.109,1.916+h,depth+.65,.523,.473),(-.188,1.887+h,depth+.587,.49,.448),
              (-.568,1.978+h,depth+.56,.501,.452),(-1.122,2.055+h,depth+.452,.452,.433),
              (-1.41,2.09+h,depth+.38,.372,.365),(-1.619,2.102+h,depth+.29,.063,.071)],
              (0,1,0),'thumb',24,4,.886,0,.021)
    if knife:
        # Rounded root of the thumb and a low profile pinched seam.
        loft([(width+.13,1.32,-depth-.54,.32,.24),(.22,1.607,-depth-.508,.53,.44),
              (-.18,1.812,-depth-.36,.485,.44),(-.54,2.095,-depth-.1,.402,.433),
              (-.619,2.36,.18,.318,.315),(-.55,2.49,.31,.057,.063)],
             (0,1,0),'thumb',16,4)
        for i in range(4):
            y=[1.37,.513,-.377,-1.191][i]
            x=-width+[.11,-.08,-.021,.18][i]
            r=[.404,.445,.422,.37][i]
            loft([(x-.215,y,-depth-.62,.103,.1),(x+.065,y,-depth-.84,r,.233),
                 (x+.473,y,-depth-1.071,r,.15),(x+.82,y,-depth-1.155,.275,.127),
                 (x+.97,y,-depth-1.14,.083,.061)],(0,1,0),'pad',18,3,.74)
        wrist((width+.80,-.265,-.25),(width+2.94,-1.62,-.13),(0,1,0))
    else:
        wrist((width+.63,-.31,-.15),(width+2.64,-1.832,.13),(0,1,0))

def support():
    loft([(-1.91,-1.18,.048,.11,.21),(-1.61,-1.36,.24,.65,1.12),
          (-.51,-1.52,.40,1.19,1.297),(.61,-1.418,.422,1.08,1.441),
          (1.42,-1.2,.29,.878,1.17),(1.73,-1.08,.12,.19,.49)],(0,1,0),'palm',30,4,.82,0,.022)
    for i in range(4):
        x=-1.52+i*.94
        h=1-abs(i-1)*.14
        loft([(x-.29,-1.95,.28,.375,.385),(x-.12,-1.53,-.85,.49,.45),(x,-.76,-1.26,.46,.45),
            (x+.06,.02,-1.21,.42,.43),(x+.08,h*.64,-1.16,.389,.39),(x+.13,h*.87,-.84,.348,.345),(x+.15,h*.95,-.53,.1,.09)],(1,0,0),'finger')
    loft([(1.31,-1.74,.81,.53,.58),(.61,-1.28,1.286,.891,.688),(-.18,-.71,1.45,.713,.62),
          (-.97,-.198,1.411,.555,.516),(-1.26,-.077,1.36,.453,.453),(-1.87,.042,1.29,.49,.45),
          (-2.46,.18,1.02,.424,.388),(-2.71,.207,.89,.06,.04)],(0,1,0),'thumb',22,4)
    wrist((-.25,-1.684,.498),(-.865,-3.968,1.043),(1,0,0))

def part(origin,scale,angle,mode,w=1.1,d=.72,tail=None):
    chunks.clear();triangles.clear()
    if mode=='support':support()
    else:grasp(w,d,mode=='knife')
    v=np.concatenate(chunks)
    a=np.deg2rad(angle)
    c,s=np.cos(a),np.sin(a)
    M=np.array([[c,-s,0],[s,c,0],[0,0,1]])
    if mode=='knife':
        twist=.25 if angle==-90 else .14
        c,s=np.cos(twist),np.sin(twist)
        M=M@np.diag([1,-1,-1])@np.array([[c,0,s],[0,1,0],[-s,0,c]])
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
        samples.extend([faces[:,0],faces.mean(axis=1),.5*(faces[:,0]+faces[:,1])])
    tree=cKDTree(np.concatenate(samples))
    y,x=np.mgrid[-.625:.625:160j,-1:1:256j]
    channels=[]
    for z in (-.088,0,.088):
        dist=tree.query(np.stack([x,y,np.full_like(x,z)],axis=2))[0]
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
    ('',(.408,-.031,-.024),.058,20,(-.331,.14,-.024)),
    ('m4',(.412,-.053,0),.057,25,(-.277,.112,0)),
    ('awp',(.465,-.047,-.019),.048,20,(-.18,.047,-.018))]:
    part(center,size,angle,'right',1.08,.61,(1.65,-1.21,.67))
    part(rest,size,0,'support',tail=(-1.20,-1.29,1.03))
    export(name)
part((.527,-.163,0),.182,20,'right',1.12,.63,(1.57,-1.02,.58))
export('22')
part((.516,-.166,0),.163,13,'right',1.16,.76,(1.57,-1.02,.58))
export('de')
for i in range(5):
    curved=i in [2,3]
    part((.30,.149,0) if curved else (.467,0,0),.140 if curved else .157,-106 if curved else -90,
        'knife',[.84,.69,1.,1.,1.16][i],.52,(1.65,-1.235,.60))
    export('k'+str(i))
