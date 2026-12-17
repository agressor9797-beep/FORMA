"""Generate the EDGE finishes from original alloy, wood, nacre and mineral fields."""
import numpy as np
from PIL import Image
from scipy.ndimage import map_coordinates
from pathlib import Path
out=Path('app/src/main/res/drawable-nodpi')
random=np.random.default_rng(1284)
field=random.standard_normal((512,512)).astype('f')
y,x=np.mgrid[0:576,0:1152].astype('f')/576
def n(x,y):
    return map_coordinates(field,[y,x],order=1,mode='grid-wrap')
def fb(x,y):
    return sum(n(x*2**i+21*i,y*2**i)*.58**i for i in range(6))
def sat(x):return np.clip(x,0,1)
a=fb(4*x,4*y)
b=fb(3*x+12,3*y+21)
c=fb(10*x+.93*b,10*y+.88*a)
d=fb(7*x+.76*a,12*y+.42*c)
r=fb(3*x,51*y+2*b)
grain=random.standard_normal(x.shape).astype('f')
def metal(i,t,colors,seam=0):
    palette=np.array([list(bytes.fromhex(h)) for h in colors.split()])
    rgb=np.stack([np.interp(sat(t),np.linspace(0,1,len(v)),v) for v in palette.T],-1)
    rgb=rgb+((grain*4+n(x*4,y*520)*5)+seam)[...,None]
    Image.fromarray(rgb.clip(0,255).astype('uint8')).save(out/f'kpaint{i}.jpg',quality=92)
# Brushed graphite, figured walnut, oxidised bronze, cold damascus, desert stone, ceramic ash
metal(0,.52+.11*r+.064*a,'162032 64788c e2eaf3')
metal(1,.51+.14*r+.115*np.sin(75*y+4*b+1.6*r),'200e11 71361e bd7440 eed199')
metal(2,.52+.16*d+.1*a,'112226 227473 9b815b ac6939 fcc478')
metal(3,.49+.23*np.sin(43*y+5*a+2.3*c)+.12*d,'0d1625 384758 8fb5cc f5faff')
metal(4,.47+.074*np.round(c*1.6)+.13*b,'4a3e34 6c5a45 b29b76 f5e5bd')
metal(5,.54+.115*b+.2*np.sin(4*r+49*y),'32373d 777c82 e7e7e1 ffffff')
# Marbled green, flame temper, cobalt waves, layered crimson
metal(6,.5+.18*d+.15*np.sin(c*6),'0b1220 0b3d3e 139478 5aedc7 f2f0cc',sat(1-abs(c-.6)*14)*86)
metal(7,.44+.21*b+.11*c+.1*x,'181833 1648b5 67beea 641f94 e08535 f7e29b')
metal(8,.42+.17*b+.13*np.cos(5*c+10*y),'070e30 173684 197dc9 7ee3fc f1fbff',sat(1-abs(d)*10)*86)
metal(9,.41+.16*np.sin(5.3*a+1.8*c+60*y)+.16*c,'130b18 7c1324 df2946 ff7172 f5dbbc')
# Aurora, lava fissures, opal, gilded violet and solar flare
metal(10,.14+.32*x+.118*c+.09*np.sin(b*5),'1c214a 9b3bf4 395ce3 15e8e2 87ffca')
metal(11,.21+.063*c+.7*sat(1-abs(d-.3)*2.65)**2,'0e0e15 411d28 b61b0b ff5f0d ffc336 fff1b6')
metal(12,.52+.196*c+.1*np.sin(d*4),'03337f 28c6e5 a9ffdc fff0cd fd8ea7 966af5 473da3')
metal(13,.25+.13*c+.12*b+.67*sat(1-abs(a-.13)*5),'16082b 5d1583 952ec4 ca8fe1 e69328 ffe7a1')
metal(14,.46+.16*np.sin(c*6+a*4)+.16*b+.2*x,'8b3813 ffc74f fff2b0 d88c22 ffd776 fff6dc',sat(1-abs(d)*11)*70)
