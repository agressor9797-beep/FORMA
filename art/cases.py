import bpy as b,math,os
from mathutils import Vector
b.ops.wm.read_factory_settings(use_empty=True)
s=b.context.scene
s.render.engine='CYCLES'
s.cycles.samples=15
s.cycles.use_denoising=False
s.cycles.max_bounces=3
s.render.resolution_x=720
s.render.resolution_y=520
s.render.resolution_percentage=100
s.render.film_transparent=True
s.world=b.data.worlds.new("Sky")
s.world.color=(.32,.34,.4)
def mat(c,m=.4,r=.32):
 a=b.data.materials.new('finish')
 a.use_nodes=True
 p=a.node_tree.nodes.get('Principled BSDF')
 p.inputs['Base Color'].default_value=(*c,1)
 p.inputs['Metallic'].default_value=m
 p.inputs['Roughness'].default_value=r
 return a
def obj(x,y,z,w,d,h,a,r=.04):
 b.ops.mesh.primitive_cube_add(size=1, location=(x,y,z))
 o=b.context.object
 o.dimensions=(w,d,h)
 b.ops.object.transform_apply(location=False,rotation=False,scale=True)
 o.data.materials.append(a)
 v=o.modifiers.new('edge','BEVEL');v.width=r;v.segments=4;v.harden_normals=True
 o.modifiers.new("normal","WEIGHTED_NORMAL")
 return o
def aim(o):o.rotation_euler=(-o.location).to_track_quat('-Z','Y').to_euler()
for pos,energy,size in [((-4,-5,6),890,5),((4,3,4),1250,3),((2,-4,1),210,4)]:
 b.ops.object.light_add(type='AREA',location=pos);o=b.context.object;o.data.energy=energy;o.data.shape='DISK';o.data.size=size;aim(o)
b.ops.object.camera_add(location=(5,-10,4.7))
s.camera=b.context.object;aim(s.camera);s.camera.data.type='ORTHO';s.camera.data.ortho_scale=6.9
ink=mat((.014,.018,.024),.35)
rub=mat((.006,.008,.01),.1,.55)
steel=mat((.32,.34,.37),.92)
white=mat((.88,.89,.92))
paint=mat((1,.32,.025),.36)
obj(0,0,-.42,5,2.2,1.8,paint,.14)
obj(0,0,.49,5.06,2.24,.15,rub)
obj(0,0,.94,5,2.2,.73,paint,.13)
for sign in [-1,1]:
 for x in [1.32,2.21]:
  obj(sign*x,0,0,.29,2.33,2.73,paint,.08)
 for z in [-1.12,1.12]:
  obj(sign*2.28,0,z,.54,2.39,.55,ink,.12)
  obj(sign*2.29,-1.2,z,.17,.05,.17,steel,.025)
 for y in [-.79,.79]:
  obj(sign*2.51,y,0,.12,.19,1.94,ink)
 x=sign*1.77
 obj(x,-1.14,.47,.54,.24,1.03,rub,.08)
 obj(x,-1.28,.45,.423,.12,.71,steel,.05)
 obj(x,-1.36,.41,.35,.08,.54,ink)
 obj(x,-1.41,.57,.23,.03,.067,paint)
 obj(x,-1.42,.28,.27,.04,.05,steel)
 obj(sign*.75,0,1.36,.32,.45,.36,ink)
 obj(sign*2.52,0,.16,.11,1.2,.56,rub)
 obj(sign*2.61,0,.19,.12,1.1,.18,steel)
 for n in range(5):obj(sign*(.5+n*.12),-1.11,-.95,.056,.06,.37,ink,.01).rotation_euler.y=.38
obj(0,0,1.56,1.74,.34,.27,ink,.1)
obj(0,-1.12,.01,2.25,.13,1.27,steel,.06)
obj(0,-1.19,.01,2.16,.06,1.18,ink)
for x in [-.34,0,.34]:obj(x,-1.237,.14,.208,.035,.525,paint,.01).rotation_euler.y=.39
b.ops.object.text_add(location=(0,-1.25,-.417),rotation=(math.pi/2,0,0))
txt=b.context.object;txt.data.size=.19;txt.data.align_x='CENTER';txt.data.materials.append(white)
colors=[(1,.31,.022),(.03,.31,.77),(.034,.38,.21),(.74,.047,.016),(.34,.085,.64),(.71,.79,.91),(.94,.15,.37)]
for i,c in enumerate(colors):
 paint.node_tree.nodes.get('Principled BSDF').inputs['Base Color'].default_value=(*c,1)
 txt.data.body='F O R M A    /    0'+str(i+1)
 s.render.filepath=os.path.abspath('app/src/main/res/drawable-nodpi/box%d.png'%i)
 b.ops.render.render(write_still=True)
