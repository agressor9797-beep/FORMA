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
    global x,y,g,rough,leather,cloth,linen,shell,rubber,amber,scrape,shade,height,gloss,scars,wear
    y,x=np.mgrid[:h,:w].astype('f')
    g=noise(0); rough=noise(1.35); pits=noise(2.4); sm=noise(8); broad=noise(26)
    scars=sat(1-abs(sm)*16)*sat(broad+.1)*sat(g+.76)
    pore=.46*rough+.49*pits+.23*sm+.28*g
    wrinkle=np.sin(x*.035+y*.072+.97*broad+.54*sm)
    weave=np.sin(y*1.76+x*.87)*np.cos(x*1.5-y*.95)
    def material(rgb,tone,h,gl):return (np.array(rgb,dtype='f')+tone[...,None],h,gl)
    leather=material([62,59,56],7*pore+3*wrinkle+3*sm+5*broad,pore*.29+wrinkle*.44,.43)
    rubber=material([33,35,38],3*rough+4*g+1.6*sm,g*.055+rough*.13,.26)
    shell=material([69,72,76],3*g+3*sm+22*scars+2*broad,rough*.065+g*.024-scars*.38,.7)
    linen=material([138,110,76],weave*19+rough*4+g*5+4*sm+5*broad,weave*.21+.13*pits,.16)
    cloth=material([72,76,80],weave*14+g*6+4*sm+5*broad,weave*.21+.13*pits,.15)
    amber=material([236,154,60],5*g+7*rough,g*.11,.31)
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
    shade=blend(shade,(155+21*np.sin(axis*3+d*2)+rough*9)[...,None],thread[...,None])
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
    packed=np.stack([.5-.48*dx,.5-.48*dy,gloss],axis=-1)
    colour.paste(Image.fromarray(np.clip(shade,0,255).astype('uint8')),(a,b))
    surface.paste(Image.fromarray((sat(packed)*255).astype('uint8')),(a,b))

# Back of the hand. Two panels wrap toward the palm.
field(1024,1024)
layer(-100,cloth)
for cy in (256,768):
    v=abs(y-cy)
    d=np.maximum(v-159+31*np.sin(x*.009),abs(x-505)-352+v*.49)
    layer(d,leather,1.3,stitches=10,axis=x+y*.7)
    perforate((d<-28)&(x<430),20)
    layer(rect(460,cy,216,157,26,-.23),rubber,2,stitches=9,axis=x+y)
    layer(rect(460,cy,185,124,23,-.23),shell,2.4)
    for i in (-1,0,1):layer(rect(462,cy+i*31,96,15,3,.35),amber,2.65)
    layer(rect(817,cy,82,403,20,.02),linen,.82,stitches=10,axis=y)
finish(0,0)
# Garment. Irregular twill and desaturated stone camouflage.
field(1024,1024)
layer(-100,cloth)
stone=noise(17)*.7+noise(43)+.13*rough
shade*=1+(.11*(stone>.1)-.24*(stone<-.6)-.15*(stone<-1.29))[...,None]
shade*=np.array([.59,.66,.72])
for cy in (0,512,1024):
    d=abs(y-cy)-101-34*np.cos(.006*x)
    layer(d,rubber,1,stitches=11,axis=x)
    layer(d+19,cloth,1.24,stitches=10,axis=x)
layer(x-143,rubber,1.2,stitches=9,axis=y)
layer(x-112,leather,1.54,stitches=8,axis=y)
for i in range(3):layer(abs(x-45-18*i)-2.8,rubber,1.7)
finish(1024,0)
# Finger and thumb panels.
for top,h in [(1024,384),(1408,640)]:
    field(1024,h)
    layer(-100,rubber)
    for k in (.25,.75):
        v=abs(y-k*h)
        panel=v-h*.205+11*np.cos(x*.023)
        layer(panel,linen,.65,stitches=8,axis=x)
        d=np.maximum(panel+19,abs(x-717)-121+.27*v)
        layer(d,leather,1.45,stitches=8,axis=x+y*.72)
        perforate((d<-18)&(x>728),15)
        for cx in ((343,513) if h==384 else (395,)):
            d=rect(cx,k*h,126,h*.29,29,.17)
            layer(d,leather,1.24,stitches=9,axis=x+y)
            layer(d+18,rubber,2)
            for i in (-1,0,1):layer(rect(cx+i*24,h*k,10,h*.126,4,.17),shell,2.64)
        cap=np.maximum(853-x+.19*v,panel+12)
        layer(cap,leather,1.46,stitches=9,axis=y+x*.8)
        layer(rect(192,k*h,94,h*.27,24,-.15),leather,1)
        for i in range(-2,3):layer(rect(192+i*15,k*h,8,h*.17,2,-.15),rubber,1.47)
    finish(0,top)
# Adjustable wristband, patch, woven trim and stitching.
field(1024,256)
layer(-100,rubber)
for cy in (64,192):
    layer(rect(472,cy,666,118,20),leather,1.2,stitches=9,axis=x)
    layer(rect(458,cy,488,85,11),rubber,1.8)
    for i in range(-2,3):layer(rect(490+i*66,cy,40,47,5,.34),shell,2)
    layer(rect(762,cy,64,88,8),cloth,2.2)
finish(1024,1024)
field(512,768)
layer(-100,leather)
for cy in [192,576]:
    d=rect(240,cy,385,242,65,.1)
    layer(d,rubber,1,stitches=10,axis=x+.73*y)
    layer(d+26,shell,1.6,soft=6)
    for i in range(3):layer(rect(210+i*52,cy,26,125,9,.18),rubber,1)
finish(1024,1280)
field(512,768)
layer(-100,rubber)
for cy in [192,576]:
    d=rect(240,cy,401,315,38)
    layer(d,cloth,1.2,stitches=12,axis=x+y)
    layer(d+33,rubber,1.7)
    for i in (-1,0,1):layer(rect(246,cy+55*i,163,32,5,.31),amber,1.98)
finish(1536,1280)
colour.save(out/'gauntlet.webp',quality=95,method=4)
surface.save(out/'gauntlet_norm.webp',quality=94,method=4)
