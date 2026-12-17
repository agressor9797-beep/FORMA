"""Bake the original field glove atlas. Requires NumPy, SciPy and Pillow."""
from pathlib import Path
import numpy as np
from scipy.ndimage import gaussian_filter
from PIL import Image, ImageDraw, ImageFont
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
    leather=material([50,47,45],6*pore+percu*8+3*wrinkle+2*sm+4*broad,pore*.19+wrinkle*.59+percu*.31,.38)
    rubber=material([26,26,27],3*rough+4*g+1.6*sm,g*.055+rough*.13,.26)
    shell=material([69,72,76],3*g+3*sm+22*scars+2*broad,rough*.065+g*.024-scars*.38,.7)
    linen=material([124,70,41],weave*19+rough*4+g*5+4*sm+5*broad,weave*.21+.13*pits,.16)
    cloth=material([52,56,60],weave*14+g*6+4*sm+5*broad,weave*.21+.13*pits,.15)
    amber=material([242,139,47],5*g+7*rough,g*.11,.31)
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
    shade=blend(shade,(137+29*np.sin(axis*3+d*2)+rough*11)[...,None],thread[...,None])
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
    if (a,b)==(1024,1024):dx,dy=dy,dx  # Transposed wristband UV.
    packed=np.stack([.5-.48*dx,.5-.48*dy,gloss],axis=-1)
    colour.paste(Image.fromarray(np.clip(shade,0,255).astype('uint8')),(a,b))
    surface.paste(Image.fromarray((sat(packed)*255).astype('uint8')),(a,b))

def crease(d,amount):
    global height,shade
    ridge=np.exp(-((d-4)/5.)**2)
    trough=np.exp(-(d/2.5)**2)
    height+=amount*(ridge-.9*trough)
    shade*=1+((.1*ridge-.31*trough)*amount)[...,None]

def label(cx,cy,text,span,tint,reverse=False):
    global height,shade
    # Raised heat transfer on the fastening tab. Rotate with the cuff UV.
    font=ImageFont.truetype("DejaVuSans-Bold.ttf",84)
    im=Image.new('L',(512,144))
    ImageDraw.Draw(im).text((256,72),text,font=font,fill=255,anchor='mm')
    im=im.crop(im.getbbox()).resize((span,32),Image.Resampling.LANCZOS)
    if reverse:im=im.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    im=im.transpose(Image.Transpose.TRANSPOSE)
    mask=Image.new('L',(x.shape[1],x.shape[0]))
    mask.paste(im,(cx-im.width//2,cy-im.height//2))
    ink=np.asarray(mask,dtype='f')/255*sat(1.04-.73*scars+.09*g)
    height+=ink*.46
    shade=blend(shade,np.array(tint,dtype='f')+rough[...,None]*5,ink[...,None])

# Back panel and radial gusset. Orange inlays follow the curved leather edge.
field(1024,1024)
layer(-100,rubber)
for cy in (256,768):
    v=abs(y-cy)
    d=np.maximum(v-196+34*np.sin(x*.008),abs(x-505)-365+v*.49)
    layer(d,linen,.81,stitches=10,axis=x+y*.7)
    layer(d+24,leather,1.31,stitches=9,axis=x+y*.7)
    perforate((d<-46)&(x>372),16)
    for i in range(-2,3):
        crease(x-680-i*20+.16*v+.004*v*v,.59*sat(1-v/182))
    layer(rect(470,cy,160,169,26,-.18),rubber,1.9,stitches=10,axis=x+y)
    layer(rect(470,cy,115,131,18,-.18),carbon,2.1)
    for i in range(3):
        layer(rect(475,cy+(i-1)*25,78-i*16,13,4,-.54),amber,2.76)
    layer(rect(832,cy,82,395,20,.02),cloth,.92,stitches=10,axis=y)
finish(0,0)

# Ripstop twill, with a broken, layered tiger-stripe overprint.
field(1024,1024)
layer(-100,cloth)
stone=noise(12)*.54+noise(39)+.16*rough
band=(x*.034+.013*y+1.4*stone+noise(56))
pattern=np.sin(band)+.21*noise(4)+.065*g
shade*=np.array([.78,.82,.86])
shade*=1+(.22*(pattern>.22)-.39*(pattern<-.14)-.13*(pattern<-.84))[...,None]
shade+=np.array([25,21,16])*(sat((pattern-.91)*12)*sat(stone+.23))[...,None]
rip=((x%23<2)|(y%23<2))
shade*=1+.112*rip[...,None]
height+=.07*rip
for cy in (0,512,1024):
    d=abs(y-cy)-35-17*np.cos(.006*x)
    layer(d,rubber,1,stitches=9,axis=x)
    layer(d+17,cloth,1.24,stitches=7,axis=x)
layer(x-108,rubber,1.2,stitches=10,axis=y)
layer(x-87,leather,1.54,stitches=8,axis=y)
for i in range(2):layer(abs(x-45-18*i)-2.8,rubber,1.7)
finish(1024,0)

# Reinforced finger tips, flex gussets, accordion pleats and a thumb welt.
for top,h in [(1024,384),(1408,640)]:
    field(1024,h)
    layer(-100,rubber)
    for k in (.25,.75):
        v=abs(y-k*h)
        panel=v-h*.213+9*np.cos(x*.023)
        layer(panel,linen,.58,stitches=7,axis=x)
        tip=np.maximum(panel+16,(651 if h==384 else 698)-x+.003*v*v)
        layer(tip,leather,1.23,stitches=9,axis=x+y*.6)
        perforate((tip<-16)&(x<861),14)
        for cx in (679,687,694):
            crease(x-cx-.003*v*v,.59*sat((-tip-7)/15))
        layer(np.maximum(891-x+.20*v,panel+12),rubber,1.56,stitches=8,axis=y+x*.8)
        d=np.maximum(panel+15,abs(x-364)-270+.43*v)
        layer(d,leather,1.2,stitches=8,axis=x+y*.72)
        for cx in ([232,498] if h==384 else [256]):
            for offset in range(-2,3):
                crease(x-cx-offset*14-.0018*v*v,.7*sat(-d/28))
        if h==640:
            d=rect(418,k*h,185,159,47,.17)
            layer(d,cloth,1.6,stitches=9,axis=x+y*.84)
            layer(d+19,rubber,2.5)
            layer(d+28,carbon,2.9)
            for i in (-1,0,1):
                layer(rect(419+i*22,k*h,9,65,4,.34),amber if i==-1 else shell,3.55)
            perforate((x>143)&(x<204)&(v<71),12)
        else:
            layer(rect(365,k*h,113,107,21,.08),rubber,1.86,stitches=7,axis=x+y)
            layer(rect(365,k*h,85,81,18,.08),carbon,2.3)
            for i in range(-2,3):crease(x-625-i*10+.08*v,.95*sat((68-v)/21))
            for cx in (817,827,833):crease(x-cx+.012*v*v,.68*sat((74-v)/38))
    finish(0,top)

# Adjustable wristband. Use most of the available resolution around the wrist.
field(256,1024)
layer(-100,cloth)
for cy in (256,768):
    d=rect(123,cy,233,455,39)
    layer(d,leather,.83,stitches=10,axis=y+.8*x)
    layer(d+22,rubber,1.47,stitches=9,axis=y+.79*x)
    layer(rect(125,cy,147,304,16),carbon,1.95)
    layer(rect(139,cy,83,215,12),rubber,2.38)
    for i in range(-2,3):
        layer(rect(77,cy+35*i,12,24,4,.2),shell,2.59)
    label(140,cy,'FORMA',165,[183,175,161],True)
    for j in (-1,1):
        layer(rect(125,cy+j*175,124,10,4),amber,2.18)
# The strap shares a horizontal row in the atlas. Transpose the image and
# slope axes together. Its UVs are transposed in the mesher.
shade=shade.transpose(1,0,2);height=height.T;gloss=gloss.T
finish(1024,1024)
field(512,768)
layer(-100,rubber)
for cy in (192,576):
    d=rect(250,cy,401,263,85,.09)
    layer(d,leather,1.1,stitches=10,axis=x+.73*y)
    layer(d+28,rubber,1.8)
    layer(d+42,carbon,2.12)
    for i in (-1,0,1):layer(rect(259+i*65,cy,19,131-28*abs(i),9,.27),rubber,2.75)
finish(1024,1280)
field(512,768)
layer(-100,leather)
for cy in (192,576):
    d=rect(243,cy,431,312,87,.09)
    layer(d,linen,1,stitches=9,axis=x+y*.77)
    layer(d+20,rubber,1.5)
    layer(d+39,carbon,1.88)
    for i in (-1,0,1):layer(rect(252+i*69,cy,21,136-i*21,8,.27),amber if i==1 else shell,2.51)
finish(1536,1280)
colour.save(out/'gauntlet.webp',quality=95,method=4)
surface.save(out/'gauntlet_norm.webp',quality=94,method=4)
