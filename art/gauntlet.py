"""Bake the original field glove atlas. Requires NumPy, SciPy and Pillow."""
from pathlib import Path
import numpy as np
from scipy.ndimage import gaussian_filter
from PIL import Image
out=Path('app/src/main/res/drawable-nodpi')
random=np.random.default_rng(278)
colour=Image.new('RGB',(2048,2048)); surface=colour.copy()
def noise(radius):
    a=gaussian_filter(random.normal(size=x.shape).astype('f'),radius,mode='wrap')
    return a/a.std()
def sat(a):return np.clip(a,0,1)
def blend(a,b,t):return a+(b-a)*t
def field(w,h):
    global x,y,g,rough,leather,cloth,linen,shell,rubber,amber,carbon,shade,height,gloss,scars,wear
    y,x=np.mgrid[:h,:w].astype('f')
    g=noise(0); rough=noise(1.35); pits=noise(2.4); sm=noise(8); broad=noise(26)
    scars=sat(1-abs(sm)*16)*sat(broad+.1)*sat(g+.76)
    pore=.46*rough+.49*pits+.23*sm+.28*g
    wrinkle=np.sin(x*.035+y*.072+.97*broad+.54*sm)
    weave=np.sin(y*1.76+x*.87)*np.cos(x*1.5-y*.95)
    def material(rgb,tone,h,gl):return (np.array(rgb,dtype='f')+tone[...,None],h,gl)
    # Veins and shallow creases in the leather grain.
    percu=sat((.19-abs(pits+.21*sm))*5)*sat(.8+sm*.44)
    percu=gaussian_filter(percu,.68)-.39
    u,v=x+y*.57,y-x*.57
    weaveDir=((u//7+v//13)%2)==0
    twill=np.where(weaveDir,np.sin(u*2.7)+np.sin(v*.48)*.7,np.cos(v*2.7)+np.cos(u*.9)*.7)
    carbon=material([42,46,49],10*twill+2*g+7*weaveDir+18*scars,twill*.088+.023*g-scars*.27,.79)
    leather=material([52,50,45],6*pore+percu*8+3*wrinkle+2*sm+4*broad,pore*.19+wrinkle*.59+percu*.31,.38)
    rubber=material([26,26,27],3*rough+4*g+1.6*sm,g*.055+rough*.13,.26)
    shell=material([69,72,76],3*g+3*sm+22*scars+2*broad,rough*.065+g*.024-scars*.38,.7)
    linen=material([98,84,63],weave*19+rough*4+g*5+4*sm+5*broad,weave*.21+.13*pits,.16)
    cloth=material([52,56,60],weave*14+g*6+4*sm+5*broad,weave*.21+.13*pits,.15)
    amber=material([201,142,58],5*g+7*rough,g*.11,.31)
    shade=np.zeros_like(leather[0]);height=np.zeros_like(g);gloss=np.zeros_like(g)
    wear=sat(.46+rough*.14+sm*.17+g*.08)
    layer(-100,leather)
def layer(d,material,rise=0,soft=1.5,stitches=None,axis=None):
    global shade,height,gloss
    albedo,bump,shine=material
    mask=sat(.5-d/soft)
    height=blend(height,bump+rise,mask)
    gloss=blend(gloss,shine,mask)
    shade=blend(shade,albedo,mask[...,None])
    if not np.isscalar(d):
        height-=.46*np.exp(-(d/2.5)**2)
        shade*=1-(.55*np.exp(-(d/3)**2)+.18*np.exp(-(d/9)**2))[...,None]
        shade+=((15+wear*45)*np.exp(-((d+3)/2)**2))[...,None]
    if stitches is not None:sew(d+stitches,axis if axis is not None else x)
def sew(d,axis):
    global shade,height
    line=np.hypot(d/1.53,((axis+5)%10-5)/4.3)
    thread=sat((1.12-line)*3.2)
    height+=thread*.94-.46*np.exp(-(d/3)**2)
    shade*=1-.51*np.exp(-(d/3)**2)[...,None]
    shade=blend(shade,(128+29*np.sin(axis*3+d*2)+rough*11)[...,None],thread[...,None])
def rect(cx,cy,w,h,r=8,skew=0):
    a=abs(x-cx-(y-cy)*skew)-w/2+r;b=abs(y-cy)-h/2+r
    return np.hypot(np.maximum(a,0),np.maximum(b,0))+np.minimum(np.maximum(a,b),0)-r
def perforate(mask,period=18):
    global shade,height
    px=(x+period*.5*((y//period)%2))%period-period*.5
    py=y%period-period*.5
    hole=(np.hypot(px,py)-2.15)
    shade*=1-(sat(1-hole*.5)*.8*mask)[...,None]
    height-=sat(1-hole*.48)*mask*1.35
def finish(a,b):
    # Tangent-space slopes and gloss travel together in a single RGB texture.
    dy,dx=np.gradient(gaussian_filter(height,.57))
    if (a,b)==(8,8):dx,dy=dy,dx  # Transposed wristband UV.
    packed=np.stack([.5-.48*dx,.5-.48*dy,gloss],axis=-1)
    colour.paste(Image.fromarray(np.clip(shade,0,255).astype('uint8')),(a,b))
    surface.paste(Image.fromarray((sat(packed)*255).astype('uint8')),(a,b))

def crease(d,amount):
    global height,shade
    ridge=np.exp(-((d-4)/5.)**2)
    trough=np.exp(-(d/2.5)**2)
    height+=amount*(ridge-.9*trough)
    shade*=1+((.1*ridge-.31*trough)*amount)[...,None]

# The hand is a continuous chart pair. Author the leather panels in
# chart coordinates, with narrow seams bridging the two finger sides.
def panel(cx,cy,w,h,tilt,rounding=.72):
    a=np.deg2rad(tilt)
    dx=x-cx*scale
    dy=y-cy*scale
    u=dx*np.cos(a)+dy*np.sin(a)
    v=dy*np.cos(a)-dx*np.sin(a)
    r=rounding*.5*min(w,h)*scale
    p=abs(u)-.5*w*scale+r
    q=abs(v)-.5*h*scale+r
    d=np.hypot(np.maximum(p,0),np.maximum(q,0))+np.minimum(np.maximum(p,q),0)-r
    return d,u,v
scale=2048/565
field(2048,2048)
layer(-100,leather)
# Suede on the palm, bringing the lighter finish up the inside of the thumb.
for data in [(404,224,114,141,25),(508,219,94,34,-12),(351,220,72,61,-14)]:
    d,u,v=panel(*data)
    layer(d,linen,.94,stitches=10,axis=u+v)
    perforate(d<-19,16)
for data in [(417,275,109,69,-32),(413,186,69,34,10)]:
    d,u,v=panel(*data)
    layer(d,rubber,1.15,stitches=10,axis=u+v)
    for i in range(-2,3):crease(u+i*28+.0018*v*v,.84*sat(-d/21))
# Ribbed flex zones on the palm side of each digit.
for data in [(453,100,29,116,14),(394,76,29,126,4),(326,116,22,93,-44),(293,172,18,77,-68)]:
    d,u,v=panel(*data)
    layer(d,cloth,.45,stitches=7,axis=v+.6*u)
    for cy in [-.24,.15]:
        for i in [-1,0,1]:crease(v-cy*scale*data[3]+i*14+.004*u*u,.88*sat(-d/16))
    layer(np.maximum(d+5,v+data[3]*.27*scale),rubber,.95,stitches=6,axis=u+v)
# Outer fingers. Stagger the armour islands along the curled knuckles.
for index,data in enumerate([(266,303,116,32,-31),(283,400,127,33,13),
                              (229,465,103,30,37),(164,505,81,24,83),
                              (178,222,107,34,-26)]):
    d,u,v=panel(*data)
    layer(d,linen,.54,stitches=7,axis=u+v)
    inner=np.maximum(d+13,-u-.38*data[2]*scale)
    layer(inner,leather,1.05,stitches=7,axis=v+u*.58)
    perforate((inner<-13)&(u>28),15)
    for i in range(-2,3):crease(u+16+i*11+.002*v*v,.74*sat(-inner/16))
    d2=np.maximum(d+9,abs(u+.258*data[2]*scale)-.108*data[2]*scale)
    layer(d2,rubber,1.91)
    for i in (-1,0,1):
        layer(np.maximum(d2+7,abs(u+.258*data[2]*scale+i*16+.19*v)-3.4),shell,2.5)
# Stretch leather gusset, perforations and curved seams on the back of the hand.
d,u,v=panel(121,345,126,147,24,.75)
layer(d,cloth,.84,stitches=10,axis=u+v)
layer(d+21,leather,1.27,stitches=10,axis=u-v)
perforate((d<-46)&(u<26),19)
for i in [-1,0,1]:crease(u+89+i*21+.0016*v*v,.82*sat((-d-21)/40))
# One articulated shell per knuckle. Rounded recessed edges, a woven
# substrate, roll-off into vent holes and a single ochre inlay.
for i,data in enumerate([(189,337,61,44,-27),(178,382,60,44,12),
                          (148,421,54,39,33),(106,441,46,34,53)]):
    d,u,v=panel(*data,rounding=.94)
    layer(d,linen,1.8,stitches=8,axis=u+v)
    layer(d+13,rubber,2.74)
    layer(d+23,carbon,3.8,soft=6)
    height+=sat((-d-18)/54)*2.7
    for j in [-1,0,1]:
        slot=np.maximum(d+36,abs(u+j*26+.19*v)-5)
        layer(slot,amber if i==0 and j==-1 else rubber,4.2)
finish(0,0)

# Fastening strap and stretch binding. The long direction follows the wrist.
field(216,900)
layer(-100,rubber)
for cy in (225,675):
    d=rect(107,cy,187,426,35,.017)
    layer(d,cloth,1,stitches=12,axis=x+y)
    layer(d+21,leather,1.25,stitches=9,axis=x-y)
    layer(rect(111,cy,112,248,32),rubber,2)
    layer(rect(111,cy,95,214,21),carbon,2.67)
    for i in range(-2,3):
        layer(rect(111,cy+i*33,66,12,5,-.4),amber if i==2 else shell,3.2)
    layer(rect(111,cy-159,111,12,4),linen,1.85)
shade=shade.transpose(1,0,2);height=height.T;gloss=gloss.T
finish(8,8)
field(170,170)
layer(-100,rubber)
finish(640,274)
# Dense, dark navy cotton, sun-faded on raised seams. Keep the sleeve
# low in contrast so the eye goes to the finish on the weapon.
field(688,652)
layer(-100,cloth)
shade*=np.array([.56,.60,.637])
rip=((x%17==0)|(y%17==0))
shade*=1+.113*rip[...,None]
height+=.07*rip
for cy in (0,326,652):
    d=abs(y-cy)-24-11*np.cos(.009*x)
    layer(d,rubber,.74,stitches=7,axis=x)
    layer(d+10,cloth,1.23,stitches=7,axis=x)
layer(x-55,rubber,.87,stitches=8,axis=y)
for i in range(2):layer(abs(x-23-15*i)-2.5,leather,1.35)
finish(1356,1392)
colour.save(out/'gauntlet.webp',quality=95,method=4)
surface.save(out/'gauntlet_norm.webp',quality=94,method=4)
