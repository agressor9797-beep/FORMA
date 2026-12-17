import bpy as b, math, sys
from mathutils import Vector
from math import pi
b.ops.wm.read_factory_settings(use_empty=True)
s=b.context.scene
s.render.engine='CYCLES';s.cycles.samples=6;s.cycles.max_bounces=2;s.cycles.use_denoising=False
s.render.film_transparent=True
s.render.resolution_x=848;s.render.resolution_y=720;s.render.resolution_percentage=100
s.view_settings.look='AgX - Medium High Contrast'
s.world=b.data.worlds.new('studio');s.world.color=(.24,.26,.33)
def mat(c,m=.6,r=.34,em=0):
 a=b.data.materials.new(str(c));a.use_nodes=True;n=a.node_tree.nodes;bs=n.get('Principled BSDF')
 bs.inputs[0].default_value=(*c,1);bs.inputs['Metallic'].default_value=m;bs.inputs['Roughness'].default_value=r
 if em:bs.inputs['Emission Color'].default_value=(*c,1);bs.inputs['Emission Strength'].default_value=em
 noise=n.new('ShaderNodeTexNoise');noise.inputs['Scale'].default_value=95
 bump=n.new('ShaderNodeBump');bump.inputs['Distance'].default_value=.008;bump.inputs['Strength'].default_value=.22
 a.node_tree.links.new(noise.outputs[0],bump.inputs['Height']);a.node_tree.links.new(bump.outputs[0],bs.inputs['Normal'])
 return a
# blender -b -t 3 -P art/opening.py -- 0 /tmp/frames 0 1 ... 39
args=sys.argv[sys.argv.index('--')+1:]
variant=int(args[0])
if variant==0: black=mat((.018,.021,.029),.4);body=mat((.065,.07,.085));rim=mat((.14,.15,.17),.8);steel=mat((.58,.53,.45),.88,.24);orange=mat((1,.18,.012),.32);light=mat((1,.41,.035),0,.38,5)
if variant==1: black=mat((.018,.021,.029),.4);body=mat((.035,.095,.135));rim=mat((.12,.23,.3),.8);steel=mat((.62,.72,.84),.88,.24);orange=mat((.012,.6,.62),.32);light=mat((.08,.87,1),0,.38,5)
if variant==2: black=mat((.018,.021,.029),.4);body=mat((.082,.055,.15));rim=mat((.24,.16,.34),.8);steel=mat((.62,.72,.84),.88,.24);orange=mat((.58,.24,.98),.32);light=mat((.63,.27,1),0,.38,5)
if variant==3: black=mat((.018,.021,.029),.4);body=mat((.14,.021,.027));rim=mat((.38,.095,.07),.8);steel=mat((.62,.72,.84),.88,.24);orange=mat((.92,.075,.038),.32);light=mat((1,.17,.06),0,.38,5)
if variant==4: black=mat((.018,.021,.029),.4);body=mat((.029,.032,.039));rim=mat((.63,.35,.08),.8);steel=mat((.62,.72,.84),.88,.24);orange=mat((1,.59,.105),.87);light=mat((1,.66,.17),0,.38,5)
if variant==5: black=mat((.018,.021,.029),.4);body=mat((.014,.082,.064));rim=mat((.12,.37,.31),.8);steel=mat((.62,.72,.84),.88,.24);orange=mat((.09,.93,.56),.87);light=mat((.25,1,.65),0,.38,5)
if variant==6: black=mat((.018,.012,.024),.35);body=mat((.14,.017,.066));rim=mat((.32,.19,.205),.8);steel=mat((.77,.67,.46),.84,.23);orange=mat((1,.52,.33),.7);light=mat((1,.085,.33),0,.38,5)
def root(loc):
 o=b.data.objects.new('pivot',None);s.collection.objects.link(o);o.location=loc;return o
base=root((0,0,0));lid=root((0,1.14,0));lid.parent=base
def cube(loc,d,ma,r=.045,parent=base):
 b.ops.mesh.primitive_cube_add(size=1);o=b.context.object;o.dimensions=d;b.ops.object.transform_apply(location=False,rotation=False,scale=True)
 o.parent=parent;o.location=Vector(loc)-parent.location;o.data.materials.append(ma)
 bevel=o.modifiers.new('edge','BEVEL');bevel.width=r;bevel.segments=4;bevel.harden_normals=True
 o.modifiers.new('normals','WEIGHTED_NORMAL')
 return o
def bolt(x,y,z,p):
 b.ops.mesh.primitive_cylinder_add(vertices=12,radius=.037,depth=.014,rotation=(pi/2,0,0))
 o=b.context.object;o.parent=p;o.location=Vector((x,y,z))-p.location;o.data.materials.append(steel)
cube((0,0,-.55),(4.5,2.4,1.06),body,.13)
cube((0,0,.29),(4.5,2.4,.53),body,.11,lid)
for p,z in [(lid,.07),(base,-.08)]:
 cube((0,0,z),(4.54,2.44,.115),rim,.04,p)
 cube((0,0,z*.35),(4.5,2.41,.054),black,.025,p)
 for i in [-1,1]:
  for j in [-1,1]:
   zz=.33 if p==lid else -.67
   cube((2.055*i,1.012*j,zz),(.46,.46,.54 if p==lid else .91),black,.086,p)
   for x in [1.94,2.14]:bolt(x*i,1.246*j,zz,p)
   cube((2.055*i,1.012*j,zz),(.47,.47,.12),rim,.03,p)
for i in [-1,1]:
 cube((0,i*1.08,-.007),(4.36,.18,.10),black)
 cube((i*2.08,0,-.007),(.18,2.16,.10),black)
 cube((0,i*1.03,.024),(4.05,.024,.044),light)
 cube((i*2.01,0,.024),(.024,2.06,.044),light)
cube((0,0,.001),(4,2,.028),light)
cube((0,0,.015),(3.86,1.86,.02),black,.015,lid)
for i in range(-6,7):cube((i*.28,0,-.004),(.22,1.65,.042),body,.02,lid)
cube((0,0,.56),(3.6,1.97,.055),black,.026,lid)
cube((-.8,0,.59),(1.88,1.71,.04),orange,.02,lid)
for i in [-1,1]:cube((0,i*.99,.59),(3.62,.044,.04),rim,.02,lid)
if variant==0: b.ops.object.text_add();o=b.context.object;o.parent=lid;o.location=(.98,-1.14,.6);o.data.body='47';o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf');o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=1.44;o.data.extrude=.01;o.data.materials.append(orange)
if variant==1: b.ops.object.text_add();o=b.context.object;o.parent=lid;o.location=(.98,-1.14,.6);o.data.body="22";o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf');o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=1.44;o.data.extrude=.01;o.data.materials.append(orange)
if variant==2: b.ops.object.text_add();o=b.context.object;o.parent=lid;o.location=(.98,-1.14,.6);o.data.body="AWP";o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf');o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=.91;o.data.extrude=.01;o.data.materials.append(orange)
if variant==3: b.ops.object.text_add();o=b.context.object;o.parent=lid;o.location=(.98,-1.14,.6);o.data.body="M4A1-S";o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf');o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=.52;o.data.extrude=.01;o.data.materials.append(orange)
if variant==4: b.ops.object.text_add();o=b.context.object;o.parent=lid;o.location=(.98,-1.14,.6);o.data.body="DESERT\nEAGLE";o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf');o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=.57;o.data.extrude=.01;o.data.materials.append(orange)
if variant==5: b.ops.object.text_add();o=b.context.object;o.parent=lid;o.location=(.98,-1.14,.6);o.data.body="EDGE";o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf');o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=.93;o.data.extrude=.01;o.data.materials.append(orange)
if variant==6:
 b.ops.object.text_add();o=b.context.object;o.parent=lid;o.location=(.98,-1.14,.6)
 o.data.body="AGENTS";o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf')
 o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=.59;o.data.extrude=.01;o.data.materials.append(orange)
if variant in (4,5,6):
 b.ops.object.text_add()
 o=b.context.object;o.parent=lid;o.location=(-.8,-1.14,.616)
 o.data.body="DE" if variant==4 else "VI" if variant==5 else "VII";o.data.font=b.data.fonts.load('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf')
 o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.size=1.26;o.data.extrude=.01;o.data.materials.append(black)
locks=[]
for i in [-1,1]:
 x=1.39*i
 cube((x,-1.235,-.4),(.62,.14,.72),black,.06)
 cube((x,-1.238,.28),(.59,.12,.33),steel,.05,lid)
 cube((x,-1.3,-.24),(.48,.12,.55),steel,.05)
 p=root((x,-1.365,-.36));p.parent=base;locks.append(p)
 cube((x,-1.37,-.08),(.39,.1,.59),steel,.05,p)
 cube((x,-1.43,-.04),(.295,.025,.32),rim,.012,p)
 cube((x,-1.43,.17),(.45,.09,.11),black,.035,p)
 cube((i*.78,-1.29,-.48),(.34,.24,.47),black,.065)
 cube((i*.76,-1.5,-.51),(.2,.48,.2),orange,.065)
 for x in [.69,.87]:bolt(x*i,-1.412,-.34,base)
cube((0,-1.7,-.51),(1.69,.2,.24),orange,.078)
for i in range(-5,6):cube((i*.105,-1.8,-.52),(.028,.014,.134),orange,.007)
def place(d,loc,t):
 o=b.data.objects.new('studio',d);s.collection.objects.link(o);o.location=loc;o.rotation_euler=(Vector(t)-o.location).to_track_quat('-Z','Y').to_euler();return o
if variant==0: cam=b.data.cameras.new('product');s.camera=place(cam,(-3,-11,5.25),(0,0,.52));cam.lens=56
if variant==1: cam=b.data.cameras.new('product');s.camera=place(cam,(-3,-11,5.25),(0,0,.52));cam.lens=56
if variant==2: cam=b.data.cameras.new('product');s.camera=place(cam,(-3,-11,5.25),(0,0,.52));cam.lens=50;base.scale.x=1.32
if variant==3: cam=b.data.cameras.new('product');s.camera=place(cam,(-3,-11,5.25),(0,0,.52));cam.lens=50;base.scale.x=1.15
if variant==4: cam=b.data.cameras.new('product');s.camera=place(cam,(-3,-11,5.25),(0,0,.52));cam.lens=50;base.scale.x=.95
if variant in (5,6): cam=b.data.cameras.new('product');s.camera=place(cam,(-3,-11,5.25),(0,0,.52));cam.lens=50;base.scale.x=1.03
for pos,power,size,col in [((-4,-3,6),640,4,(1,.9,.81)),((2,3,4),950,3,(.65,.76,1)),((5,-3,1),440,2,(1,.75,.51)),((-3,-4,.2),130,2,(.73,.8,1))]:
 l=b.data.lights.new('soft','AREA');l.energy=power;l.size=size;l.color=col;place(l,pos,(0,0,0))
if variant==0: l=b.data.lights.new('glow','POINT');l.color=(1,.25,.025);l.shadow_soft_size=.72;place(l,(0,0,.38),(0,0,0))
if variant==1: l=b.data.lights.new('glow','POINT');l.color=(.03,.78,1);l.shadow_soft_size=.72;place(l,(0,0,.38),(0,0,0))
if variant==2: l=b.data.lights.new('glow','POINT');l.color=(.6,.17,1);l.shadow_soft_size=.72;place(l,(0,0,.38),(0,0,0))
if variant==3: l=b.data.lights.new('glow','POINT');l.color=(1,.055,.03);l.shadow_soft_size=.72;place(l,(0,0,.38),(0,0,0))
if variant==4: l=b.data.lights.new('glow','POINT');l.color=(1,.46,.085);l.shadow_soft_size=.72;place(l,(0,0,.38),(0,0,0))
if variant==6: l=b.data.lights.new('glow','POINT');l.color=(1,.05,.22);l.shadow_soft_size=.72;place(l,(0,0,.38),(0,0,0))
if variant==5: l=b.data.lights.new('glow','POINT');l.color=(.085,1,.57);l.shadow_soft_size=.72;place(l,(0,0,.38),(0,0,0))
def smooth(x):
 x=min(1,max(0,x));return x*x*(3-2*x)
s.render.resolution_x=720
s.render.resolution_y=612
for f in map(int,args[2:]):
 push=smooth(f/15)
 rise=smooth((f-17)/20)
 t=smooth((f-18)/16)
 lid.rotation_euler.x=-2.00*t+.124*smooth((f-34)/5)
 base.location.z=.5*(1-t)-.055*math.sin(pi*t)
 for i,p in enumerate(locks):
  u=f-7-i*4
  p.rotation_euler.x=2.76*smooth(u/6)-.22*smooth((u-6)/3)
 # Dolly to a low frontal view, then rise over the opening edge.
 focus=Vector((0,0,.4+.16*rise))
 offset=Vector((-5.1+4.4*push+2.55*rise,-13.7+4.93*push-1.6*rise,6.6-4.72*push+3.86*rise))
 s.camera.location=focus+offset*(1.12 if variant==2 else 1)
 s.camera.rotation_euler=(-offset).to_track_quat('-Z','Y').to_euler()
 l.energy=210*smooth((f-18)/11)+520*smooth((f-26)/9)
 s.render.filepath=args[1]+'/%02d.png'%f
 b.ops.render.render(write_still=True)

if variant in (5,6):
 s.camera.location=(-3,-11,5.25)
 s.camera.rotation_euler=(Vector((0,0,-.2))-s.camera.location).to_track_quat('-Z','Y').to_euler()
 cam.lens=72
 l.energy=0
 base.location.z=0
 lid.rotation_euler.x=0
 for p in locks:p.rotation_euler.x=0
 s.render.resolution_x=1000
 s.render.resolution_y=664
 s.cycles.samples=24
 s.render.filepath=args[1]+('/casek.png' if variant==5 else '/caseagents.png')
 b.ops.render.render(write_still=True)
