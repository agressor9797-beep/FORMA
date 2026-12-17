"""Original display meshes for FORMA. Requires shapely, mapbox-earcut and numpy.
python3 art/edge.py /tmp/mesh && python3 art/bake_studio.py /tmp/mesh app/src/main/res/raw
"""
from shapely import Point,Polygon,LineString,box,orient_polygons
import mapbox_earcut as ear
import sys,struct
from pathlib import Path
import numpy as np
from math import sin,cos,pi

out=Path(sys.argv[1])
out.mkdir(exist_ok=True,parents=True)
def circle(x,y,r,n=10):return Point(x,y).buffer(r,quad_segs=n)
def path(points,r):return LineString(points).buffer(r,quad_segs=5)
def roundoff(shape,r):return shape.buffer(-r,quad_segs=4).buffer(r,quad_segs=4)
def loops(poly):return [np.array(r.coords)[:-1] for r in [poly.exterior,*poly.interiors]]
def tri(t,g):
    a,b,c=np.array(t)
    v=np.cross(b-a,c-a)
    length=np.linalg.norm(v)
    if length<1.e-9:return
    nx,ny,nz=v/length
    for x,y,z in (a,b,c):
        if g==1 and x<0: u,v=.08+.84*(x+1),.5-y*(.95 if kind in (2,3) else 2.45)
        else:u,v=.05+.91*x,.5-y*1.65
        p=tuple(round(q*16000) for q in (x,y,z,nx,ny,nz))+(round(u*4096),round(v*4096),g)
        ids.append(vertices.setdefault(p,len(vertices)))
def face(a,b,c,g):
    tri((a,b,c),g)
    tri([(x,y,-z) for x,y,z in (c,b,a)],g)
def cap(poly,z,g):
    if poly.is_empty:return
    if poly.geom_type!='Polygon':
        for p in poly.geoms:cap(p,z,g)
        return
    rings=loops(poly)
    coords=np.concatenate(rings)
    idx=ear.triangulate_float64(coords,np.cumsum(list(map(len,rings)),dtype='uint32'))
    xyz=[(x,y,z(x,y)) for x,y in coords]
    for i,j,k in idx.reshape(-1,3):face(xyz[i],xyz[j],xyz[k],g)
def slab(shape,height,g,bevel=.004,base=0):
    shape=orient_polygons(shape.simplify(.0004))
    if shape.is_empty:return
    if shape.geom_type!='Polygon':
        for p in shape.geoms:slab(p,height,g,bevel,base)
        return
    edge=height-bevel*.7
    inner=shape.buffer(-bevel,quad_segs=2).simplify(.00025)
    cap(inner,lambda x,y:height,g)
    cap(shape-inner,lambda x,y:edge if shape.boundary.distance(Point(x,y))<.00002 else height,g)
    for ring in loops(shape):
        for (x,y),(u,v) in zip(ring,np.roll(ring,-1,axis=0)):
            face((x,y,base),(u,v,base),(x,y,edge),g)
            face((x,y,edge),(u,v,base),(u,v,edge),g)
def pin(x,y,z,r=.026):
    for j,(scale,g) in enumerate([(1,0),(.82,3),(.55,4)]):
        slab(circle(x,y,r*scale,5),z+.003*j,g,.001,z-.006+j*.003)
    slab(circle(x,y,.32*r,2),z+.007,0,.0004,z+.006)
def flush():
    assert 0<len(vertices)<65536,len(vertices)
    file.write(struct.pack('<ii',len(vertices),len(ids)))
    file.write(np.array(list(vertices),'<i2').tobytes())
    file.write(np.array(ids,'<u2').tobytes())
    vertices.clear();ids.clear()
def blade(k):
    # A sequence of cross sections from point to heel, with a bright cutting bevel.
    sections=[]
    for i in range(65):
        t=i/64
        if k in (2,3):
            bend=.58 if k==2 else 1.24
            a=bend*(1-t)
            x=-.08-.86*sin(a)/sin(bend)
            y=.22-(.46 if k==2 else .64)*(1-cos(a))/(1-cos(bend))+.065*sin(pi*t)
            h=(.176 if k==2 else .128)*min(1,.018+2.35*t**.81)*(1-.18*t)
            if k==2:h-=.023*max(0,sin(17*pi*t))**2 if .45<t<.87 else 0
            dx=(-.88 if k==2 else -.74)*sin(a)
            dy=cos(a)
        else:
            x=-.956+.93*t;y=0
            dx=0;dy=1
            if k==0:
                h=.116*min(1,.015+2.99*t**.81)
                y=.045*(1-t)**5+.009*sin(t*pi)
                if .49<t<.86:h-=.015*max(0,sin(66*pi*t))**2
            elif k==1:h=.070*(.025+sin(t*pi*.5)**.77)
            else:
                h=(.119-.039*t)*min(1,.02+3.1*t**.88)
                y=.088*(1-t)**5+.018*sin(2*pi*t)
        z=.025*min(1,.08+5*t)
        profile=[(-1,.03),(-.935,.25),(-.22,1),(.57,.98),(.92,.56),(1,.05)]
        if k==1:profile=[(-1,.02),(-.89,.18),(-.09,1),(.09,1),(.89,.18),(1,.02)]
        sections.append([(x+s*dx*h,y+s*dy*h,w*z) for s,w in profile])
    for a,b in zip(sections,sections[1:]):
        for i,g in enumerate([3,1,1,1,3]):
            face(a[i],b[i],b[i+1],g)
            face(a[i],b[i+1],a[i+1],g)
    for j in (0,-1):
        for a,b in zip(sections,sections[1:]):
            x,y,z=a[j];u,v,w=b[j]
            face((x,y,0),(u,v,0),a[j],3);face(a[j],(u,v,0),b[j],3)
    for a in (sections[0],sections[-1]):
        for i in range(5):
            x,y,z=a[i];u,v,w=a[i+1]
            face((x,y,0),(u,v,0),a[i],3);face(a[i],(u,v,0),a[i+1],3)
def straight(k):
    if k==0:
        slab(path([(-.68,.041),(-.173,.041)],.018),.027,0,.003,.021)
        slab(path([(-.67,.049),(-.18,.049)],.003),.028,3,.001,.025)
        guard=box(-.074,-.187,.012,.159)|circle(-.031,.179,.069)
        guard-=circle(-.031,.179,.044)
        slab(guard,.069,3,.007)
        slab(box(.825,-.115,.927,.115)-box(.86,.018,.96,.064),.069,3,.006)
        grip=roundoff(box(-.01,-.11,.857,.11),.034)
        slab(grip,.061,0,.014)
        slab(grip.buffer(-.018),.068,2,.009,.05)
        for i in range(10):
            x=.162+i*.056
            slab(path([(x+.02,-.082),(x-.02,.082)],.018),.078,0,.009,.064)
        for x in [.081,.766]:pin(x,0,.076,.044)
    if k==1:
        slab(roundoff(Polygon([(-.08,-.14),(-.024,-.16),(.055,-.059),(.07,0),(.055,.059),(-.024,.16),(-.08,.14),(-.04,0)]),.014),.049,3,.007)
        h=path([(.023,0),(.857,0)],.085)
        slab(h,.048,3,.006)
        slab(h.buffer(-.014),.057,0,.006,.046)
        slab(roundoff(box(.103,-.063,.815,.063),.022),.065,2,.013,.054)
        for x in [.026,.87]:pin(x,0,.069,.042)
        for x in [.158,.746]:pin(x,0,.07,.012)
        for i in range(3):slab(box(.48+.023*i,-.063,.49+.023*i,.063),.067,3,.001,.06)
def hook(k):
    y=-.086 if k==2 else -.127
    ring=circle(.765,y,.185,3 if k==2 else 10)
    void=circle(.765,y,.121)
    hull=path([(-.083,.221),(.15,.202),(.41,.131),(.65,y+.09)],.137)
    hull|=circle(.025,.12,.10)
    if k==2:
        hull|=Polygon([(-.10,.195),(-.143,.396),(.26,.34),(.54,.235),(.62,.085)])
        for i in range(6):hull-=circle(.01+.043*i,.375-.006*i,.013)
    for i in range(4):hull-=circle(.152+.151*i,.015-.027*i**1.78,.084)
    slab((hull|ring)-void,.051,3,.012)
    slab((ring.buffer(-.022)-void.buffer(.019)),.055,0,.007,.047)
    grip=hull.buffer(-.016)-ring.buffer(-.024)
    slab(grip,.063,0,.009,.044)
    panel=grip.buffer(-.019)
    slab(panel,.074,2,.01,.058)
    if k==2:
        for i in range(6):
            x=.125+i*.069
            slab(path([(x,.14-.014*i),(x+.046,.297-.02*i)],.006)&panel,.076,0,.002,.07)
    else:
        for i in range(7):
            x=.19+.042*i
            slab(path([(x,.247-.016*i),(x+.013,.298-.016*i)],.008)&panel,.077,3,.002,.07)
    for x,h in [(-.033,.22),(.54,.054),(.095,.186)]:pin(x,h,.079,.03 if x<0 else .022)
def butterfly():
    slab(roundoff(box(-.053,-.098,.080,.098),.018),.027,3)
    flush()
    for side in (1,-1):
        def p(x):return (x,side*(.064+.052*sin(3.43*x)**2))
        rail=path([p(x) for x in np.linspace(.024,.88,24)],.055)
        holes=circle(*p(.222),.024)
        for x in [.322,.426,.53,.634,.738]:holes|=circle(*p(x),.024)
        slab(rail-holes,.046,3,.006,.028)
        slab(rail.buffer(-.009)-holes.buffer(.004),.053,2,.004,.045)
        for x in [.024,.871]:pin(*p(x),.06,.044)
        for x in [.117,.809]:pin(*p(x),.057,.015)
        flush()
vertices={};ids=[]
for kind in range(5):
    with open(out/f'studiok{kind}.bin','wb') as file:
        blade(kind)
        if kind==4:butterfly()
        else:
            if kind<2:straight(kind)
            else:hook(kind)
            flush()
