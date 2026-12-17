"""Bake the offline opening effects. Run from repository root with numpy, scipy and Pillow."""
import numpy as np
from scipy.ndimage import map_coordinates
from PIL import Image
from pathlib import Path
out=Path('app/src/main/res/drawable-nodpi')
random=np.random.default_rng(745)
field=random.standard_normal((256,256)).astype('f')
def noise(x,y):
    return map_coordinates(field,[y,x],order=1,mode='grid-wrap')
def turbulence(x,y):
    return sum(noise(x*2**i+7*i,y*2**i)*.58**i for i in range(6))
def clamp(a):return np.clip(a,0,1)
def rgba(*planes):
    return Image.fromarray((255*clamp(np.stack(planes,axis=-1))).astype('uint8'))
# Reverse advect the vapour in two rolling eddies. Camera plane spans one case width.
w,h=384,240
atlas=Image.new('RGBA',(5*w,4*h))
y,x=np.mgrid[0:h,0:w].astype('f')
y=(h-y)/w;x=x/w-.5
for i in range(20):
    t=(i+1)/20
    a=x/(.8+.25*t)
    b=y-.35*t
    for side in (-1,1):
        dx=a-side*.21;dy=b+.022
        turn=side*5*t*np.exp(-(dx*dx+dy*dy)/.017)
        a,b=a+dx*(np.cos(turn)-1)-dy*np.sin(turn),b+dy*(np.cos(turn)-1)+dx*np.sin(turn)
    u=8*a;v=9*b
    du=turbulence(u+15,v+t*.45)
    dv=turbulence(u-22,v-t*.35)
    n=turbulence(u+du*.82,v+dv*.88)
    fog=clamp(.53+.33*n+.16*du)
    plume=np.exp(-((b+.034*dv)/(.062+.083*t))**2-(x/.39)**8)
    alpha=clamp(fog*plume*1.6)*clamp(y*26)*clamp((.62-y)*16)*clamp((.5-abs(x))*14)
    l=clamp(.56+.36*fog+.12*n)
    atlas.paste(rgba(l,l,l,alpha),((i%5)*w,(i//5)*h))
atlas.save(out/'vapour.webp',quality=84,method=4)
# Solar prominence texture with transparent falloff.
y,x=np.mgrid[-384:384,-384:384].astype('f')/189
r=np.hypot(x,y)
n=turbulence(x*4,y*4)
m=turbulence(9*x+n,9*y+n)
f=np.exp(-abs(r-1)*5)*clamp(.55+.30*m+.28*n)
ring=np.exp(-abs(r-1)*54)
light=clamp(.12+1.6*f+ring)
alpha=clamp(f*1.7+ring+clamp((1-r)*70))*clamp((2-r)*3)
rgba(light,light,light,alpha).save(out/'corona.webp',quality=93)

# Original short mono stings. Fade before the existing reward cue.
import wave
for name,length,note in [('sunrise',1.45,220),('totality',2.30,110)]:
    t=np.arange(int(44100*length))/44100
    u=t/length
    phase=2*np.pi*note*(t-.034*length*(1-np.exp(-6*u)))
    signal=.33*np.sin(phase*.5)+.22*np.sin(phase)
    for i,k in enumerate([1.5,2,2.5,3,4,6]):
        signal+=.16*np.sin(phase*k+i)*clamp((u-.048*i)*9)*np.exp(-2*u)
    signal*=clamp(u*15)*clamp((1-u)*4)
    with wave.open(str(out.parent/'raw'/(name+'.wav')),'wb') as sound:
        sound.setparams((1,2,44100,0,'NONE',''))
        sound.writeframes((signal*24000).astype('<i2').tobytes())
