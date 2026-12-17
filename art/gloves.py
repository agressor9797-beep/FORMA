"""Generate the original FORMA inspection gloves in model space.
Run from the root with numpy, scipy and embreex. Geometry is cosmetic game art.
"""
import numpy as np
from pathlib import Path
import struct
from scipy.interpolate import PchipInterpolator
from embreex.rtcore_scene import EmbreeScene
from embreex.mesh_construction import TriangleMesh

raw=Path('app/src/main/res/raw')
def unit(a):
    return a/np.maximum(np.linalg.norm(a,axis=-1,keepdims=True),1e-8)
def loft(control,axis,mat,n=12,steps=2,power=.85,crinkle=0):
    # Transport cross sections along the palm, digits and fabric folds.
    count=(len(control)-1)*steps+1
    strip=PchipInterpolator(np.arange(len(control)),control)(np.linspace(0,len(control)-1,count))
    line=strip[:,:3]
    normal=unit(np.gradient(line,axis=0))
    side=unit(np.cross(normal,axis))
    up=np.cross(side,normal)
    angle=np.linspace(0,2*np.pi,n+1)[None,:,None]
    def shape(x):return np.sign(x)*abs(x)**power
    a,b=shape(np.cos(angle)),shape(np.sin(angle))
    drift=1+crinkle*np.sin(3*angle+np.arange(count)[:,None,None]*.85)
    v=line[:,None,:]+drift*(a*up[:,None]*strip[:,None,3:4]+b*side[:,None]*strip[:,None,4:5])
    along=np.gradient(v,axis=0)
    around=np.gradient(v,axis=1)
    around[:,-1]=around[:,0]=v[:,1]-v[:,-2]
    norm=unit(np.cross(around,along))
    t=np.cumsum(np.linalg.norm(np.gradient(line,axis=0),axis=1))
    u=np.broadcast_to(t[:,None],(count,n+1))
    w=np.broadcast_to(angle[:,:,0]*np.mean(strip[:,3:]),(count,n+1))
    mesh=np.concatenate([v,norm,u[:,:,None],w[:,:,None],np.full_like(w[:,:,None],mat)],axis=2)
    offset=sum(len(i) for i in chunks)
    chunks.append(mesh.reshape(-1,9))
    base=np.arange(count*(n+1)).reshape(count,n+1)[:-1,:-1].ravel()
    triangles.append((base[:,None]+[0,1,n+1,1,n+2,n+1]+offset).reshape(-1,3))

def cord(points,r,axis,mat=6):
    loft([(*q,r,r) for q in points],axis,mat,6,1,1)

def finger(x,y,rz,i,reach=1):
    # Three phalanges, reinforcements, joint grooves and contrast stitching.
    s=[1.,1.06,1.04,.93][i]
    def node(dx,z,r,dy=0):
        return (x+dx,y+dy,z,r*s,r*.94*s)
    curve=[node(1,-rz-.26,.32),node(.16,-rz-.32,.49),node(-.28,-rz-.28,.48),
        node(-.52,-rz*.71,.445),node(-.55,-rz*.17,.46),node(-.55,.02,.405),
        node(-.54,rz*.29,.44),node(-.45,rz*.82,.455),node(-.21,rz+.24,.445),
        node(.11,rz+.38,.38),node(.24,rz+.40,.406),node(.81*reach,rz+.40,.42,.015),
        node(1.44*reach,rz+.38,.411,.052),node(1.83*reach,rz+.31,.325,.105),
        node(2.01*reach,rz+.28,.035,.15)]
    loft(curve,(0,1,0),5,14,2,.81)
    loft([node(-.79,-.56,.04),node(-.86,-.38,.29),node(-.90,-.05,.31),node(-.87,.32,.28),node(-.8,.46,.05)],(0,1,0),6,10,2,.72)
    loft([node(-.50,rz+.45,.065),node(-.30,rz+.58,.255),node(-.12,rz+.67,.278),node(.11,rz+.69,.076)],(0,1,0),7,10,2,.67)
    cord([(x-.5,y+.28*s,rz+.32),(x-.24,y+.335*s,rz+.53),(x+.18,y+.29*s,rz+.64),(x+.68*reach,y+.26*s-.035,rz+.655),(x+1.04*reach,y+.18*s-.075,rz+.602)],.021,(0,1,0),8)
    for dx in [.42,.59,.76]:
        cord([(x+dx*reach,y-.208*s,rz+.39+.29*s),(x+dx*reach,y,rz+.39+.39*s),(x+dx*reach,y+.17*s,rz+.39+.33*s)],.035,(1,0,0),6)

def wrist(start,end,ax):
    start,end=np.array(start),np.array(end)
    def section(t,r,d):return (*((1-t)*start+t*end),r,d)
    loft([section(t,r,d) for t,r,d in [(0,1.52,1.12),(.25,1.58,1.08),(.39,1.5,1.05),(.58,1.39,1.02),(.88,1.42,1.05),(1,1.36,1.)]],ax,5,20)
    loft([section(t,r,d) for t,r,d in [(.37,1.42,1.01),(.40,1.58,1.15),(.47,1.63,1.18),(.83,1.57,1.17),(.9,1.47,1.05)]],ax,6,20,2,.73)
    for t,m in [(.48,8),(.74,9),(.80,8)]:
        loft([section(t+i*.015,1.63-t*.06+r,1.17+r) for i,r in [(-1,0),(0,.035),(1,0)]],ax,m,20,1,.73)
    # Seal the wrist under the sleeve before bending the forearm.
    loft([section(t,r,d) for t,r,d in [(.79,1.49,1.03),(1.04,1.36,1.04),(1.16,.65,.49),(1.18,.01,.01)]],ax,5,20)
    global seam
    seam=(start,end,np.array(ax))

def sleeve(origin,M,scale,tail):
    start,end,ax=seam
    shoulder=np.array(tail)
    p0=origin+scale*M@(start*.21+end*.79)
    initial=unit(M@(end-start))
    lateral=unit(np.cross(initial,M@ax))
    delta=shoulder-p0
    p1=p0+initial*min(1.63*scale,np.linalg.norm(delta)*.42)
    p2=p0+.65*delta+initial*scale*.72
    u=np.linspace(0,1,39)[:,None]
    p=(1-u)**3*p0+3*u*(1-u)**2*p1+3*u**2*(1-u)*p2+u**3*shoulder
    direction=unit(np.gradient(p,axis=0))
    direction[0]=initial
    up=unit(np.cross(lateral,direction))
    side=np.cross(direction,up)
    a=np.linspace(0,2*np.pi,27)[None,:,None]
    folds=np.sin(u[:,:,None]*38+np.sin(2*a)*1.8+a)*.052+np.cos(8*a+u[:,:,None]*4)*.03
    flare=np.interp(u[:,0],[0,.03,.08,.23,.55,1],[.85,.94,1.01,1.08,1.29,1.43 if scale>.1 else 2.0])
    r=scale*flare[:,None,None]*(1+folds)
    pos=p[:,None]+r*(np.cos(a)*up[:,None]*1.51+np.sin(a)*side[:,None]*1.30)
    normals=unit(np.cross(np.gradient(pos,axis=1),np.gradient(pos,axis=0)))
    uv=np.zeros_like(pos)
    uv[:,:,0]=u*12
    uv[:,:,1]=a[:,:,0]*1.6
    uv[:,:,2]=10
    base=np.arange(len(u)*27).reshape(-1,27)[:-1,:-1].ravel()
    return np.concatenate([pos,normals,uv],axis=2).reshape(-1,9),(base[:,None]+[0,1,27,1,28,27]).reshape(-1,3)

def grasp(width,depth,knife=False):
    # Palm wraps from the knuckle line to the thumb saddle.
    loft([(-width-.36,-.14,-depth-.26,.65,.12),(-width,-.04,-depth-.31,1.72,.39),
          (0,0,-depth-.47,1.86,.55),(width-.21,.06,-depth-.6,1.92,.68),
          (width+.4,.05,-depth*.77,1.9,1.03),(width+.91,-.12,-.22,1.75,1.22),
          (width+1.48,-.39,.06,1.51,1.08),(width+1.92,-.61,.12,1.23,.93)],
          (0,1,0),5,22,3,.83)
    for i in range(4):
        y=[1.43,.47,-.45,-1.30][i]
        x=-width+[.04,0,.03,.19][i]
        if i==0 and not knife:
            loft([(width,1.48,-depth-.49,.53,.49),(-.58,1.72,-depth-.62,.475,.43),
                  (-1.6,1.75,-depth-.50,.405,.42),(-2.39,3.48,-depth-.34,.38,.38),
                  (-3.19,3.91,-depth-.29,.34,.33),(-3.43,4.0,-depth-.25,.07,.07)],(0,1,0),5)
        else:finger(x,y,depth,i,[1,1,.94,.8][i])
    pre=len(chunks)
    # Sculpted thumb and thenar pad.
    loft([(width+1.65,-.48,.06,1.16,.85),(width+1.1,.10,.41,1.31,1.02),
          (width+.67,.7,depth+.20,1.01,.71),(width+.21,1.22,depth+.51,.73,.60),
          (width-.28,1.54,depth+.71,.62,.56),(.23,1.79,depth+.89,.545,.49),
          (-.11,1.87,depth+.89,.479,.445),(-.51,1.92,depth+.86,.493,.43),
          (-1.12,2.0,depth+.72,.431,.41),(-1.39,2.03,depth+.65,.32,.36),(-1.54,2.04,depth+.6,.08,.08)],
          (0,1,0),5,18,3,.86)
    loft([(width+.04,1.65,depth+.89,.19,.12),(.79,1.79,depth+1.07,.38,.15),
          (.44,1.92,depth+1.21,.34,.17),(.12,1.99,depth+1.25,.10,.06)],(0,1,0),7,12)
    if not knife:
        for chunk in chunks[pre:]:
            chunk[:,1]+=.83*np.clip((width+1.5-chunk[:,0])/2.3,0,1)
        for i in range(3):
            x=width+.1+i*.16
            cord([(x-.20,2.28-.153*i,depth+1.06),(x,2.09-.153*i,depth+.97),
                  (x+.13,1.89-.153*i,depth+.90)],.049,(1,0,0),6)
    if knife:
        for i in range(4):
            y=1.34-i*.885
            loft([(-width-.21,y,-depth-.61,.19,.085),(-width+.07,y,-depth-.81,.39,.2),
                 (-width+.43,y,-depth-.96,.398,.18),(-width+.68,y,-depth-1.0,.285,.145),
                 (-width+.81,y,-depth-.96,.06,.05)],(0,1,0),7,14,2,.69)
            for x in [.07,.24,.41]:
                cord([(-width+x,y-.23,-depth-1.0-.29*x),(-width+x,y,-depth-1.028-.29*x),
                      (-width+x,y+.23,-depth-1.0-.29*x)],.038,(1,0,0),6)
        # Embossed leather back panel and three amber inlays.
        loft([(-.19,0,-depth-1.01,1.08,.04),(.11,0,-depth-1.10,1.59,.094),
              (.77,.01,-depth-1.235,1.51,.1),(1.15,.01,-depth-1.164,1.08,.06),
              (1.29,.01,-depth-1.071,.20,.02)],(0,1,0),6,20,2,.62)
        for i in range(3):
            y=(i-1)*.26
            cord([(.23,y+.1,-depth-1.221),(.55,y,-depth-1.316),(.8,y-.1,-depth-1.338)],.052,(0,1,0),9)
        wrist((width+.94,-.09,-.19),(width+3.1,-.68,.04),(0,1,0))
    else:
        wrist((width+.91,-.32,-.12),(width+2.73,-1.58,.18),(0,1,0))

def support():
    loft([(-2.44,-1.19,.06,.24,.71),(-1.94,-1.26,.19,.64,1.24),
          (-.68,-1.52,.38,1.05,1.44),(.68,-1.5,.41,1.02,1.32),
          (1.43,-1.27,.23,.87,1.15),(1.83,-1.13,.0,.35,.64)],(0,1,0),5,18)
    for i in range(4):
        x=-1.52+i*.94
        h=1-abs(i-1)*.14
        loft([(x-.29,-1.95,.28,.375,.385),(x-.12,-1.53,-.85,.49,.45),(x,-.76,-1.26,.46,.45),
            (x+.06,.02,-1.21,.42,.43),(x+.08,h*.64,-1.16,.389,.39),(x+.13,h*.87,-.84,.348,.345),(x+.15,h*.95,-.53,.1,.09)],(1,0,0),5)
    loft([(.96,-1.52,.79,.69,.65),(.49,-.95,1.15,.82,.71),(-.28,-.52,1.38,.61,.58),
          (-.94,-.14,1.39,.51,.5),(-1.26,-.03,1.36,.44,.47),(-1.87,.09,1.29,.49,.45),
          (-2.46,.13,1.04,.44,.4),(-2.71,.14,.95,.18,.19)],(0,1,0),5,16)
    cord([(.65,-1.35,1.71),(.19,-.75,1.91),(-.73,-.28,1.91),(-1.41,-.24,1.77),(-2.1,-.18,1.57)],.033,(0,1,0),8)
    wrist((-.52,-1.46,.52),(-1.16,-3.64,.95),(1,0,0))

def part(origin,scale,angle,mode,w=1.1,d=.72,tail=None):
    chunks.clear();triangles.clear()
    if mode=='support':support()
    else:grasp(w,d,mode=='knife')
    v=np.concatenate(chunks)
    a=np.deg2rad(angle)
    c,s=np.cos(a),np.sin(a)
    M=np.array([[c,-s,0],[s,c,0],[0,0,1]])
    if mode=='knife':M=M@np.diag([1,-1,-1])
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
            for i in range(56):
                z=1-(2*i+1)/56
                r=np.sqrt(1-z*z)
                d=np.array([r*np.cos(i*2.39996323),r*np.sin(i*2.39996323),z],'f')
                q=(normal*d).sum(axis=1).clip(0,1)
                hit=scene.run(origin,np.broadcast_to(d,origin.shape).copy(),output=1)['tfar']
                light+=q*np.minimum(1,hit/.14)**.72
                weight+=q
            ao=np.rint(light/np.maximum(1,weight)*255)
            v[:,:6]*=16000
            v[:,6:8]*=2048
            assert np.max(abs(v))<32767,(name,v.max(axis=0),v.min(axis=0))
            f.write(struct.pack('<ii',len(v),indices.size))
            f.write(np.column_stack([v.round().astype('<i2').view('u1'),ao,np.zeros(len(v))]).astype('u1').tobytes())
            f.write(indices.astype('<u2').tobytes())
    meshes.clear()

chunks=[];triangles=[];meshes=[]
for name,center,size,angle,rest in [
    ('',(.408,-.047,-.024),.054,20,(-.331,.14,-.024)),
    ('m4',(.412,-.067,0),.052,25,(-.277,.112,0)),
    ('awp',(.465,-.047,-.019),.043,20,(-.18,.047,-.018))]:
    part(center,size,angle,'right',1.14,.65,(1.34,-1.44,.52))
    part(rest,size,0,'support',tail=(-1.2,-1.46,.75))
    export(name)
part((.515,-.198,0),.177,22,'right',1.21,.60,(1.59,-1.21,.38))
export('22')
part((.53,-.21,0),.154,12,'right',1.28,.78,(1.59,-1.21,.38))
export('de')
for i in range(5):
    curved=i in [2,3]
    part((.306,.157,0) if curved else (.45,0,0),.134 if curved else .166,-111 if curved else -90,
        'knife',[.84,.69,1.,1.,1.16][i],.52,(1.12,-1.62,.36))
    export('k'+str(i))
